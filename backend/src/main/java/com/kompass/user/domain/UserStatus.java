package com.kompass.user.domain;

/** 피코칭자가 가입의 어느 단계에 있는지. */
// 실명 입력 전, 가입 승인 대기, 승인됨
public enum UserStatus {

	NAME_REQUIRED, PENDING, ACTIVE

}
