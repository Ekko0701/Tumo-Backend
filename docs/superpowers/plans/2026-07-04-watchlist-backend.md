# 관심종목 백엔드 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 관심종목(watchlist) CRUD API를 추가한다 — 추가/삭제(멱등), 관심 여부 조회, 관심종목 목록(기존 종목 목록과 동일한 `StockPageResponse`로 시세 포함).

**Architecture:** `Holding` 도메인을 미러한 `WatchlistItem` 엔티티(user+stock 유니크 제약, `@Version` 불필요)를 추가한다. 관심종목 목록의 시세 합성은 `StockService`에서 `toResponses(List<Stock>)`를 public으로 추출해 재사용한다(DRY). 인증은 기존대로 `Authentication` principal → `(Long) userId`.

**Tech Stack:** Spring Boot, JPA(`ddl-auto: update`로 테이블/컬럼 자동 생성), JUnit5 + Mockito + AssertJ. 신규 의존성 없음.

## Global Constraints

- **패키지**: `com.tumo.watchlist.{domain, repository, service, controller, dto}`.
- **인증**: 모든 `/api/v1/watchlist/**`는 `SecurityConfig`의 `.anyRequest().authenticated()`로 자동 보호됨(별도 설정 불필요). userId = `(Long) authentication.getPrincipal()`.
- **응답 형태**: 관심종목 목록은 신규 DTO를 만들지 말고 기존 `com.tumo.stock.dto.StockPageResponse`(record: `List<StockResponse> stocks, Integer page, Integer size, Boolean hasNext`)를 재사용.
- **시세 합성**: `StockResponse.from(Stock, StockPrice)` + `StockService`의 현재가 갱신 경로 재사용. 중복 매핑 금지.
- **멱등성**: `POST`는 이미 있으면 성공(201), 동시 더블탭은 `DataIntegrityViolationException`을 잡아 성공 처리. `DELETE`는 없어도 204.
- **신규 ErrorCode 없음**: 기존 `STOCK_NOT_FOUND`(404), `USER_NOT_FOUND`(404) 재사용.
- **엔티티 컨벤션**: `@NoArgsConstructor(access = AccessLevel.PROTECTED)`, public 생성자에서 `createdAt = LocalDateTime.now()` 설정(@PrePersist 미사용), `@ManyToOne(fetch = FetchType.LAZY)`.
- **상태코드**: POST `@ResponseStatus(HttpStatus.CREATED)`, DELETE `@ResponseStatus(HttpStatus.NO_CONTENT)`, GET 기본 200.
- **테스트 스타일**: `@ExtendWith(MockitoExtension.class)`, `@Mock`/`@InjectMocks`, `given().willReturn()`, `ReflectionTestUtils.setField(entity, "id", 1L)`, AssertJ(`assertThat`, `assertThatThrownBy`), `PageImpl`로 Page 목킹, `@DisplayName` 미사용.
- **빌드/테스트**: `cd /Users/kimdongjoo/Desktop/Tumo/Tumo && ./gradlew test`.
- **브랜치**: `feat/watchlist`(백엔드 repo). 각 태스크 끝에 커밋. 최종 push/PR은 별도.

---

## File Structure

- `src/main/java/com/tumo/watchlist/domain/WatchlistItem.java` — 생성: 관심종목 멤버십 엔티티(user+stock, createdAt)
- `src/main/java/com/tumo/watchlist/repository/WatchlistItemRepository.java` — 생성: JPA 리포지토리
- `src/main/java/com/tumo/watchlist/dto/WatchedResponse.java` — 생성: `{ watched: boolean }`
- `src/main/java/com/tumo/stock/service/query/StockService.java` — 수정: `toResponses(List<Stock>)` public 추출 + `getStocks`가 이를 사용(DRY)
- `src/main/java/com/tumo/watchlist/service/WatchlistService.java` — 생성: add/remove/isWatched/getMyWatchlist
- `src/main/java/com/tumo/watchlist/controller/WatchlistController.java` — 생성: 4개 엔드포인트
- `src/test/java/com/tumo/watchlist/service/WatchlistServiceTest.java` — 생성: 서비스 단위 테스트

---

## Task 1: WatchlistItem 엔티티 + Repository

**Files:**
- Create: `src/main/java/com/tumo/watchlist/domain/WatchlistItem.java`
- Create: `src/main/java/com/tumo/watchlist/repository/WatchlistItemRepository.java`

