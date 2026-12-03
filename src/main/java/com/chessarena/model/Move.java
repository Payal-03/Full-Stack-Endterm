package com.chessarena.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "moves", indexes = {
        @Index(name = "idx_moves_match_ply", columnList = "match_id, ply")
})
public class Move {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(nullable = false)
    private int ply;

    @Column(nullable = false)
    private int moveNumber;

    @Column(nullable = false, length = 10)
    private String side; // "WHITE" or "BLACK"

    @Column(nullable = false, length = 10)
    private String uci; // e.g., e2e4, e7e8q

    @Column(nullable = false, length = 20)
    private String san; // e.g., e4, Nf3, O-O

    @Column(nullable = false, length = 120)
    private String fenAfter;

    @Column(nullable = false)
    private long timeLeftMs;

    @Column(nullable = false)
    private Instant playedAt = Instant.now();

    public Move() {
    }

    public Move(Match match, int ply, int moveNumber, String side, String uci, String san, String fenAfter, long timeLeftMs) {
        this.match = match;
        this.ply = ply;
        this.moveNumber = moveNumber;
        this.side = side;
        this.uci = uci;
        this.san = san;
        this.fenAfter = fenAfter;
        this.timeLeftMs = timeLeftMs;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Match getMatch() { return match; }
    public void setMatch(Match match) { this.match = match; }

    public int getPly() { return ply; }
    public void setPly(int ply) { this.ply = ply; }

    public int getMoveNumber() { return moveNumber; }
    public void setMoveNumber(int moveNumber) { this.moveNumber = moveNumber; }

    public String getSide() { return side; }
    public void setSide(String side) { this.side = side; }

    public String getUci() { return uci; }
    public void setUci(String uci) { this.uci = uci; }

    public String getSan() { return san; }
    public void setSan(String san) { this.san = san; }

    public String getFenAfter() { return fenAfter; }
    public void setFenAfter(String fenAfter) { this.fenAfter = fenAfter; }

    public long getTimeLeftMs() { return timeLeftMs; }
    public void setTimeLeftMs(long timeLeftMs) { this.timeLeftMs = timeLeftMs; }

    public Instant getPlayedAt() { return playedAt; }
    public void setPlayedAt(Instant playedAt) { this.playedAt = playedAt; }
}
