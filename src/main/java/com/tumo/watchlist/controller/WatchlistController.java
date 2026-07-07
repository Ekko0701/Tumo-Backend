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