**Interfaces:**
- Consumes: 기존 `com.tumo.user.domain.User`, `com.tumo.stock.domain.stock.Stock`.
- Produces: `WatchlistItem(User user, Stock stock)` 생성자 + getter(`getId`, `getUser`, `getStock`, `getCreatedAt`); `WatchlistItemRepository`(아래 메서드).

- [ ] **Step 1: `WatchlistItem` 엔티티 생성**
```java
package com.tumo.watchlist.domain;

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
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "watchlist_items", uniqueConstraints = @UniqueConstraint(
        name = "uk_watchlist_user_stock",
        columnNames = {"user_id", "stock_id"}
))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WatchlistItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stock_id", nullable = false)
    private Stock stock;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public WatchlistItem(User user, Stock stock) {
        this.user = user;
        this.stock = stock;
        this.createdAt = LocalDateTime.now();
    }
}
```

- [ ] **Step 2: `WatchlistItemRepository` 생성**
```java
package com.tumo.watchlist.repository;

import com.tumo.stock.domain.stock.Stock;
import com.tumo.user.domain.User;
import com.tumo.watchlist.domain.WatchlistItem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WatchlistItemRepository extends JpaRepository<WatchlistItem, Long> {

    Page<WatchlistItem> findByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    boolean existsByUserAndStock(User user, Stock stock);

    void deleteByUserAndStock(User user, Stock stock);
}
```
> `deleteByUserAndStock`는 Spring Data 파생 삭제 메서드다. 호출하는 서비스 메서드가 `@Transactional`이면 동작하며 별도 `@Modifying`은 불필요.

- [ ] **Step 3: 빌드 확인 + Commit**

Run: `cd /Users/kimdongjoo/Desktop/Tumo/Tumo && ./gradlew compileJava`. Expected: BUILD SUCCESSFUL.
```bash
git add src/main/java/com/tumo/watchlist/domain/WatchlistItem.java src/main/java/com/tumo/watchlist/repository/WatchlistItemRepository.java
git commit -m "feat(watchlist): add WatchlistItem entity and repository"
```

---

## Task 2: StockService에 `toResponses(List<Stock>)` public 추출 (DRY)

**Files:**
- Modify: `src/main/java/com/tumo/stock/service/query/StockService.java`

**Interfaces:**
- Produces: `public List<StockResponse> StockService.toResponses(List<Stock> stocks)` (WatchlistService가 목록 시세 합성에 사용).

- [ ] **Step 1: `toResponses` 추가 + `getStocks` 리팩터**

`StockService`에 public 메서드를 추가하고, 기존 `getStocks`가 이를 사용하도록 바꾼다. `refreshCurrentPrice`/`updateStockPrice`(private)와 `getStock`은 그대로 둔다. `import java.util.List;`가 없으면 추가.

기존:
```java
    @Transactional
    public StockPageResponse getStocks(Market market, int page, int size) {
        PageRequest pageRequest = PageRequest.of(
                page,
                size,
                Sort.by("stockName").ascending()
                        .and(Sort.by("stockCode").ascending())
        );
        Page<Stock> stockPage = stockRepository.findByMarket(market, pageRequest);
        List<Stock> stocks = stockPage.getContent();

        return new StockPageResponse(
                stocks.stream()
                        .map(stock -> StockResponse.from(stock, refreshCurrentPrice(stock).orElse(null)))
                        .toList(),
                stockPage.getNumber(),
                stockPage.getSize(),
                stockPage.hasNext()
        );
    }
```
교체:
```java
    @Transactional
    public StockPageResponse getStocks(Market market, int page, int size) {
        PageRequest pageRequest = PageRequest.of(
                page,
                size,
                Sort.by("stockName").ascending()
                        .and(Sort.by("stockCode").ascending())
        );
        Page<Stock> stockPage = stockRepository.findByMarket(market, pageRequest);

        return new StockPageResponse(
                toResponses(stockPage.getContent()),
                stockPage.getNumber(),
                stockPage.getSize(),
                stockPage.hasNext()
        );
    }

    /**
     * 종목 목록을 현재가 갱신 후 응답 DTO로 변환한다.
     * 관심종목 목록 등 여러 조회 지점이 동일한 시세 합성 로직을 공유하도록 public으로 노출한다.
     */
    @Transactional
    public List<StockResponse> toResponses(List<Stock> stocks) {
        return stocks.stream()
                .map(stock -> StockResponse.from(stock, refreshCurrentPrice(stock).orElse(null)))
                .toList();
    }
```

