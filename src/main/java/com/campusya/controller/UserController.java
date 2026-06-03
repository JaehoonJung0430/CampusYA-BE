package com.campusya.controller;

import com.campusya.domain.enums.PetitionSortType;
import com.campusya.domain.enums.PostSortType;
import com.campusya.dto.ErrorResponseDto;
import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto; // 👈 [복구] Import 추가
import com.campusya.dto.petition.PetitionResponseDto;
import com.campusya.dto.user.UserResponseDto;
import com.campusya.dto.user.UserUpdateRequestDto;
import com.campusya.dto.user.PasswordUpdateRequestDto;
import com.campusya.dto.character.CharacterUpdateRequestDto;
import com.campusya.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;
import com.campusya.dto.term.TermConsentToggleResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import com.campusya.dto.term.TermConsentResponseDto;
import org.springframework.web.bind.annotation.GetMapping;
import java.util.List;

@Tag(name = "User", description = "내 정보 (마이페이지) 및 내 활동 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/users")
public class UserController {

    private final UserService userService;

    @Operation(
            summary = "내 정보 조회 (마이페이지)",
            description = """
                    현재 로그인한 사용자의 모든 정보를 조회합니다. (GET /home의 'userInfo'와 동일한 응답)
                    
                    앱의 '전역 상태(지갑)'에 저장된 사용자 정보가 오래되었거나,
                    프로필 수정 직후처럼 **정보 갱신**이 필요할 때 호출합니다.

                    **[🚨 프론트엔드 학생증 이미지(studentIdImageUrl) 처리 가이드]**
                    1. **캐싱 필수**: 3분 뒤 만료(403)되므로, 최초 로드 시 무조건 캐시에 넣고 사용해야 합니다.
                    2. **Refetch**: 마이페이지에서 '내 학생증' 탭으로 진입할 때는 URL이 만료되었을 수 있으니 API를 다시 호출해 갱신하세요.
                    """
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "내 정보 조회 성공"),
            @ApiResponse(responseCode = "400", description = "사용자 정보를 찾을 수 없는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @GetMapping("/me")
    public ResponseEntity<UserResponseDto> getMyInfo() {
        UserResponseDto response = userService.getMyInfo();
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "내 정보 수정", description = "현재 로그인한 사용자의 정보를 수정합니다. (닉네임, 사용자 타입, 학년, 재학상태, 학과 목록 등)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "정보 수정 성공"),
            @ApiResponse(responseCode = "400", description = "닉네임 중복, 학과 ID 오류 등 잘못된 요청 값", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PatchMapping("/me")
    public ResponseEntity<Void> updateMyInfo(@RequestBody @Validated UserUpdateRequestDto dto) {
        userService.updateMyInfo(dto);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "회원 탈퇴 (논리 삭제)", description = "현재 로그인한 사용자의 계정을 탈퇴(비활성화) 처리합니다. 계정 정보는 즉시 익명화되고 RefreshToken은 삭제됩니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "회원 탈퇴 성공"),
            @ApiResponse(responseCode = "400", description = "사용자 정보를 찾을 수 없는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteMyAccount() {
        userService.deleteMyAccount();
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "내가 쓴 게시글 목록 조회",
               description = "현재 로그인한 사용자가 작성한 게시글 목록을 조회합니다.\n\n" +
                             "**[규칙]**\n" +
                             "1. 삭제(`isDeleted`)되거나 숨김(`isHidden`) 처리된 글은 제외됩니다.")
    @GetMapping("/me/posts")
    public ResponseEntity<Page<PostListResponseDto>> getMyPosts(
            @Parameter(description = "조회할 페이지 번호 (0부터 시작)", example = "0") 
            @RequestParam(defaultValue = "0") int page,
            
            @Parameter(description = "한 페이지에 보여줄 개수", example = "10") 
            @RequestParam(defaultValue = "10") int size,
            
            @Parameter(description = "정렬 기준", 
                       schema = @Schema(
                           type = "string", 
                           allowableValues = {"LATEST", "OLDEST", "LIKE", "COMMENT", "SCRAP"},
                           defaultValue = "LATEST"
                       )) 
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        PostSortType sortType = PostSortType.valueOf(sort.toUpperCase());
        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        
        return ResponseEntity.ok(userService.getMyPosts(pageable));
    }

    @Operation(summary = "내가 쓴 댓글 목록 조회",
               description = "현재 로그인한 사용자가 작성한 댓글 목록을 조회합니다.\n\n" +
                             "**[규칙]**\n" +
                             "1. 삭제(`isDeleted`)되거나 숨김(`isHidden`) 처리된 글은 제외됩니다.")
    @GetMapping("/me/comments")
    public ResponseEntity<Page<CommentResponseDto>> getMyComments(
            @Parameter(description = "조회할 페이지 번호 (0부터 시작)", example = "0") 
            @RequestParam(defaultValue = "0") int page,
            
            @Parameter(description = "한 페이지에 보여줄 개수", example = "10") 
            @RequestParam(defaultValue = "10") int size,
            
            @Parameter(description = "정렬 기준", 
                       schema = @Schema(
                           type = "string", 
                           allowableValues = {"LATEST", "OLDEST", "LIKE", "COMMENT", "SCRAP"},
                           defaultValue = "LATEST"
                       )) 
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        PostSortType sortType = PostSortType.valueOf(sort.toUpperCase());
        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        
        return ResponseEntity.ok(userService.getMyComments(pageable));
    }

    @Operation(summary = "내가 좋아요 한 게시글 목록",
               description = "현재 로그인한 사용자가 '좋아요'를 누른 게시글 목록을 조회합니다.\n\n" +
                             "**[규칙]**\n" +
                             "1. 원본 글이 삭제(`isDeleted`)되거나 숨김(`isHidden`) 처리된 경우 제외됩니다.")
    @GetMapping("/me/liked-posts")
    public ResponseEntity<Page<PostListResponseDto>> getMyLikedPosts(
            @Parameter(description = "조회할 페이지 번호 (0부터 시작)", example = "0") 
            @RequestParam(defaultValue = "0") int page,
            
            @Parameter(description = "한 페이지에 보여줄 개수", example = "10") 
            @RequestParam(defaultValue = "10") int size,
            
            @Parameter(description = "정렬 기준", schema = @Schema(type = "string", allowableValues = {"LATEST", "OLDEST", "LIKE", "COMMENT", "SCRAP"}, defaultValue = "LATEST")) 
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        Sort sortObj = convertSortForRelation(sort); 
        Pageable pageable = PageRequest.of(page, size, sortObj);
        
        return ResponseEntity.ok(userService.getMyLikedPosts(pageable));
    }

    @Operation(summary = "내가 좋아요 한 댓글 목록", description = "현재 로그인한 사용자가 '좋아요'를 누른 댓글 목록을 조회합니다.\n\n" +
                             "**[규칙]**\n" +
                             "1. 원본 댓글이 삭제(`isDeleted`)되거나 숨김(`isHidden`) 처리된 경우 제외됩니다.")
    @GetMapping("/me/liked-comments")
    public ResponseEntity<Page<CommentResponseDto>> getMyLikedComments(
            @Parameter(description = "조회할 페이지 번호 (0부터 시작)", example = "0") 
            @RequestParam(defaultValue = "0") int page,
            
            @Parameter(description = "한 페이지에 보여줄 개수", example = "10") 
            @RequestParam(defaultValue = "10") int size,
            
            @Parameter(description = "정렬 기준", schema = @Schema(type = "string", allowableValues = {"LATEST", "OLDEST", "LIKE", "COMMENT", "SCRAP"}, defaultValue = "LATEST")) 
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        Sort sortObj = convertSortForCommentRelation(sort);
        Pageable pageable = PageRequest.of(page, size, sortObj);
        return ResponseEntity.ok(userService.getMyLikedComments(pageable));
    }

    @Operation(
            summary = "프로필 이미지 업로드/변경",
            description = "새로운 프로필 이미지를 업로드(multipart/form-data)합니다. 기존 이미지는 삭제됩니다.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE)
            )
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "프로필 이미지 변경 성공"),
            @ApiResponse(responseCode = "400", description = "이미지 파일이 비어있는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "413", description = "파일 용량 초과 (10MB 제한)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PatchMapping(value = "/me/profile-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> updateProfileImage(
            @Schema(description = "업로드할 이미지 파일 (form-data key: 'image')")
            @RequestParam("image") MultipartFile imageFile
    ) throws IOException {
        userService.updateProfileImage(imageFile);
        return ResponseEntity.ok().build();
    }

    // 모바일 학생증 업로드 API
    @Operation(
            summary = "내 학생증 이미지 등록/수정",
            description = """
                    모바일 학생증 캡처본을 프라이빗 스토리지에 업로드합니다. 마이페이지 및 청원 모달에서 재활용하세요.
                    
                    **[🚨 청원 작성/동의 플로우 가이드]**
                    - 백엔드는 청원 요청 시 학생증 `null` 여부만 확인하여 없으면 에러를 띄웁니다.
                    - 서버는 학생증의 '최신 여부'를 판단하지 않습니다. 최신 여부는 유저의 판단이며, 유저가 '최신 상태가 맞다'고 하면 바로 청원 작성/동의로 넘어가면 됩니다.
                    - 유저가 '최신화하겠다'고 할 때 이 API를 호출해 사진을 덮어씌웁니다.
                    """,
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE)
            )
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "학생증 이미지 갱신 성공"),
            @ApiResponse(responseCode = "400", description = "이미지 파일이 비어있는 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
            @ApiResponse(responseCode = "413", description = "파일 용량 초과 (10MB 제한)", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PatchMapping(value = "/me/student-id", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> updateStudentIdImage(
            @Schema(description = "업로드할 학생증 이미지 파일 (form-data key: 'image')")
            @RequestParam("image") MultipartFile imageFile
    ) throws IOException {
        userService.updateStudentIdImage(imageFile);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "비밀번호 변경", description = "현재 비밀번호를 확인한 후, 새 비밀번호로 변경합니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "비밀번호 변경 성공"),
            @ApiResponse(responseCode = "400", description = "현재 비밀번호가 일치하지 않거나, 새 비밀번호가 유효성 검사에 실패한 경우", content = @Content(schema = @Schema(implementation = ErrorResponseDto.class)))
    })
    @PatchMapping("/me/password")
    public ResponseEntity<Void> updatePassword(@RequestBody @Validated PasswordUpdateRequestDto dto) {
        userService.updatePassword(dto);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "내가 스크랩한 공지사항 목록")
    @GetMapping("/me/scrapped-notices")
    public ResponseEntity<Page<NoticeListResponseDto>> getMyScrappedNotices(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
            // 공지사항 스크랩은 정렬 기능 미제공 (최신순 고정)
    ) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(userService.getMyScrappedNotices(pageable));
    }

    @Operation(summary = "내가 스크랩한 게시글 목록", 
               description = "현재 로그인한 사용자가 스크랩한 게시글 목록을 조회합니다.")
    @GetMapping("/me/scrapped-posts")
    public ResponseEntity<Page<PostListResponseDto>> getMyScrappedPosts(
            @Parameter(description = "조회할 페이지 번호 (0부터 시작)", example = "0") 
            @RequestParam(defaultValue = "0") int page,
            
            @Parameter(description = "한 페이지에 보여줄 개수", example = "10") 
            @RequestParam(defaultValue = "10") int size,
            
            @Parameter(description = "정렬 기준", schema = @Schema(type = "string", allowableValues = {"LATEST", "OLDEST", "LIKE", "COMMENT", "SCRAP"}, defaultValue = "LATEST")) 
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        Sort sortObj = convertSortForRelation(sort);
        Pageable pageable = PageRequest.of(page, size, sortObj);
        
        return ResponseEntity.ok(userService.getMyScrappedPosts(pageable));
    }

    @Operation(summary = "내가 작성한 청원 목록", description = "내가 작성한 청원 목록을 조회합니다.")
    @GetMapping("/me/petitions")
    public ResponseEntity<Page<PetitionResponseDto>> getMyPetitions(
            @Parameter(description = "페이지 번호") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "정렬 기준", schema = @Schema(type = "string", allowableValues = {"LATEST", "OLDEST", "POPULAR"}, defaultValue = "LATEST")) 
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        PetitionSortType sortType = getPetitionSortType(sort);
        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        return ResponseEntity.ok(userService.getMyPetitions(pageable));
    }

    @Operation(summary = "내가 동의한 청원 목록", description = "내가 동의한 청원 목록을 조회합니다.")
    @GetMapping("/me/signed-petitions")
    public ResponseEntity<Page<PetitionResponseDto>> getMySignedPetitions(
            @Parameter(description = "페이지 번호") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "정렬 기준", schema = @Schema(type = "string", allowableValues = {"LATEST", "OLDEST", "POPULAR"}, defaultValue = "LATEST")) 
            @RequestParam(defaultValue = "LATEST") String sort
    ) {
        PetitionSortType sortType = getPetitionSortType(sort);
        Pageable pageable = PageRequest.of(page, size, sortType.getSort());
        return ResponseEntity.ok(userService.getMySignedPetitions(pageable, sortType));
    }

    @Operation(summary = "내 메인 캐릭터 변경", description = "홈 화면과 AI 채팅 기본값으로 사용할 캐릭터를 변경합니다.")
    @PatchMapping("/me/character")
    public ResponseEntity<Void> updateMyCharacter(@RequestBody @Validated CharacterUpdateRequestDto dto) {
        userService.updateMyCharacter(dto);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "선택 약관 동의/철회 토글", description = "마이페이지의 '정보 동의 설정'에서 선택 약관(마케팅 수신 등)을 켜고 끕니다.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "토글 성공. 현재 상태(On/Off) 반환"),
            @ApiResponse(responseCode = "400", description = "필수 약관이거나 존재하지 않는 약관인 경우")
    })
    @PatchMapping("/me/terms/{termId}")
    public ResponseEntity<TermConsentToggleResponseDto> toggleTermConsent(
            @PathVariable Long termId,
            HttpServletRequest request) {

        // Spring Security에서 현재 로그인한 유저의 이메일 추출
        String email = SecurityContextHolder.getContext().getAuthentication().getName();

        // [증거 확보] IP 및 User-Agent 추출 (재동의 시 저장용)
        String ipAddress = request.getHeader("X-Forwarded-For");
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getRemoteAddr();
        }
        String userAgent = request.getHeader("User-Agent");

