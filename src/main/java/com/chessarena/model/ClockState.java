package com.chessarena.model;

import jakarta.persistence.*;

@Entity
@Table(name = "clock_states")
public class ClockState {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false, unique = true)
    private Match match;

    @Column(nullable = false)
    private long whiteTimeMs;

    @Column(nullable = false)
    private long blackTimeMs;

    @Column(nullable = false)
    private long incrementMs;

    @Column(nullable = false, length = 10)
    private String activeTurn = "WHITE";

    @Column(nullable = false)
    private long lastTickEpochMs;

    @Column(nullable = false)
    private boolean running = false;

    public ClockState() {
    }

    public ClockState(Match match, long initialTimeMs, long incrementMs) {
        this.match = match;
        this.whiteTimeMs = initialTimeMs;
        this.blackTimeMs = initialTimeMs;
        this.incrementMs = incrementMs;
        this.activeTurn = "WHITE";
        this.lastTickEpochMs = System.currentTimeMillis();
        this.running = true;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Match getMatch() { return match; }
    public void setMatch(Match match) { this.match = match; }

    public long getWhiteTimeMs() { return whiteTimeMs; }
    public void setWhiteTimeMs(long whiteTimeMs) { this.whiteTimeMs = whiteTimeMs; }

    public long getBlackTimeMs() { return blackTimeMs; }
    public void setBlackTimeMs(long blackTimeMs) { this.blackTimeMs = blackTimeMs; }

    public long getIncrementMs() { return incrementMs; }
    public void setIncrementMs(long incrementMs) { this.incrementMs = incrementMs; }

    public String getActiveTurn() { return activeTurn; }
    public void setActiveTurn(String activeTurn) { this.activeTurn = activeTurn; }

    public long getLastTickEpochMs() { return lastTickEpochMs; }
    public void setLastTickEpochMs(long lastTickEpochMs) { this.lastTickEpochMs = lastTickEpochMs; }

    public boolean isRunning() { return running; }
    public void setRunning(boolean running) { this.running = running; }
}