- [ ] **Step 2: 빌드 + 기존 테스트 확인 + Commit**

Run: `./gradlew test`. Expected: BUILD SUCCESSFUL(동작 불변 리팩터 — 기존 테스트 그대로 통과). 기존 `StockServiceTest`가 있으면 함께 통과 확인.
```bash
git add src/main/java/com/tumo/stock/service/query/StockService.java
git commit -m "refactor(stock): extract public StockService.toResponses for reuse"
```

---

## Task 3: WatchlistService + WatchedResponse + 테스트

**Files:**
- Create: `src/main/java/com/tumo/watchlist/dto/WatchedResponse.java`
- Create: `src/main/java/com/tumo/watchlist/service/WatchlistService.java`
- Create: `src/test/java/com/tumo/watchlist/service/WatchlistServiceTest.java`

**Interfaces:**
- Consumes: `WatchlistItemRepository`(Task 1), `StockService.toResponses`(Task 2), `UserRepository.findById`, `StockRepository.findByStockCode`, `StockPageResponse`, `StockResponse`.
- Produces: `WatchlistService`(add/remove/isWatched/getMyWatchlist), `WatchedResponse(boolean watched)`.

- [ ] **Step 1: `WatchedResponse` DTO 생성**
```java
package com.tumo.watchlist.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "관심종목 여부 응답")
public record WatchedResponse(
        @Schema(description = "관심종목 등록 여부", example = "true")
        boolean watched
) {
}
```

- [ ] **Step 2: 실패 테스트 작성** (`WatchlistServiceTest.java`)

