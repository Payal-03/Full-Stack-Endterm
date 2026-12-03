package com.chessarena.repository;

import com.chessarena.model.Analysis;
import com.chessarena.model.Match;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnalysisRepository extends JpaRepository<Analysis, Long> {
    List<Analysis> findByMatchOrderByPlyAsc(Match match);
    List<Analysis> findByMatchIdOrderByPlyAsc(Long matchId);
    boolean existsByMatchId(Long matchId);
    void deleteByMatchId(Long matchId);
}
