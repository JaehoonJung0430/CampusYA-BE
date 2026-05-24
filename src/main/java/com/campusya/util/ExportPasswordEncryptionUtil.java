package com.campusya.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * ZIP 파일 비밀번호를 데이터베이스에 안전하게 저장하기 위한 암복호화 유틸리티 클래스입니다.
 * 양방향 암호화인 AES-256 (ECB 모드)을 사용합니다.
 * 주의: 실무 환경에서는 GCM/CBC 모드와 IV(초기화 벡터) 사용이 더 안전하지만,
 *       비밀번호의 길이가 짧고 랜덤성이 보장되므로 경량화를 위해 기본 ECB로 구현합니다.
 */
@Slf4j
@Component
public class ExportPasswordEncryptionUtil {

    private static final String ALGORITHM = "AES";
    
    // 환경변수에서 32바이트(256비트) 시크릿 키를 주입받습니다.
    // application.yml에 'encrypt.secret-key' 항목을 추가해야 합니다.
    private final SecretKeySpec secretKey;

    public ExportPasswordEncryptionUtil(@Value("${encrypt.secret-key}") String secretKeyString) {
        if (secretKeyString == null || secretKeyString.length() < 32) {
            throw new IllegalArgumentException("암호화 시크릿 키는 최소 32자 이상이어야 합니다.");
        }
        // 32바이트로 잘라서 키 생성 (AES-256)
        byte[] keyBytes = secretKeyString.substring(0, 32).getBytes(StandardCharsets.UTF_8);
        this.secretKey = new SecretKeySpec(keyBytes, ALGORITHM);
    }

    /**
     * 평문 비밀번호를 AES로 암호화하여 Base64 문자열로 반환합니다.
     */
    public String encrypt(String plainText) {
        try {
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey);
            byte[] encryptedBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(encryptedBytes);
        } catch (Exception e) {
            log.error("비밀번호 암호화 중 오류 발생", e);
            throw new RuntimeException("암호화 실패", e);
        }
    }

    /**
     * 암호화된 Base64 문자열을 평문 비밀번호로 복호화합니다.
     * 차후 어드민 페이지에서 비밀번호를 조회할 때 사용합니다.
     */
    public String decrypt(String encryptedText) {
        try {
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, secretKey);
            byte[] decodedBytes = Base64.getDecoder().decode(encryptedText);
            byte[] decryptedBytes = cipher.doFinal(decodedBytes);
            return new String(decryptedBytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("비밀번호 복호화 중 오류 발생", e);
            throw new RuntimeException("복호화 실패", e);
        }
    }
}