> import는 아래 목록만 사용한다. `DataIntegrityViolationException`은 `org.springframework.dao` 패키지다(오타 주의).
```java
package com.tumo.watchlist.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.tumo.global.error.BusinessException;
import com.tumo.global.error.ErrorCode;
import com.tumo.stock.domain.stock.Market;
import com.tumo.stock.domain.stock.Stock;
import com.tumo.stock.dto.StockPageResponse;
import com.tumo.stock.dto.StockResponse;
import com.tumo.stock.repository.StockRepository;
import com.tumo.stock.service.query.StockService;
import com.tumo.user.domain.User;
import com.tumo.user.repository.UserRepository;
import com.tumo.watchlist.domain.WatchlistItem;
import com.tumo.watchlist.dto.WatchedResponse;
import com.tumo.watchlist.repository.WatchlistItemRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class WatchlistServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private StockRepository stockRepository;

    @Mock
    private WatchlistItemRepository watchlistItemRepository;

    @Mock
    private StockService stockService;

    @InjectMocks
    private WatchlistService watchlistService;

    private User user() {
        User user = new User("test@example.com", "encoded-password", "tester");
        ReflectionTestUtils.setField(user, "id", 1L);
        return user;
    }

    private Stock stock() {
        return new Stock("005930", "삼성전자", Market.KOSPI, 80000L,
                LocalDateTime.of(2026, 7, 4, 15, 30));
    }

    @Test
    void addSavesWatchlistItemWhenNotPresent() {
        User user = user();
        Stock stock = stock();
        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(stockRepository.findByStockCode("005930")).willReturn(Optional.of(stock));
        given(watchlistItemRepository.existsByUserAndStock(user, stock)).willReturn(false);

        watchlistService.add(1L, "005930");

        verify(watchlistItemRepository).save(any(WatchlistItem.class));
    }

    @Test
    void addIsIdempotentWhenAlreadyPresent() {
        User user = user();
        Stock stock = stock();
        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(stockRepository.findByStockCode("005930")).willReturn(Optional.of(stock));
        given(watchlistItemRepository.existsByUserAndStock(user, stock)).willReturn(true);

        watchlistService.add(1L, "005930");

        verify(watchlistItemRepository, never()).save(any());
    }

    @Test
    void addSwallowsConstraintViolationFromConcurrentInsert() {
        User user = user();
        Stock stock = stock();
        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(stockRepository.findByStockCode("005930")).willReturn(Optional.of(stock));
        given(watchlistItemRepository.existsByUserAndStock(user, stock)).willReturn(false);
        given(watchlistItemRepository.save(any(WatchlistItem.class)))
                .willThrow(new DataIntegrityViolationException("uk_watchlist_user_stock"));

        // 예외를 던지지 않고 성공 처리해야 한다(멱등).
        watchlistService.add(1L, "005930");
    }

    @Test
    void addThrowsWhenStockNotFound() {
        User user = user();
        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(stockRepository.findByStockCode("999999")).willReturn(Optional.empty());

        assertThatThrownBy(() -> watchlistService.add(1L, "999999"))
                .isInstanceOf(BusinessException.class)
                .extracting(thrown -> ((BusinessException) thrown).getErrorCode())
                .isEqualTo(ErrorCode.STOCK_NOT_FOUND);
    }

    @Test
    void addThrowsWhenUserNotFound() {
        given(userRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> watchlistService.add(1L, "005930"))
                .isInstanceOf(BusinessException.class)
                .extracting(thrown -> ((BusinessException) thrown).getErrorCode())
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
    }

    @Test
    void removeDeletesMembership() {
        User user = user();
        Stock stock = stock();
        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(stockRepository.findByStockCode("005930")).willReturn(Optional.of(stock));

        watchlistService.remove(1L, "005930");

        verify(watchlistItemRepository).deleteByUserAndStock(user, stock);
    }

    @Test
    void removeThrowsWhenStockNotFound() {
        User user = user();
        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(stockRepository.findByStockCode("999999")).willReturn(Optional.empty());

        assertThatThrownBy(() -> watchlistService.remove(1L, "999999"))
                .isInstanceOf(BusinessException.class)
                .extracting(thrown -> ((BusinessException) thrown).getErrorCode())
                .isEqualTo(ErrorCode.STOCK_NOT_FOUND);
    }

    @Test
    void isWatchedReturnsTrueWhenPresent() {
        User user = user();
        Stock stock = stock();
        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(stockRepository.findByStockCode("005930")).willReturn(Optional.of(stock));
        given(watchlistItemRepository.existsByUserAndStock(user, stock)).willReturn(true);

        WatchedResponse response = watchlistService.isWatched(1L, "005930");

        assertThat(response.watched()).isTrue();
    }

    @Test
    void isWatchedReturnsFalseWhenAbsent() {
        User user = user();
        Stock stock = stock();
        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(stockRepository.findByStockCode("005930")).willReturn(Optional.of(stock));
        given(watchlistItemRepository.existsByUserAndStock(user, stock)).willReturn(false);

        WatchedResponse response = watchlistService.isWatched(1L, "005930");

        assertThat(response.watched()).isFalse();
    }

    @Test
    void getMyWatchlistReturnsPagedStockResponses() {
        User user = user();
        Stock stock = stock();
        WatchlistItem item = new WatchlistItem(user, stock);
        ReflectionTestUtils.setField(item, "id", 1L);
        Page<WatchlistItem> itemPage = new PageImpl<>(List.of(item), PageRequest.of(0, 30), 1);
        StockResponse stockResponse = StockResponse.from(stock);

        given(userRepository.findById(1L)).willReturn(Optional.of(user));
        given(watchlistItemRepository.findByUserOrderByCreatedAtDesc(any(User.class), any(Pageable.class)))
                .willReturn(itemPage);
        given(stockService.toResponses(List.of(stock))).willReturn(List.of(stockResponse));

        StockPageResponse response = watchlistService.getMyWatchlist(1L, 0, 30);

        assertThat(response.stocks()).hasSize(1);
        assertThat(response.stocks().get(0).stockCode()).isEqualTo("005930");
        assertThat(response.page()).isEqualTo(0);
        assertThat(response.size()).isEqualTo(30);
        assertThat(response.hasNext()).isFalse();
    }
}
```

- [ ] **Step 3: 테스트 실패 확인** — Run: `./gradlew test --tests "*WatchlistServiceTest"`. Expected: 컴파일 실패(`WatchlistService`/`WatchedResponse` 미정의).

