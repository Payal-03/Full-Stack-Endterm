package com.chessarena.service;

import com.chessarena.dto.AnalysisPointDto;
import com.chessarena.dto.EngineEvalResult;
import com.chessarena.model.Analysis;
import com.chessarena.model.Match;
import com.chessarena.model.Move;
import com.chessarena.repository.AnalysisRepository;
import com.chessarena.repository.MatchRepository;
import com.chessarena.repository.MoveRepository;
import com.github.bhlangonijr.chesslib.Board;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class AnalysisService {

    private final MatchRepository matchRepository;
    private final MoveRepository moveRepository;
    private final AnalysisRepository analysisRepository;
    private final StockfishService stockfishService;

    public AnalysisService(MatchRepository matchRepository,
                           MoveRepository moveRepository,
                           AnalysisRepository analysisRepository,
                           StockfishService stockfishService) {
        this.matchRepository = matchRepository;
        this.moveRepository = moveRepository;
        this.analysisRepository = analysisRepository;
        this.stockfishService = stockfishService;
    }

    @Async
    @Transactional
    public void analyzeMatchAsync(Long matchId) {
        analyzeMatchNow(matchId);
    }

    @Transactional
    public List<AnalysisPointDto> analyzeMatchNow(Long matchId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new IllegalArgumentException("Match not found: " + matchId));

        List<Analysis> existing = analysisRepository.findByMatchOrderByPlyAsc(match);
        List<Move> moves = moveRepository.findByMatchOrderByPlyAsc(match);
        if (!existing.isEmpty() && existing.size() == moves.size()) {
            return existing.stream().map(this::toDto).toList();
        }

        analysisRepository.deleteByMatchId(matchId);

        int prevEvalCp = 20; // Starting slight White edge
        List<Analysis> created = new ArrayList<>();
        for (Move mv : moves) {
            Board board = new Board();
            board.loadFromFen(mv.getFenAfter());

            EngineEvalResult eval = stockfishService.evaluatePosition(mv.getFenAfter());
            int currentCp = eval.evalCp();
            boolean whiteMoved = "WHITE".equals(mv.getSide());

            // Centipawn loss from the mover's perspective
            int cpLoss = whiteMoved ? (prevEvalCp - currentCp) : (currentCp - prevEvalCp);
            String classification = classifyMove(cpLoss);

            Analysis point = new Analysis(
                    match,
                    mv.getPly(),
                    mv.getSan(),
                    currentCp,
                    eval.mateIn(),
                    eval.bestMoveUci(),
                    classification,
                    eval.engineSource()
            );
            created.add(analysisRepository.save(point));
            prevEvalCp = currentCp;
        }

        return created.stream().map(this::toDto).toList();
    }

    public List<AnalysisPointDto> getAnalysis(Long matchId) {
        return analysisRepository.findByMatchIdOrderByPlyAsc(matchId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    private String classifyMove(int cpLoss) {
        if (cpLoss <= 15) return "BEST";
        if (cpLoss <= 50) return "GOOD";
        if (cpLoss <= 120) return "INACCURACY";
        if (cpLoss <= 250) return "MISTAKE";
        return "BLUNDER";
    }

    private AnalysisPointDto toDto(Analysis a) {
        return new AnalysisPointDto(
                a.getPly(),
                a.getSan(),
                a.getEvalCp(),
                a.getMateIn(),
                a.getBestMoveUci(),
                a.getClassification(),
                a.getEngineSource()
        );
    }
}
