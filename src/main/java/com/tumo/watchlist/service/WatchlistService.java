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
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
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
            // 동시 요청으로 이미 추가됨(유니크 제약 위반) — 멱등 성공 처리하되, 예상치 못한 제약 위반을 놓치지 않도록 로그를 남긴다.
            log.warn("관심종목 동시 추가로 제약 위반 발생(멱등 처리). userId={}, stockCode={}", userId, stockCode, exception);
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
