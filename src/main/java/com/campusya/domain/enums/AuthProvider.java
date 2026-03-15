package com.campusya.domain.enums;

/**
 * 로그인 제공자(Provider)를 정의하는 Enum 클래스입니다.
 * LOCAL: 기존 이메일/비밀번호 가입 유저
 * KAKAO, GOOGLE, APPLE: 소셜 로그인 유저
 */
public enum AuthProvider {
    LOCAL,
    KAKAO,
    GOOGLE,
    APPLE
}