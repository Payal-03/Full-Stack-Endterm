package com.chessarena.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "chess_matches")
public class Match {

    public static final String INITIAL_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "white_player_id")
    private Player whitePlayer;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "black_player_id")
    private Player blackPlayer;

    @Column(nullable = false)
    private boolean rated = true;

    @Column(nullable = false)
    private boolean aiMatch = false;

    private Integer aiLevel;

    @Column(nullable = false, length = 20)
    private String timeControlCode = "5+0";

    @Column(nullable = false)
    private long initialTimeMs = 300_000L;

    @Column(nullable = false)
    private long incrementMs = 0L;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MatchStatus status = MatchStatus.IN_PROGRESS;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MatchResult result = MatchResult.ONGOING;

    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private TerminationReason terminationReason;

    @Column(nullable = false, length = 120)
    private String currentFen = INITIAL_FEN;

    @Lob
    @Column(columnDefinition = "CLOB")
    private String pgn = "";

    @Column(nullable = false)
    private boolean eloApplied = false;

    private Integer whiteRatingBefore;
    private Integer blackRatingBefore;
    private Integer whiteRatingAfter;
    private Integer blackRatingAfter;

    @Column(length = 10)
    private String drawOfferBy; // "WHITE" or "BLACK" or null

    @Column(nullable = false, updatable = false)
    private Instant startedAt = Instant.now();

    private Instant endedAt;

    public Match() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Player getWhitePlayer() { return whitePlayer; }
    public void setWhitePlayer(Player whitePlayer) { this.whitePlayer = whitePlayer; }

    public Player getBlackPlayer() { return blackPlayer; }
    public void setBlackPlayer(Player blackPlayer) { this.blackPlayer = blackPlayer; }

    public boolean isRated() { return rated; }
    public void setRated(boolean rated) { this.rated = rated; }

    public boolean isAiMatch() { return aiMatch; }
    public void setAiMatch(boolean aiMatch) { this.aiMatch = aiMatch; }

    public Integer getAiLevel() { return aiLevel; }
    public void setAiLevel(Integer aiLevel) { this.aiLevel = aiLevel; }

    public String getTimeControlCode() { return timeControlCode; }
    public void setTimeControlCode(String timeControlCode) { this.timeControlCode = timeControlCode; }

    public long getInitialTimeMs() { return initialTimeMs; }
    public void setInitialTimeMs(long initialTimeMs) { this.initialTimeMs = initialTimeMs; }

    public long getIncrementMs() { return incrementMs; }
    public void setIncrementMs(long incrementMs) { this.incrementMs = incrementMs; }

    public MatchStatus getStatus() { return status; }
    public void setStatus(MatchStatus status) { this.status = status; }

    public MatchResult getResult() { return result; }
    public void setResult(MatchResult result) { this.result = result; }

    public TerminationReason getTerminationReason() { return terminationReason; }
    public void setTerminationReason(TerminationReason terminationReason) { this.terminationReason = terminationReason; }

    public String getCurrentFen() { return currentFen; }
    public void setCurrentFen(String currentFen) { this.currentFen = currentFen; }

    public String getPgn() { return pgn; }
    public void setPgn(String pgn) { this.pgn = pgn; }

    public boolean isEloApplied() { return eloApplied; }
    public void setEloApplied(boolean eloApplied) { this.eloApplied = eloApplied; }

    public Integer getWhiteRatingBefore() { return whiteRatingBefore; }
    public void setWhiteRatingBefore(Integer whiteRatingBefore) { this.whiteRatingBefore = whiteRatingBefore; }

    public Integer getBlackRatingBefore() { return blackRatingBefore; }
    public void setBlackRatingBefore(Integer blackRatingBefore) { this.blackRatingBefore = blackRatingBefore; }

    public Integer getWhiteRatingAfter() { return whiteRatingAfter; }
    public void setWhiteRatingAfter(Integer whiteRatingAfter) { this.whiteRatingAfter = whiteRatingAfter; }

    public Integer getBlackRatingAfter() { return blackRatingAfter; }
    public void setBlackRatingAfter(Integer blackRatingAfter) { this.blackRatingAfter = blackRatingAfter; }

    public String getDrawOfferBy() { return drawOfferBy; }
    public void setDrawOfferBy(String drawOfferBy) { this.drawOfferBy = drawOfferBy; }

    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }

    public Instant getEndedAt() { return endedAt; }
    public void setEndedAt(Instant endedAt) { this.endedAt = endedAt; }
}
