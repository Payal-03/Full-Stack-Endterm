package com.chessarena.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "rating_history", indexes = {
        @Index(name = "idx_rating_history_player", columnList = "player_id, recorded_at")
})
public class RatingHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(nullable = false)
    private int ratingBefore;

    @Column(nullable = false)
    private int ratingAfter;

    @Column(nullable = false)
    private int delta;

    @Column(nullable = false, updatable = false)
    private Instant recordedAt = Instant.now();

    public RatingHistory() {
    }

    public RatingHistory(Player player, Match match, int ratingBefore, int ratingAfter) {
        this.player = player;
        this.match = match;
        this.ratingBefore = ratingBefore;
        this.ratingAfter = ratingAfter;
        this.delta = ratingAfter - ratingBefore;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Player getPlayer() { return player; }
    public void setPlayer(Player player) { this.player = player; }

    public Match getMatch() { return match; }
    public void setMatch(Match match) { this.match = match; }

    public int getRatingBefore() { return ratingBefore; }
    public void setRatingBefore(int ratingBefore) { this.ratingBefore = ratingBefore; }

    public int getRatingAfter() { return ratingAfter; }
    public void setRatingAfter(int ratingAfter) { this.ratingAfter = ratingAfter; }

    public int getDelta() { return delta; }
    public void setDelta(int delta) { this.delta = delta; }

    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }
}
