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
