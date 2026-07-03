package com.tumo.user.domain;

import com.tumo.global.error.BusinessException;
import com.tumo.global.error.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    private static final long INITIAL_CASH_BALANCE = 10_000_000L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(nullable = false, length = 50)
    private String nickname;

    @Column(name = "cash_balance", nullable = false)
    private Long cashBalance;

    /**
     * 낙관적 락 버전. 동시 주문 시 현금 잔고의 "읽기→검증→쓰기" 경합(TOCTOU)을 차단한다.
     * Hibernate가 갱신 시 자동 증가시키며, 커밋 시점에 버전이 어긋나면
     * OptimisticLockingFailureException이 발생한다. (ddl-auto: update로 컬럼 자동 생성)
     */
    @Version
    private Long version;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public User(String email, String passwordHash, String nickname) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.nickname = nickname;
        this.cashBalance = INITIAL_CASH_BALANCE;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public void decreaseCashBalance(Long amount) {
        if (cashBalance < amount) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_CASH);
        }

        this.cashBalance -= amount;
        this.updatedAt = LocalDateTime.now();
    }

    public void increaseCashBalance(Long amount) {
        this.cashBalance += amount;
        this.updatedAt = LocalDateTime.now();
    }
}
