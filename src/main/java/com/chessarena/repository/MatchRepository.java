package com.chessarena.repository;

import com.chessarena.model.Match;
import com.chessarena.model.MatchStatus;
import com.chessarena.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MatchRepository extends JpaRepository<Match, Long> {
    List<Match> findByStatusOrderByStartedAtDesc(MatchStatus status);

    @Query("SELECT m FROM Match m WHERE m.whitePlayer = :player OR m.blackPlayer = :player ORDER BY m.startedAt DESC")
    List<Match> findRecentByPlayer(@Param("player") Player player);

    List<Match> findTop20ByOrderByStartedAtDesc();
}
