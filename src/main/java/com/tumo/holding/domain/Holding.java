package com.tumo.holding.domain;

import com.tumo.global.error.BusinessException;
import com.tumo.global.error.ErrorCode;
import com.tumo.stock.domain.stock.Stock;
import com.tumo.user.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(
        name = "holdings",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_holdings_user_stock",
                columnNames = {"user_id", "stock_id"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Holding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stock_id", nullable = false)
    private Stock stock;

    @Column(nullable = false)
    private Long quantity;

    @Column(name = "average_price", nullable = false)
    private Long averagePrice;

    /**
     * 낙관적 락 버전. 동시 주문 시 보유 수량의 "읽기→검증→쓰기" 경합(TOCTOU)을 차단한다.
     * Hibernate가 갱신 시 자동 증가시키며, 커밋 시점에 버전이 어긋나면
     * OptimisticLockingFailureException이 발생한다. (ddl-auto: update로 컬럼 자동 생성)
     */
    @Version
    private Long version;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Holding(User user, Stock stock, Long quantity, Long averagePrice) {
        this.user = user;
        this.stock = stock;
        this.quantity = quantity;
        this.averagePrice = averagePrice;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 추가 매수 수량과 체결가를 현재 보유 상태에 반영하고 평균 매입가를 재계산한다.
     */
    public void buy(Long quantity, Long price) {
        long totalQuantity = this.quantity + quantity;
        long totalAmount = this.averagePrice * this.quantity + price * quantity;

        this.quantity = totalQuantity;
        this.averagePrice = totalAmount / totalQuantity;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 매도 수량만큼 보유 수량을 차감한다. 평균 매입가는 변하지 않는다.
     * 보유 수량보다 많이 매도하려 하면 예외를 던진다.
     */
    public void sell(Long quantity) {
        if (this.quantity < quantity) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_HOLDING);
        }

        this.quantity -= quantity;
        this.updatedAt = LocalDateTime.now();
    }
}
