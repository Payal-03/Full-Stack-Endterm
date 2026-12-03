package com.chessarena.repository;

import com.chessarena.model.ClockState;
import com.chessarena.model.Match;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClockStateRepository extends JpaRepository<ClockState, Long> {
    Optional<ClockState> findByMatch(Match match);
    Optional<ClockState> findByMatchId(Long matchId);
}
