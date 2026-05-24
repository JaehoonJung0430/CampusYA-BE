package com.campusya.service;

import com.campusya.domain.petition.Petition;
import com.campusya.domain.petition.Signature;
import com.campusya.domain.user.UserDepartment;
import com.campusya.repository.petition.PetitionRepository;
import com.campusya.repository.petition.SignatureRepository;
import com.lowagie.text.pdf.BaseFont;
import com.resend.Resend;
import com.resend.services.emails.model.SendEmailRequest;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.knowm.xchart.BitmapEncoder;
import org.knowm.xchart.PieChart;
import org.knowm.xchart.PieChartBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.xhtmlrenderer.pdf.ITextRenderer;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import com.campusya.domain.petition.PetitionExport;
import com.campusya.domain.user.User;
import com.campusya.repository.petition.PetitionExportRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.util.ExportPasswordEncryptionUtil;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.*;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class PetitionExportService {

    private final PetitionRepository petitionRepository;
    private final SignatureRepository signatureRepository;
    private final AiService aiService;
    private final S3UploadService s3UploadService;
    private final SpringTemplateEngine templateEngine;
    private final S3Client s3Client;
    private final PetitionExportRepository petitionExportRepository;
    private final UserRepository userRepository;
    private final ExportPasswordEncryptionUtil encryptionUtil;

    @Value("${CLOUD_AWS_S3_PRIVATE_BUCKET}")
    private String privateBucketName;

    @Value("${resend.api.key}")
    private String resendApiKey;

    private Font awtChartFont;

    @PostConstruct
    public void initFont() {
        try {
            ClassPathResource resource = new ClassPathResource("fonts/NanumGothic.ttf");
            if (resource.exists()) {
                awtChartFont = Font.createFont(Font.TRUETYPE_FONT, resource.getInputStream()).deriveFont(12f);
                GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(awtChartFont);
                log.info("AWT 차트용 한글 폰트 등록 완료");
            } else {
                log.warn("fonts/NanumGothic.ttf 파일을 찾을 수 없어 기본 폰트를 사용합니다. (한글 깨짐 발생 가능)");
                awtChartFont = new Font("SansSerif", Font.PLAIN, 12);
            }
        } catch (Exception e) {
            log.error("폰트 로드 실패", e);
            awtChartFont = new Font("SansSerif", Font.PLAIN, 12);
        }
    }

    @Async("aiTaskExecutor")
    @Transactional // 파일 생성, S3 업로드, DB 저장이 하나의 논리적 흐름으로 묶이도록 변경
    public void exportAndSendEmail(Long petitionId, String requesterEmail) {
        log.info("[Export] 청원 데이터 추출 시작. ID: {}, 요청자: {}", petitionId, requesterEmail);
        File tempZipFile = null;

        try {
            Petition petition = petitionRepository.findById(petitionId).orElseThrow();
            // 요청자의 User 엔티티 조회 (DB 저장을 위함)
            User requester = userRepository.findByEmail(requesterEmail)
                    .orElseThrow(() -> new IllegalArgumentException("요청자 정보를 찾을 수 없습니다."));
            List<Signature> signatures = signatureRepository.findAllByPetitionForExport(petition);
            
            // 1. 통계 데이터 추출
            List<Object[]> messageCounts = signatureRepository.countMessagesByPetition(petition);
            List<Object[]> gradeData = signatureRepository.countGradeByPetition(petition);
            List<Object[]> statusData = signatureRepository.countEnrollmentStatusByPetition(petition);
            List<Object[]> deptData = signatureRepository.countPrimaryDepartmentByPetition(petition);

            // 2. AI 요약 데이터 생성
                String combinedSignatures = messageCounts.stream()
                    .map(obj -> "- " + obj[0] + " (" + obj[1] + "명)")
                    .collect(Collectors.joining("\n"));
                String aiSummary = aiService.summarizePetitionSignatures(combinedSignatures, petition.getTitle(), petition.getContent());

            // 3. 통계 차트 (Base64) 생성
            String gradeChart = generatePieChartBase64("학년 분포", gradeData);
            String statusChart = generatePieChartBase64("재학 상태 분포", statusData);
            String deptChart = generatePieChartBase64("학과 분포", deptData);

            // 4. 파일 및 ZIP 네이밍 규칙 적용 (덮어쓰기 방지를 위해 초 단위까지 포함)
            // LocalDate를 LocalDateTime으로 변경하고 패턴에 HHmmss 추가
            String formattedDate = java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMdd_HHmmss"));
            String safeTitle = petition.getTitle().replaceAll("[^a-zA-Z0-9가-힣]", "_").replaceAll("_+", "_");
            if (safeTitle.length() > 10) safeTitle = safeTitle.substring(0, 10);
            
            String zipFileName = String.format("[CampusYA]_청원리포트_%d번_%s_%s.zip", petitionId, safeTitle, formattedDate);
            String zipPassword = generateRandomPassword(); // 강력한 8자리 랜덤 비밀번호
            
            tempZipFile = File.createTempFile("campusya_export_", ".zip");
            
            try (ZipFile zipFile = new ZipFile(tempZipFile, zipPassword.toCharArray())) {
                
                // PDF 1: 요약 보고서 (학교 제출 및 대외 공개 가능)
                byte[] summaryPdf = renderPdf("report-template", petition, aiSummary, gradeChart, statusChart, deptChart, gradeData, statusData, deptData, false, null);
                addBytesToZip(zipFile, summaryPdf, "01_청원_요약_보고서(공개가능).pdf");

                // PDF 2: 전체 의견 원본 보고서 (학교 본부 제출용)
                byte[] fullOpinionPdf = renderPdf("report-template", petition, null, null, null, null, null, null, null, true, signatures);
                addBytesToZip(zipFile, fullOpinionPdf, "02_청원_전체의견_보고서(학교제출용).pdf");

                // Excel: 동의자 목록 및 매핑 정보 (학생회 내부 검증용 절대 보안)
                byte[] excelBytes = generateExcel(petition, signatures);
                addBytesToZip(zipFile, excelBytes, "03_청원_동의자_학생정보(학생회_내부검증용_절대유출금지).xlsx");

                if (petition.getAuthorStudentIdImageUrl() != null) {
                    try (InputStream is = s3UploadService.downloadPrivateFileAsInputStream(petition.getAuthorStudentIdImageUrl())) {
                        if (is != null) {
                            String emailId = petition.getUser().getEmail().split("@")[0];
                            // 작성자 이미지는 헷갈리지 않게 '청원작성자_학생증_' 접두어 사용
                            String mappedImageName = String.format("images/청원작성자_학생증_%s.jpg", emailId);
                            
                            ZipParameters params = new ZipParameters();
                            params.setFileNameInZip(mappedImageName);
                            params.setEncryptFiles(true);
                            params.setEncryptionMethod(EncryptionMethod.AES);
                            zipFile.addStream(is, params);
                        }
                    } catch (Exception e) {
                        log.warn("청원 작성자 이미지 스트리밍 실패 (ID: {}): {}", petition.getId(), e.getMessage());
                    }
                }

                // 이미지: S3 스트리밍 압축 (직관적인 네이밍 매핑)
                int idx = 1;
                for (Signature sig : signatures) {
                    if (sig.getSignerStudentIdImageUrl() != null) {
                        try (InputStream is = s3UploadService.downloadPrivateFileAsInputStream(sig.getSignerStudentIdImageUrl())) {
                            if (is != null) {
                                String emailId = sig.getUser().getEmail().split("@")[0];
                                String mappedImageName = String.format("images/학생증_%04d_%s.jpg", idx, emailId);
                                
                                ZipParameters params = new ZipParameters();
                                params.setFileNameInZip(mappedImageName);
                                params.setEncryptFiles(true);
                                params.setEncryptionMethod(EncryptionMethod.AES);
                                zipFile.addStream(is, params);
                            }
                        } catch (Exception e) {
                            log.warn("이미지 스트리밍 실패 (ID: {}): {}", sig.getId(), e.getMessage());
                        }
                    }
                    idx++;
                }
            }

            String s3Key = "export/" + zipFileName;
            s3Client.putObject(PutObjectRequest.builder().bucket(privateBucketName).key(s3Key).build(), 
                               RequestBody.fromFile(tempZipFile));

            // 24시간 제한
            Duration expiresIn = Duration.ofHours(24);
            String downloadUrl = s3UploadService.generatePresignedUrl(s3Key, expiresIn); 
            
            // ==========================================
            // [추가] 5. Export 메타데이터 DB 저장
            // ==========================================
            String encryptedPassword = encryptionUtil.encrypt(zipPassword);
            
            PetitionExport exportEntity = PetitionExport.builder()
                    .petition(petition)
                    .requestedByUser(requester)
                    .s3Key(s3Key)
                    .encryptedZipPassword(encryptedPassword)
                    .requesterEmail(requesterEmail)
                    .expiresAt(LocalDateTime.now().plus(expiresIn))
                    .build();
                    
            petitionExportRepository.save(exportEntity);
            log.info("[Export] 메타데이터 DB 저장 완료 (Export ID: {})", exportEntity.getId());
            // ==========================================

            sendSuccessEmail(requesterEmail, petition.getTitle(), downloadUrl, zipPassword, formattedDate);
            
            log.info("[Export] 추출 파이프라인 성공. (ZIP: {})", zipFileName);

        } catch (Exception e) {
            log.error("[Export] 데이터 추출 중 오류 발생", e);
        } finally {
            if (tempZipFile != null && tempZipFile.exists()) tempZipFile.delete(); 
        }
    }

    private String generateRandomPassword() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@";
        StringBuilder sb = new StringBuilder();
        Random rnd = new SecureRandom();
        for (int i = 0; i < 8; i++) sb.append(chars.charAt(rnd.nextInt(chars.length())));
        return sb.toString();
    }

    private String generatePieChartBase64(String title, List<Object[]> data) {
        if (data == null || data.isEmpty()) return null;
        PieChart chart = new PieChartBuilder().width(500).height(350).title(title).build();
        chart.getStyler().setBaseFont(awtChartFont);
        chart.getStyler().setLegendFont(awtChartFont);
        chart.getStyler().setChartTitleFont(awtChartFont.deriveFont(16f));

        for (Object[] row : data) {
            String label = row[0] != null ? String.valueOf(row[0]) : "미상";
            chart.addSeries(label, ((Number) row[1]).doubleValue());
        }
        try {
            byte[] imageBytes = BitmapEncoder.getBitmapBytes(chart, BitmapEncoder.BitmapFormat.PNG);
            return Base64.getEncoder().encodeToString(imageBytes);
        } catch (IOException e) {
            return null;
        }
    }

    private byte[] renderPdf(String templateName, Petition petition, String aiSummary, String chart1, String chart2, String chart3, 
                             List<Object[]> gradeData, List<Object[]> statusData, List<Object[]> deptData, 
                             boolean isFullList, List<Signature> signatures) throws Exception {
        Context context = new Context();
        context.setVariable("petition", petition);
        context.setVariable("isFullList", isFullList);
        context.setVariable("aiSummary", aiSummary);
        context.setVariable("chart1", chart1);
        context.setVariable("chart2", chart2);
        context.setVariable("chart3", chart3);
        context.setVariable("gradeData", gradeData);
        context.setVariable("statusData", statusData);
        context.setVariable("deptData", deptData);
        context.setVariable("signatures", signatures);

        String html = templateEngine.process(templateName, context);
        
        try (ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            ITextRenderer renderer = new ITextRenderer();
            
            // 한글 폰트 적용 (반드시 src/main/resources/fonts/NanumGothic.ttf 가 있어야 함)
            ClassPathResource fontResource = new ClassPathResource("fonts/NanumGothic.ttf");
            if (fontResource.exists()) {
                renderer.getFontResolver().addFont(fontResource.getURL().toString(), BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            }
            
            renderer.setDocumentFromString(html);
            renderer.layout();
            renderer.createPDF(os);
            return os.toByteArray();
        }
    }

    private byte[] generateExcel(Petition petition, List<Signature> signatures) throws IOException {
        try (SXSSFWorkbook workbook = new SXSSFWorkbook(100); ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            
            // 시트 1: 강력한 법적 고지
            Sheet warnSheet = workbook.createSheet("🚨 필독_법적책임고지");
            Row warnRow1 = warnSheet.createRow(1);
            warnRow1.createCell(1).setCellValue("※ 본 엑셀 파일 및 첨부된 학생증 사본은 청원 서명자의 진위 여부를 파악하기 위한 [학생회 내부 검증 용도]로만 제공됩니다.");
            Row warnRow2 = warnSheet.createRow(3);
            warnRow2.createCell(1).setCellValue("[경고] 본 파일 및 학생증 원본 데이터는 학교 본부 및 외부 기관에 절대 제출하거나 제공해서는 안 됩니다.");
            Row warnRow3 = warnSheet.createRow(5);
            warnRow3.createCell(1).setCellValue("학교 측에 청원 결과를 전달할 때는 동봉된 '청원 요약 보고서(PDF)' 및 '전체 의견 보고서(PDF)'만 제출하시기 바랍니다.");
            Row warnRow4 = warnSheet.createRow(7);
            warnRow4.createCell(1).setCellValue("내부 검증 목적이 달성된 후에는 본 엑셀 파일과 이미지 원본을 즉시 영구 삭제해야 합니다.");
            
            // 시트 2: 학생 데이터 매핑
            Sheet dataSheet = workbook.createSheet("동의자_데이터_목록");
            Row header = dataSheet.createRow(0);
            header.createCell(0).setCellValue("연번");
            header.createCell(1).setCellValue("학교 인증용 이메일");
            header.createCell(2).setCellValue("입학년도");
            header.createCell(3).setCellValue("학년");
            header.createCell(4).setCellValue("주전공 학과");
            header.createCell(5).setCellValue("동의 의견 원본");
            header.createCell(6).setCellValue("매핑된 학생증 파일명 (images 폴더 참조)");

            int rowIdx = 1;
            for (Signature sig : signatures) {
                Row row = dataSheet.createRow(rowIdx);
                
                String emailId = sig.getUser().getEmail().split("@")[0];
                String mappedImageName = sig.getSignerStudentIdImageUrl() != null ? String.format("images/학생증_%04d_%s.jpg", rowIdx, emailId) : "미제출";
                
                // 주전공 찾기
                String primaryDept = sig.getUser().getDepartments().stream()
                        .filter(ud -> ud.getId().getMajorType().name().equals("PRIMARY"))
                        .map(ud -> ud.getDepartment().getName())
                        .findFirst().orElse("미등록");

                row.createCell(0).setCellValue(rowIdx);
                row.createCell(1).setCellValue(sig.getUser().getEmail());
                row.createCell(2).setCellValue(sig.getUser().getEntranceYear() != null ? String.valueOf(sig.getUser().getEntranceYear()) : "-");
                row.createCell(3).setCellValue(sig.getUser().getGrade() != null ? String.valueOf(sig.getUser().getGrade()) : "-");
                row.createCell(4).setCellValue(primaryDept);
                row.createCell(5).setCellValue(sig.getMessage());
                row.createCell(6).setCellValue(mappedImageName);
                rowIdx++;
            }
            // 시트 3: 청원 작성자 정보 추가
            Sheet creatorSheet = workbook.createSheet("청원_작성자_정보");
            Row creatorHeader = creatorSheet.createRow(0);
            creatorHeader.createCell(0).setCellValue("구분");
            creatorHeader.createCell(1).setCellValue("이메일(ID)");
            creatorHeader.createCell(2).setCellValue("입학년도");
            creatorHeader.createCell(3).setCellValue("학년");
            creatorHeader.createCell(4).setCellValue("주전공 학과");
            creatorHeader.createCell(5).setCellValue("매핑된 학생증 파일명");

            Row creatorRow = creatorSheet.createRow(1);
            com.campusya.domain.user.User creator = petition.getUser();
            String creatorEmailId = creator.getEmail().split("@")[0];
            String creatorImageName = petition.getAuthorStudentIdImageUrl() != null 
                    ? String.format("images/청원작성자_학생증_%s.jpg", creatorEmailId) 
                    : "미제출";

            String creatorPrimaryDept = creator.getDepartments().stream()
                    .filter(ud -> ud.getId().getMajorType().name().equals("PRIMARY"))
                    .map(ud -> ud.getDepartment().getName())
                    .findFirst().orElse("미등록");

            creatorRow.createCell(0).setCellValue("작성자(대표)");
            creatorRow.createCell(1).setCellValue(creator.getEmail());
            creatorRow.createCell(2).setCellValue(creator.getEntranceYear() != null ? String.valueOf(creator.getEntranceYear()) : "-");
            creatorRow.createCell(3).setCellValue(creator.getGrade() != null ? String.valueOf(creator.getGrade()) : "-");
            creatorRow.createCell(4).setCellValue(creatorPrimaryDept);
            creatorRow.createCell(5).setCellValue(creatorImageName);

            workbook.write(os);
            return os.toByteArray();
        }
    }

    private void addBytesToZip(ZipFile zipFile, byte[] data, String fileName) throws Exception {
        ZipParameters params = new ZipParameters();
        params.setFileNameInZip(fileName);
        params.setEncryptFiles(true);
        params.setEncryptionMethod(EncryptionMethod.AES);
        try (InputStream is = new ByteArrayInputStream(data)) {
            zipFile.addStream(is, params);
        }
    }

    private void sendSuccessEmail(String to, String petitionTitle, String url, String password, String date) throws Exception {
        Resend resend = new Resend(resendApiKey);
        String html = String.format("""
            <div style='font-family: sans-serif; line-height: 1.6;'>
                <h2>[CampusYA] 청원 데이터 추출 완료 안내</h2>
                <p><b>'%s'</b> 청원의 공식 리포트 및 검증용 데이터 추출이 완료되었습니다.</p>
                <p><a href='%s' target='_blank' style='display:inline-block; padding:10px 20px; background:#0056b3; color:#fff; text-decoration:none; border-radius:5px;'>압축 파일 다운로드</a></p>
                <p>보안을 위해 위 링크는 <b>24시간 뒤에 만료</b>됩니다.</p>
                <br>
                <div style='background:#f4f4f4; padding:15px; border-radius:5px;'>
                    <p style='margin:0;'><b>🔑 압축 해제 비밀번호:</b> <span style='font-size:18px; color:#d9534f; font-weight:bold;'>%s</span></p>
                </div>
                <br>
                <h3 style='color:#d9534f;'>🚨 [필독] 데이터 관리 및 보안 지침</h3>
                <ul>
                    <li><b>요약 보고서 (PDF):</b> 대외 공개 및 홍보용으로 사용 가능합니다.</li>
                    <li><b>전체 의견 보고서 (PDF):</b> 익명성이 보장된 자료로, <b>학교 본부 공식 제출용</b>으로만 사용하세요.</li>
                    <li><b>동의자 목록 (Excel) & 학생증 사본 (images):</b> 학생회 내부의 재학생 진위 검증용입니다. <b>절대 외부에 유출하거나 학교 측에 제출하지 마시고, 검증 즉시 영구 파기</b> 바랍니다.</li>
                </ul>

                <hr style='border: 0; border-top: 1px solid #eee; margin: 20px 0;'>
                <p style='font-size: 13px; color: #555; margin-bottom: 0;'>
                    <b>※ 문제 발생 시 <a href='mailto:admin@campusya.kr' style='color:#0056b3; text-decoration:underline;'>admin@campusya.kr</a> 혹은 010-6371-1256으로 연락 부탁드립니다.</b>
                </p>

            </div>
            """, petitionTitle, url, password);

        resend.emails().send(SendEmailRequest.builder()
                .from("CampusYA Admin <admin@campusya.kr>")
                .to(to)
                .subject("[CampusYA] 청원 리포트 데이터 추출이 완료되었습니다. (" + date + ")")
                .html(html)
                .build());
    }

    /**
     * [추가] 관리자가 과거 추출 내역의 비밀번호와 새 다운로드 링크를 조회하는 기능
     * 권한(Admin/StudentCouncil) 체크는 Controller/ServiceImpl 단에서 수행된다고 가정합니다.
     */
    @Transactional(readOnly = true)
    public com.campusya.dto.petition.ExportReissueResponseDto reissueExportData(Long exportId) {
        // 1. 특정 추출 내역(Export) 조회
        com.campusya.domain.petition.PetitionExport export = petitionExportRepository.findById(exportId)
                .orElseThrow(() -> new IllegalArgumentException("해당 추출 내역(Export ID)이 존재하지 않습니다."));

        // 2. DB에 저장된 암호문(AES)을 평문 비밀번호로 복호화
        String plainPassword = encryptionUtil.decrypt(export.getEncryptedZipPassword());

        // 3. 기존 링크는 만료되었을 수 있으므로 s3Key를 기반으로 24시간짜리 링크 재발급
        String newDownloadUrl = s3UploadService.generatePresignedUrl(export.getS3Key(), Duration.ofHours(24));

        return new com.campusya.dto.petition.ExportReissueResponseDto(
                newDownloadUrl, 
                plainPassword, 
                export.getCreatedAt(),
                export.getRequesterEmail()
        );
    }
}