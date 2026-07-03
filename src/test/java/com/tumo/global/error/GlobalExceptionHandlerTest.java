package com.tumo.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import com.tumo.holding.domain.Holding;
import com.tumo.user.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler globalExceptionHandler = new GlobalExceptionHandler();

    @Test
    void handleHttpMessageNotReadableException() {
        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleHttpMessageNotReadableException(
                new HttpMessageNotReadableException("Required request body is missing", null)
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(ErrorCode.INVALID_REQUEST.getCode());
        assertThat(response.getBody().fieldErrors()).isEmpty();
    }

    @Test
    void handleMissingServletRequestParameterException() {
        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleMissingServletRequestParameterException(
                new MissingServletRequestParameterException("email", "String")
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(ErrorCode.INVALID_REQUEST.getCode());
        assertThat(response.getBody().fieldErrors()).hasSize(1);
        assertThat(response.getBody().fieldErrors().getFirst().field()).isEqualTo("email");
    }

    @Test
    void handleHttpRequestMethodNotSupportedException() {
        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleHttpRequestMethodNotSupportedException(
                new HttpRequestMethodNotSupportedException("GET")
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(ErrorCode.METHOD_NOT_ALLOWED.getCode());
    }

    @Test
    void handleNotFoundException() {
        ResponseEntity<ErrorResponse> response = globalExceptionHandler.handleNotFoundException(
                new NoResourceFoundException(HttpMethod.GET, "/unknown", null)
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(ErrorCode.NOT_FOUND.getCode());
    }

    /**
     * 매수 동시 주문에서 User.cashBalance 갱신이 낙관적 락 충돌을 일으킨 경우.
     * 현금 잔고 버전이 어긋나면 409 ORDER_CONFLICT로 매핑되어야 한다.
     */
    @Test
    void handleOptimisticLockingFailureExceptionFromUserReturnsConflict() {
        OptimisticLockingFailureException exception =
                new ObjectOptimisticLockingFailureException(User.class, 1L);

        ResponseEntity<ErrorResponse> response =
                globalExceptionHandler.handleOptimisticLockingFailureException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(ErrorCode.ORDER_CONFLICT.getCode());
        assertThat(response.getBody().message()).isEqualTo(ErrorCode.ORDER_CONFLICT.getMessage());
    }

    /**
     * 매도 동시 주문에서 Holding.quantity 차감이 낙관적 락 충돌을 일으킨 경우.
     * 보유 수량 버전이 어긋나면 409 ORDER_CONFLICT로 매핑되어야 한다.
     */
    @Test
    void handleOptimisticLockingFailureExceptionFromHoldingReturnsConflict() {
        OptimisticLockingFailureException exception =
                new ObjectOptimisticLockingFailureException(Holding.class, 1L);

        ResponseEntity<ErrorResponse> response =
                globalExceptionHandler.handleOptimisticLockingFailureException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(ErrorCode.ORDER_CONFLICT.getCode());
    }
}
