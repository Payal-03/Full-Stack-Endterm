package com.chessarena.model;

public enum MatchResult {
    ONGOING("*"),
    WHITE_WIN("1-0"),
    BLACK_WIN("0-1"),
    DRAW("1/2-1/2"),
    ABORTED("*");

    private final String pgnResult;

    MatchResult(String pgnResult) {
        this.pgnResult = pgnResult;
    }

    public String getPgnResult() {
        return pgnResult;
    }
}
