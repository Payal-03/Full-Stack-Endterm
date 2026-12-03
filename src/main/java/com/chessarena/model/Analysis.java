package com.chessarena.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "game_analyses", indexes = {
        @Index(name = "idx_analysis_match_ply", columnList = "match_id, ply")
})
public class Analysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(nullable = false)
    private int ply;

    @Column(nullable = false, length = 20)
    private String san;

    /**
     * Centipawn evaluation from White's perspective (+100 = +1.00 pawn advantage for White).
     */
    @Column(nullable = false)
    private int evalCp;

    private Integer mateIn;

    @Column(length = 12)
    private String bestMoveUci;

    @Column(nullable = false, length = 20)
    private String classification; // BEST, GOOD, INACCURACY, MISTAKE, BLUNDER

    @Column(length = 200)
    private String engineSource; // "Stockfish UCI" or "Built-in AlphaBeta"

    @Column(nullable = false, updatable = false)
    private Instant analyzedAt = Instant.now();

    public Analysis() {
    }

    public Analysis(Match match, int ply, String san, int evalCp, Integer mateIn, String bestMoveUci, String classification, String engineSource) {
        this.match = match;
        this.ply = ply;
        this.san = san;
        this.evalCp = evalCp;
        this.mateIn = mateIn;
        this.bestMoveUci = bestMoveUci;
        this.classification = classification;
        this.engineSource = engineSource;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Match getMatch() { return match; }
    public void setMatch(Match match) { this.match = match; }

    public int getPly() { return ply; }
    public void setPly(int ply) { this.ply = ply; }

    public String getSan() { return san; }
    public void setSan(String san) { this.san = san; }

    public int getEvalCp() { return evalCp; }
    public void setEvalCp(int evalCp) { this.evalCp = evalCp; }

    public Integer getMateIn() { return mateIn; }
    public void setMateIn(Integer mateIn) { this.mateIn = mateIn; }

    public String getBestMoveUci() { return bestMoveUci; }
    public void setBestMoveUci(String bestMoveUci) { this.bestMoveUci = bestMoveUci; }

    public String getClassification() { return classification; }
    public void setClassification(String classification) { this.classification = classification; }

    public String getEngineSource() { return engineSource; }
    public void setEngineSource(String engineSource) { this.engineSource = engineSource; }

    public Instant getAnalyzedAt() { return analyzedAt; }
    public void setAnalyzedAt(Instant analyzedAt) { this.analyzedAt = analyzedAt; }
}
