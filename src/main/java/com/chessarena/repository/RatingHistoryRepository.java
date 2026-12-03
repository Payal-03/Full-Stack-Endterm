package com.chessarena.repository;

import com.chessarena.model.Player;
import com.chessarena.model.RatingHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RatingHistoryRepository extends JpaRepository<RatingHistory, Long> {
    List<RatingHistory> findByPlayerOrderByRecordedAtAsc(Player player);
    boolean existsByMatchIdAndPlayerId(Long matchId, Long playerId);
}