- [ ] **Step 4: `WatchlistService` 구현**
```java
package com.tumo.watchlist.service;

import com.tumo.global.error.BusinessException;
import com.tumo.global.error.ErrorCode;
import com.tumo.stock.domain.stock.Stock;
import com.tumo.stock.dto.StockPageResponse;
import com.tumo.stock.dto.StockResponse;
import com.tumo.stock.repository.StockRepository;
import com.tumo.stock.service.query.StockService;
import com.tumo.user.domain.User;
import com.tumo.user.repository.UserRepository;
import com.tumo.watchlist.domain.WatchlistItem;
import com.tumo.watchlist.dto.WatchedResponse;
import com.tumo.watchlist.repository.WatchlistItemRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WatchlistService {

    private final UserRepository userRepository;
    private final StockRepository stockRepository;
    private final WatchlistItemRepository watchlistItemRepository;
    private final StockService stockService;

    /**
     * 관심종목 목록(추가 최신순). 각 종목의 현재가는 StockService 시세 합성 경로로 채운다.
     */
    @Transactional
    public StockPageResponse getMyWatchlist(Long userId, int page, int size) {
        User user = findUser(userId);
        Page<WatchlistItem> itemPage = watchlistItemRepository
                .findByUserOrderByCreatedAtDesc(user, PageRequest.of(page, size));

        List<Stock> stocks = itemPage.getContent().stream()
                .map(WatchlistItem::getStock)
                .toList();
        List<StockResponse> stockResponses = stockService.toResponses(stocks);

        return new StockPageResponse(
                stockResponses,
                itemPage.getNumber(),
                itemPage.getSize(),
                itemPage.hasNext()
        );
    }

    /**
     * 관심종목 추가. 이미 있으면 그대로 성공하며, 동시 추가로 인한 유니크 제약 위반도 성공 처리(멱등).
     */
    @Transactional
    public void add(Long userId, String stockCode) {
        User user = findUser(userId);
        Stock stock = findStock(stockCode);

        if (watchlistItemRepository.existsByUserAndStock(user, stock)) {
            return;
        }
        try {
            watchlistItemRepository.save(new WatchlistItem(user, stock));
        } catch (DataIntegrityViolationException exception) {
            // 동시 요청으로 이미 추가됨 — 멱등 성공 처리.
        }
    }

    /**
     * 관심종목 삭제. 목록에 없어도 성공(멱등).
     */
    @Transactional
    public void remove(Long userId, String stockCode) {
        User user = findUser(userId);
        Stock stock = findStock(stockCode);
        watchlistItemRepository.deleteByUserAndStock(user, stock);
    }

    /**
     * 관심종목 등록 여부.
     */
    public WatchedResponse isWatched(Long userId, String stockCode) {
        User user = findUser(userId);
        Stock stock = findStock(stockCode);
        return new WatchedResponse(watchlistItemRepository.existsByUserAndStock(user, stock));
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }

    private Stock findStock(String stockCode) {
        return stockRepository.findByStockCode(stockCode)
                .orElseThrow(() -> new BusinessException(ErrorCode.STOCK_NOT_FOUND));
    }
}
```

- [ ] **Step 5: 테스트 통과 확인** — Run: `./gradlew test --tests "*WatchlistServiceTest"`. Expected: 10개 PASS.

- [ ] **Step 6: Commit**
```bash
git add src/main/java/com/tumo/watchlist/dto/WatchedResponse.java src/main/java/com/tumo/watchlist/service/WatchlistService.java src/test/java/com/tumo/watchlist/service/WatchlistServiceTest.java
git commit -m "feat(watchlist): add WatchlistService (add/remove/isWatched/list) with tests"
```

---

## Task 4: WatchlistController + 앱 빌드

**Files:**
- Create: `src/main/java/com/tumo/watchlist/controller/WatchlistController.java`

**Interfaces:**
- Consumes: `WatchlistService`(Task 3), `StockPageResponse`, `WatchedResponse`.

