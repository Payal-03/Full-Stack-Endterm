package com.chessarena.model;

import java.util.Arrays;

public enum TimeControl {
    BULLET_1_0("1+0", "Bullet 1+0", 60_000L, 0L),
    BULLET_2_1("2+1", "Bullet 2+1", 120_000L, 1_000L),
    BLITZ_3_0("3+0", "Blitz 3+0", 180_000L, 0L),
    BLITZ_3_2("3+2", "Blitz 3+2", 180_000L, 2_000L),
    BLITZ_5_0("5+0", "Blitz 5+0", 300_000L, 0L),
    RAPID_10_0("10+0", "Rapid 10+0", 600_000L, 0L),
    RAPID_10_5("10+5", "Rapid 10+5", 600_000L, 5_000L);

    private final String code;
    private final String label;
    private final long initialTimeMs;
    private final long incrementMs;

    TimeControl(String code, String label, long initialTimeMs, long incrementMs) {
        this.code = code;
        this.label = label;
        this.initialTimeMs = initialTimeMs;
        this.incrementMs = incrementMs;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public long getInitialTimeMs() {
        return initialTimeMs;
    }

    public long getIncrementMs() {
        return incrementMs;
    }

    public static TimeControl fromCode(String code) {
        if (code == null || code.isBlank()) {
            return BLITZ_5_0;
        }
        return Arrays.stream(values())
                .filter(tc -> tc.code.equalsIgnoreCase(code.trim()) || tc.name().equalsIgnoreCase(code.trim()))
                .findFirst()
                .orElse(BLITZ_5_0);
    }
}
