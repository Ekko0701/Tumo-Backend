package com.tumo.global.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    /**
     * 요청 본문, 쿼리 파라미터, 경로 변수 등의 입력값 검증에 실패한 경우.
     */
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "요청값이 올바르지 않습니다."),

    /**
     * 요청한 HTTP Method를 지원하지 않는 경우.
     */
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "지원하지 않는 HTTP 메서드입니다."),

    /**
     * 요청한 API 경로 또는 리소스를 찾을 수 없는 경우.
     */
    NOT_FOUND(HttpStatus.NOT_FOUND, "NOT_FOUND", "요청한 리소스를 찾을 수 없습니다."),

    /**
     * 회원가입 시 이미 사용 중인 이메일로 가입을 시도한 경우.
     */
    DUPLICATED_EMAIL(HttpStatus.CONFLICT, "DUPLICATED_EMAIL", "이미 사용 중인 이메일입니다."),

    /**
     * 로그인 시 이메일 또는 비밀번호가 일치하지 않는 경우.
     */
    INVALID_LOGIN(HttpStatus.UNAUTHORIZED, "INVALID_LOGIN", "이메일 또는 비밀번호가 올바르지 않습니다."),

    /**
     * 인증 토큰이 없거나, 만료되었거나, 서명이 올바르지 않은 경우.
     */
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "인증 토큰이 유효하지 않습니다."),

    /**
     * 인증된 사용자 식별자에 해당하는 회원을 찾을 수 없는 경우.
     */
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "사용자를 찾을 수 없습니다."),

    /**
     * 요청한 종목 코드에 해당하는 종목을 찾을 수 없는 경우.
     */
    STOCK_NOT_FOUND(HttpStatus.NOT_FOUND, "STOCK_NOT_FOUND", "종목을 찾을 수 없습니다."),

    /**
     * 주문 금액이 사용자의 현금 잔고보다 큰 경우.
     */
    INSUFFICIENT_CASH(HttpStatus.BAD_REQUEST, "INSUFFICIENT_CASH", "현금 잔고가 부족합니다."),

    /**
     * 매도 주문 수량이 사용자의 보유 수량보다 큰 경우.
     */
    INSUFFICIENT_HOLDING(HttpStatus.BAD_REQUEST, "INSUFFICIENT_HOLDING", "보유 수량이 부족합니다."),

    /**
     * 동일 사용자의 동시 주문으로 현금 잔고/보유 수량의 낙관적 락(@Version) 충돌이 발생한 경우.
     */
    ORDER_CONFLICT(
            HttpStatus.CONFLICT,
            "ORDER_CONFLICT",
            "다른 주문이 동시에 처리되어 충돌이 발생했습니다. 잠시 후 다시 시도해 주세요."
    ),

    /**
     * 주문 체결에 사용할 최신 현재가를 조회할 수 없는 경우.
     */
    STOCK_PRICE_UNAVAILABLE(
            HttpStatus.SERVICE_UNAVAILABLE,
            "STOCK_PRICE_UNAVAILABLE",
            "현재가를 조회할 수 없습니다."
    ),

    /**
     * 요청한 종목 랭킹 기준을 아직 지원하지 않는 경우.
     */
    STOCK_RANKING_NOT_SUPPORTED(
            HttpStatus.NOT_IMPLEMENTED,
            "STOCK_RANKING_NOT_SUPPORTED",
            "지원하지 않는 종목 랭킹 타입입니다."
    ),

    /**
     * 캔들(차트) 조회 기간이 올바르지 않은 경우(시작일이 종료일보다 이후이거나 미래 구간 등).
     */
    INVALID_CANDLE_RANGE(
            HttpStatus.BAD_REQUEST,
            "INVALID_CANDLE_RANGE",
            "캔들 조회 기간이 올바르지 않습니다."
    ),

    /**
     * 캔들(차트) 데이터를 조회할 수 없는 경우.
     */
    CANDLE_DATA_UNAVAILABLE(
            HttpStatus.SERVICE_UNAVAILABLE,
            "CANDLE_DATA_UNAVAILABLE",
            "캔들 데이터를 조회할 수 없습니다."
    ),

    /**
     * 서버 내부에서 예상하지 못한 오류가 발생한 경우.
     */
    INTERNAL_SERVER_ERROR(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "INTERNAL_SERVER_ERROR",
            "서버 내부 오류가 발생했습니다."
    );

    private final HttpStatus status;
    private final String code;
    private final String message;
}