- [ ] **Step 1: `WatchlistController` 구현**
```java
package com.tumo.watchlist.controller;

import com.tumo.stock.dto.StockPageResponse;
import com.tumo.watchlist.dto.WatchedResponse;
import com.tumo.watchlist.service.WatchlistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/watchlist")
@Tag(name = "Watchlist", description = "관심종목 API")
public class WatchlistController {

    private final WatchlistService watchlistService;

    @GetMapping
    @Operation(summary = "관심종목 목록 조회", description = "로그인한 사용자의 관심종목을 추가 최신순으로 page 단위 조회합니다.")
    public StockPageResponse getMyWatchlist(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size
    ) {
        Long userId = (Long) authentication.getPrincipal();
        return watchlistService.getMyWatchlist(userId, page, size);
    }

    @PostMapping("/{stockCode}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "관심종목 추가", description = "종목을 관심 목록에 추가합니다. 이미 있으면 그대로 성공합니다.")
    public void add(Authentication authentication, @PathVariable String stockCode) {
        Long userId = (Long) authentication.getPrincipal();
        watchlistService.add(userId, stockCode);
    }

    @DeleteMapping("/{stockCode}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "관심종목 삭제", description = "종목을 관심 목록에서 제거합니다. 없어도 성공합니다.")
    public void remove(Authentication authentication, @PathVariable String stockCode) {
        Long userId = (Long) authentication.getPrincipal();
        watchlistService.remove(userId, stockCode);
    }

    @GetMapping("/{stockCode}")
    @Operation(summary = "관심종목 여부 조회", description = "해당 종목이 관심 목록에 있는지 확인합니다.")
    public WatchedResponse isWatched(Authentication authentication, @PathVariable String stockCode) {
        Long userId = (Long) authentication.getPrincipal();
        return watchlistService.isWatched(userId, stockCode);
    }
}
```

- [ ] **Step 2: 빌드/기동 확인 + Commit**

Run: `./gradlew build`. Expected: BUILD SUCCESSFUL(`watchlist_items` 테이블은 `ddl-auto: update`로 자동 생성). 라우팅 충돌 없음(GET `""` vs GET `/{stockCode}`, POST/DELETE `/{stockCode}`).
```bash
git add src/main/java/com/tumo/watchlist/controller/WatchlistController.java
git commit -m "feat(watchlist): add WatchlistController with 4 endpoints"
```

---

## Task 5: 전체 검증

- [ ] **Step 1: 전체 테스트/빌드** — Run: `./gradlew test` (신규 10개 + 기존 전부 통과) 및 `./gradlew build`(성공).
- [ ] **Step 2: 수동 시나리오** (JWT 로그인 후):
  - `POST /api/v1/watchlist/005930` → 201, 다시 호출해도 201(멱등)
  - `GET /api/v1/watchlist/005930` → `{"watched": true}`
  - `GET /api/v1/watchlist?page=0&size=30` → 시세 포함 목록, 추가 최신순, `hasNext`
  - `DELETE /api/v1/watchlist/005930` → 204, 다시 호출해도 204(멱등)
  - `GET /api/v1/watchlist/005930` → `{"watched": false}`
  - `POST /api/v1/watchlist/999999`(없는 종목) → 404 `STOCK_NOT_FOUND`
  - Swagger(`/swagger-ui.html`)에 Watchlist API 노출 확인
- [ ] **Step 3: 최종 커밋/푸시** (요청 시) — 브랜치 `feat/watchlist` 푸시 후 PR.

---

## Self-Review (작성자 점검 결과)

- **스펙 커버리지**: 엔티티/리포지토리=Task 1, 시세 합성 재사용=Task 2, 서비스(add 멱등·remove 멱등·isWatched·목록)+테스트=Task 3, 컨트롤러 4엔드포인트=Task 4, 검증=Task 5. 스펙의 백엔드 항목 전부 대응.
- **스펙 대비 조정**: 스펙의 "가격 합성 재사용"을 `StockService.toResponses` public 추출로 구체화(오픈 리스크 해소). DELETE는 stock 미존재 시 404(POST와 일관) + 멤버십 없어도 204(멱등) — 스펙의 멱등 의도 충족.
- **타입 일관성**: `WatchlistItem(User, Stock)`, `WatchlistItemRepository.{findByUserOrderByCreatedAtDesc, existsByUserAndStock, deleteByUserAndStock}`, `StockService.toResponses(List<Stock>) -> List<StockResponse>`, `StockPageResponse(List<StockResponse>, Integer, Integer, Boolean)`, `WatchedResponse(boolean)`가 정의(Task 1·2·3)와 사용(3·4)에서 일치.
- **구현자 확인 필요(메모)**: ① 테스트 import는 명시된 목록만 사용(`DataIntegrityViolationException`은 `org.springframework.dao`). ② `deleteByUserAndStock` 파생 삭제가 동작하는지 빌드 시 확인(서비스 `@Transactional` 부여됨). ③ 기존 `StockServiceTest` 존재 시 Task 2 이후 통과 확인.
