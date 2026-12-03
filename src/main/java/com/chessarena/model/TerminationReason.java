package com.chessarena.model;

public enum TerminationReason {
    CHECKMATE,
    TIMEOUT,
    RESIGNATION,
    STALEMATE,
    INSUFFICIENT_MATERIAL,
    THREEFOLD_REPETITION,
    FIFTY_MOVE_RULE,
    DRAW_AGREEMENT,
    ADMIN_ABORT
}