        TermConsentToggleResponseDto response = userService.toggleTermConsent(email, termId, ipAddress, userAgent);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "내 약관 동의 상태 조회", description = "마이페이지 '정보 동의 설정' 진입 시, 유저의 약관별 동의 상태(On/Off) 목록을 조회합니다.")
    @GetMapping("/me/terms")
    public ResponseEntity<List<TermConsentResponseDto>> getMyTermConsents() {
        // Spring Security에서 현재 로그인한 유저의 이메일 추출
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        
        List<TermConsentResponseDto> response = userService.getMyTermConsents(email);
        return ResponseEntity.ok(response);
    }

    private Sort convertSortForRelation(String sortStr) {
        PostSortType type;
        try {
            type = PostSortType.valueOf(sortStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            type = PostSortType.LATEST; 
        }

        if (type == PostSortType.LATEST || type == PostSortType.OLDEST) {
            return type.getSort();
        }

        // map 결과(Streamable)를 List로 변환 후 Sort.by로 감쌈
        List<Sort.Order> orders = type.getSort().stream().map(order -> {
            String property = order.getProperty();
            if (!property.startsWith("post.") && !property.equals("createdAt")) {
                return new Sort.Order(order.getDirection(), "post." + property);
            }
            return order;
        }).collect(Collectors.toList());

        return Sort.by(orders);
    }

    private Sort convertSortForCommentRelation(String sortStr) {
        PostSortType type;
        try {
            type = PostSortType.valueOf(sortStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            type = PostSortType.LATEST; 
        }

        if (type == PostSortType.LATEST || type == PostSortType.OLDEST) {
            return type.getSort();
        }

        List<Sort.Order> orders = type.getSort().stream().map(order -> {
            String property = order.getProperty();
            if (!property.startsWith("comment.") && !property.equals("createdAt")) {
                return new Sort.Order(order.getDirection(), "comment." + property);
            }
            return order;
        }).collect(Collectors.toList());

        return Sort.by(orders);
    }

    private PetitionSortType getPetitionSortType(String sort) {
        try {
            return PetitionSortType.valueOf(sort.toUpperCase());
        } catch (IllegalArgumentException e) {
            return PetitionSortType.LATEST;
        }
    }
}