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
