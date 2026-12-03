/**
 * Live Chess Arena board controller:
 * - Fixed 8x8 square grid rendering + custom SVG pieces
 * - STOMP/WebSocket live updates on /topic/games/{id}
 * - Sends moves to /app/games/{id}/move (with REST fallback)
 * - Authoritative server clock synchronization + smooth local countdown
 * - Live vertical eval bar + clickable evaluation chart + replay scrubber
 */
window.ChessArenaBoard = (() => {
    const INITIAL_FEN = 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1';
    const FILES = ['a', 'b', 'c', 'd', 'e', 'f', 'g', 'h'];

    let state = null;
    let stompClient = null;
    let flipped = false;
    let selectedSquare = null;
    let replayPly = null;
    let pendingPromotion = null;
    let clockInterval = null;
    let lastSyncWallMs = Date.now();
    let baseWhiteMs = 0;
    let baseBlackMs = 0;

    function init(initialState) {
        state = initialState;
        if (state.yourSide === 'BLACK') {
            flipped = true;
        }
        const savedTheme = localStorage.getItem('chessarena_theme') || '';
        document.body.className = savedTheme;
        const sel = document.getElementById('theme-select');
        if (sel) sel.value = savedTheme;

        syncClockSnapshot(state);
        renderAll();
        connectStomp();
        startLocalClockTicker();
        bindControls();
    }

    function syncClockSnapshot(s) {
        baseWhiteMs = s.whiteTimeRemainingMs || 0;
        baseBlackMs = s.blackTimeRemainingMs || 0;
        lastSyncWallMs = Date.now();
    }

    function connectStomp() {
        const badge = document.getElementById('ws-status');
        if (badge) {
            badge.textContent = 'Connecting...';
            badge.className = 'badge badge-gold';
        }
        const socket = new SockJS('/ws');
        stompClient = Stomp.over(socket);
        stompClient.debug = null;

        stompClient.connect({}, () => {
            if (badge) {
                badge.textContent = 'Live Connected';
                badge.className = 'badge badge-green';
            }
            stompClient.subscribe(`/topic/games/${state.matchId}`, (msg) => {
                const incoming = JSON.parse(msg.body);
                const prevMoveCount = state.moves ? state.moves.length : 0;
                incoming.yourSide = state.yourSide;
                state = incoming;
                replayPly = null;
                selectedSquare = null;
                syncClockSnapshot(state);
                renderAll();

                const newMoveCount = state.moves ? state.moves.length : 0;
                if (state.status !== 'IN_PROGRESS') {
                    window.ArenaAudio.gameEnd();
                } else if (state.inCheck) {
                    window.ArenaAudio.check();
                } else if (newMoveCount > prevMoveCount) {
                    const lastSan = state.moves[newMoveCount - 1].san;
                    if (lastSan && lastSan.includes('x')) window.ArenaAudio.capture();
                    else window.ArenaAudio.move();
                }
            });

            stompClient.subscribe('/user/queue/errors', (msg) => {
                const err = JSON.parse(msg.body);
                showBanner(err.error || 'Move rejected', true);
            });

            refreshFromServer();
        }, () => {
            if (badge) {
                badge.textContent = 'Reconnecting...';
                badge.className = 'badge badge-red';
            }
            setTimeout(connectStomp, 2500);
        });
    }

    async function refreshFromServer() {
        try {
            const res = await fetch(`/api/games/${state.matchId}`);
            if (!res.ok) return;
            const fresh = await res.json();
            state = fresh;
            syncClockSnapshot(state);
            renderAll();
        } catch (_) {}
    }

    function startLocalClockTicker() {
        if (clockInterval) clearInterval(clockInterval);
        clockInterval = setInterval(() => {
            if (!state) return;
            let w = baseWhiteMs;
            let b = baseBlackMs;
            if (state.status === 'IN_PROGRESS') {
                const elapsed = Math.max(0, Date.now() - lastSyncWallMs);
                if (state.activeTurn === 'WHITE') w = Math.max(0, w - elapsed);
                else b = Math.max(0, b - elapsed);
            }
            updateClockUi('white-clock', w);
            updateClockUi('black-clock', b);
        }, 120);
    }

    function updateClockUi(elId, ms) {
        const el = document.getElementById(elId);
        if (!el) return;
        const totalSec = Math.ceil(ms / 1000);
        const mins = Math.floor(totalSec / 60);
        const secs = totalSec % 60;
        if (ms < 10000 && ms > 0) {
            const tenths = Math.floor((ms % 1000) / 100);
            el.textContent = `0:0${secs}.${tenths}`;
        } else {
            el.textContent = `${mins}:${secs < 10 ? '0' : ''}${secs}`;
        }
        el.classList.toggle('low-time', ms > 0 && ms <= 15000);
    }

    function parseFenBoard(fen) {
        const boardPart = (fen || INITIAL_FEN).split(' ')[0];
        const rows = boardPart.split('/');
        const map = {};
        for (let r = 0; r < 8; r++) {
            let fileIdx = 0;
            for (const ch of rows[r]) {
                if (ch >= '1' && ch <= '8') {
                    fileIdx += parseInt(ch, 10);
                } else {
                    const sq = FILES[fileIdx] + (8 - r);
                    map[sq] = ch;
                    fileIdx++;
                }
            }
        }
        return map;
    }

    function activeDisplayFen() {
        if (replayPly === null) return state.fen;
        if (replayPly === 0) return INITIAL_FEN;
        const found = (state.moves || []).find(m => m.ply === replayPly);
        return found ? found.fenAfter : state.fen;
    }

    function renderAll() {
        renderBoard();
        renderPlayersAndStatus();
        renderMoveList();
        renderEvalChart();
        renderEvalBar();
        renderActionButtons();
        renderResultBanner();
    }

    function renderBoard() {
        const boardEl = document.getElementById('chessboard');
        if (!boardEl) return;

        const fen = activeDisplayFen();
        const pieces = parseFenBoard(fen);
        const isLive = replayPly === null && state.status === 'IN_PROGRESS';

        const lastMove = replayPly === null
            ? (state.moves && state.moves.length > 0 ? state.moves[state.moves.length - 1] : null)
            : (state.moves || []).find(m => m.ply === replayPly);
        const lastFrom = lastMove ? lastMove.uci.substring(0, 2) : null;
        const lastTo = lastMove ? lastMove.uci.substring(2, 4) : null;

        const legalTargets = new Set();
        if (isLive && selectedSquare && state.legalMovesUci) {
            for (const uci of state.legalMovesUci) {
                if (uci.startsWith(selectedSquare)) {
                    legalTargets.add(uci.substring(2, 4));
                }
            }
        }

        const ranks = flipped ? [1, 2, 3, 4, 5, 6, 7, 8] : [8, 7, 6, 5, 4, 3, 2, 1];
        const files = flipped ? [...FILES].reverse() : FILES;

        let html = '';
        for (let rIdx = 0; rIdx < 8; rIdx++) {
            for (let fIdx = 0; fIdx < 8; fIdx++) {
                const sq = files[fIdx] + ranks[rIdx];
                const fileNum = FILES.indexOf(files[fIdx]);
                const rankNum = ranks[rIdx];
                const isLight = (fileNum + rankNum) % 2 === 1;
                const piece = pieces[sq] || null;

                const classes = ['square', isLight ? 'light' : 'dark'];
                if (sq === selectedSquare) classes.push('selected');
                if (sq === lastFrom || sq === lastTo) classes.push('last-move');

                if (isLive && state.inCheck) {
                    const kingChar = state.activeTurn === 'WHITE' ? 'K' : 'k';
                    if (piece === kingChar) classes.push('in-check');
                }

                const showRank = fIdx === 0 ? `<span class="coord-rank">${rankNum}</span>` : '';
                const showFile = rIdx === 7 ? `<span class="coord-file">${files[fIdx]}</span>` : '';
                const legalMarker = legalTargets.has(sq)
                    ? (piece ? '<span class="legal-ring"></span>' : '<span class="legal-dot"></span>')
                    : '';
                const pieceHtml = piece
                    ? `<div class="piece-wrap" draggable="${isLive && canMovePiece(piece)}">${window.ChessSvg.renderPiece(piece)}</div>`
                    : '';

                html += `<div class="${classes.join(' ')}" data-sq="${sq}">${showRank}${showFile}${legalMarker}${pieceHtml}</div>`;
            }
        }

        boardEl.innerHTML = html;

        boardEl.querySelectorAll('.square').forEach(sqEl => {
            const sq = sqEl.getAttribute('data-sq');
            sqEl.addEventListener('click', () => handleSquareClick(sq, pieces));
            sqEl.addEventListener('dragstart', (e) => {
                if (!isLive || !pieces[sq] || !canMovePiece(pieces[sq])) {
                    e.preventDefault();
                    return;
                }
                selectedSquare = sq;
                e.dataTransfer.setData('text/plain', sq);
            });
            sqEl.addEventListener('dragover', (e) => e.preventDefault());
            sqEl.addEventListener('drop', (e) => {
                e.preventDefault();
                const fromSq = e.dataTransfer.getData('text/plain');
                if (fromSq && fromSq !== sq) {
                    attemptMove(fromSq, sq);
                }
            });
        });
    }

    function canMovePiece(pieceChar) {
        if (!state || state.status !== 'IN_PROGRESS') return false;
        if (state.yourSide !== state.activeTurn) return false;
        const isWhitePiece = pieceChar === pieceChar.toUpperCase();
        return (state.yourSide === 'WHITE' && isWhitePiece) || (state.yourSide === 'BLACK' && !isWhitePiece);
    }

    function handleSquareClick(sq, pieces) {
        if (replayPly !== null || !state || state.status !== 'IN_PROGRESS') return;
        if (state.yourSide !== state.activeTurn) return;

        if (!selectedSquare) {
            if (pieces[sq] && canMovePiece(pieces[sq])) {
                selectedSquare = sq;
                renderBoard();
            }
            return;
        }

        if (selectedSquare === sq) {
            selectedSquare = null;
            renderBoard();
            return;
        }

        const isLegalTarget = (state.legalMovesUci || []).some(u => u.startsWith(selectedSquare + sq));
        if (isLegalTarget) {
            attemptMove(selectedSquare, sq);
            return;
        }

        if (pieces[sq] && canMovePiece(pieces[sq])) {
            selectedSquare = sq;
            renderBoard();
        } else {
            selectedSquare = null;
            renderBoard();
        }
    }

    function attemptMove(fromSq, toSq) {
        const promoMoves = (state.legalMovesUci || []).filter(u => u.startsWith(fromSq + toSq) && u.length === 5);
        if (promoMoves.length > 0) {
            pendingPromotion = { from: fromSq, to: toSq };
            openPromotionModal();
            return;
        }
        sendMove(fromSq, toSq, null);
    }

    function openPromotionModal() {
        const modal = document.getElementById('promo-modal');
        if (!modal) return;
        const isWhite = state.yourSide === 'WHITE';
        const chars = isWhite ? ['Q', 'R', 'B', 'N'] : ['q', 'r', 'b', 'n'];
        const codes = ['q', 'r', 'b', 'n'];
        const choicesEl = document.getElementById('promo-choices');
        choicesEl.innerHTML = chars.map((ch, idx) =>
            `<div class="promo-choice" data-promo="${codes[idx]}">${window.ChessSvg.renderPiece(ch)}</div>`
        ).join('');
        choicesEl.querySelectorAll('.promo-choice').forEach(btn => {
            btn.addEventListener('click', () => {
                const promo = btn.getAttribute('data-promo');
                modal.classList.remove('open');
                if (pendingPromotion) {
                    sendMove(pendingPromotion.from, pendingPromotion.to, promo);
                    pendingPromotion = null;
                }
            });
        });
        modal.classList.add('open');
    }

    async function sendMove(from, to, promotion) {
        selectedSquare = null;
        if (stompClient && stompClient.connected) {
            stompClient.send(`/app/games/${state.matchId}/move`, {}, JSON.stringify({ from, to, promotion }));
        } else {
            const res = await fetch(`/api/games/${state.matchId}/move`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ from, to, promotion })
            });
            if (!res.ok) {
                const err = await res.json();
                showBanner(err.error || 'Illegal move', true);
            } else {
                state = await res.json();
                syncClockSnapshot(state);
                renderAll();
            }
        }
    }

    function renderPlayersAndStatus() {
        const topBar = document.getElementById('top-player-bar');
        const bottomBar = document.getElementById('bottom-player-bar');
        const topIsWhite = flipped;

        const wDelta = state.whiteRatingDelta != null ? ` (${state.whiteRatingDelta >= 0 ? '+' : ''}${state.whiteRatingDelta})` : '';
        const bDelta = state.blackRatingDelta != null ? ` (${state.blackRatingDelta >= 0 ? '+' : ''}${state.blackRatingDelta})` : '';

        const whiteInfo = `<div><strong>${state.whiteDisplayName}</strong> <span class="badge badge-gold">${state.whiteRating || '?'}${wDelta}</span></div>
                           <div id="white-clock" class="clock-box">--:--</div>`;
        const blackInfo = `<div><strong>${state.blackDisplayName}</strong> <span class="badge badge-gold">${state.blackRating || '?'}${bDelta}</span></div>
                           <div id="black-clock" class="clock-box">--:--</div>`;

        if (topBar && bottomBar) {
            topBar.innerHTML = topIsWhite ? whiteInfo : blackInfo;
            bottomBar.innerHTML = topIsWhite ? blackInfo : whiteInfo;
            topBar.classList.toggle('active-turn', state.status === 'IN_PROGRESS' && ((topIsWhite && state.activeTurn === 'WHITE') || (!topIsWhite && state.activeTurn === 'BLACK')));
            bottomBar.classList.toggle('active-turn', state.status === 'IN_PROGRESS' && ((!topIsWhite && state.activeTurn === 'WHITE') || (topIsWhite && state.activeTurn === 'BLACK')));
        }
        updateClockUi('white-clock', baseWhiteMs);
        updateClockUi('black-clock', baseBlackMs);

        const banner = document.getElementById('game-status-banner');
        if (banner) {
            if (state.status === 'IN_PROGRESS') {
                const offer = state.drawOfferBy ? ` · Draw offered by ${state.drawOfferBy}` : '';
                banner.textContent = `${state.activeTurn} to move · ${state.timeControlCode}${offer}`;
                banner.className = 'badge badge-gold';
            } else {
                const reason = state.terminationReason ? state.terminationReason.replace(/_/g, ' ') : '';
                banner.textContent = `${state.result.replace(/_/g, ' ')} (${reason})`;
                banner.className = 'badge badge-green';
            }
        }
    }

    function renderResultBanner() {
        const box = document.getElementById('result-banner');
        const title = document.getElementById('result-title');
        const sub = document.getElementById('result-subtitle');
        if (!box || !title || !sub) return;

        if (state.status === 'IN_PROGRESS') {
            box.classList.remove('visible');
            return;
        }
        const reason = state.terminationReason ? state.terminationReason.replace(/_/g, ' ') : '';
        title.textContent = `${state.result.replace(/_/g, ' ')} · ${reason}`;
        const eloParts = [];
        if (state.whiteRatingDelta != null) {
            eloParts.push(`${state.whiteUsername}: ${state.whiteRating} (${state.whiteRatingDelta >= 0 ? '+' : ''}${state.whiteRatingDelta})`);
        }
        if (state.blackRatingDelta != null) {
            eloParts.push(`${state.blackUsername}: ${state.blackRating} (${state.blackRatingDelta >= 0 ? '+' : ''}${state.blackRatingDelta})`);
        }
        sub.textContent = eloParts.length > 0 ? `Elo Update — ${eloParts.join(' · ')}` : 'Use the move list or evaluation chart below to review this game.';
        box.classList.add('visible');
    }

    function renderMoveList() {
        const el = document.getElementById('move-list');
        if (!el) return;
        const moves = state.moves || [];
        if (moves.length === 0) {
            el.innerHTML = '<div style="color:var(--muted);padding:6px;">No moves played yet.</div>';
            return;
        }
        const activeTargetPly = replayPly !== null ? replayPly : moves[moves.length - 1].ply;
        let rows = '';
        for (let i = 0; i < moves.length; i += 2) {
            const w = moves[i];
            const b = moves[i + 1];
            rows += `<div class="move-row">
                <span style="color:var(--muted);">${w.moveNumber}.</span>
                <span class="move-cell ${w.ply === activeTargetPly ? 'active-ply' : ''}" data-ply="${w.ply}">${w.san}</span>
                <span class="move-cell ${b && b.ply === activeTargetPly ? 'active-ply' : ''}" data-ply="${b ? b.ply : ''}">${b ? b.san : ''}</span>
            </div>`;
        }
        el.innerHTML = rows;
        el.querySelectorAll('.move-cell[data-ply]').forEach(cell => {
            const plyVal = cell.getAttribute('data-ply');
            if (!plyVal) return;
            cell.addEventListener('click', () => jumpToPly(parseInt(plyVal, 10)));
        });
        if (replayPly === null) {
            el.scrollTop = el.scrollHeight;
        }
    }

    function renderEvalChart() {
        const activeTargetPly = replayPly !== null
            ? replayPly
            : (state.moves && state.moves.length > 0 ? state.moves[state.moves.length - 1].ply : 0);
        window.EvalChart.render('eval-chart-box', state.analysis, activeTargetPly, (ply) => jumpToPly(ply));
    }

    function renderEvalBar() {
        const bar = document.getElementById('eval-bar-white');
        if (!bar) return;
        const pts = state.analysis || [];
        if (pts.length === 0) {
            bar.style.height = '50%';
            return;
        }
        const targetPly = replayPly !== null ? replayPly : (state.moves ? state.moves.length : 0);
        if (targetPly === 0) {
            bar.style.height = '50%';
            return;
        }
        const pt = pts.find(p => p.ply === targetPly) || pts[pts.length - 1];
        const clamped = Math.max(-700, Math.min(700, pt.evalCp));
        const whitePct = 50 + (clamped / 700) * 45;
        bar.style.height = `${whitePct.toFixed(1)}%`;
    }

    function jumpToPly(ply) {
        const total = state.moves ? state.moves.length : 0;
        if (ply >= total && state.status === 'IN_PROGRESS') {
            replayPly = null;
        } else {
            replayPly = Math.max(0, Math.min(total, ply));
        }
        renderBoard();
        renderMoveList();
        renderEvalChart();
        renderEvalBar();
    }

    function renderActionButtons() {
        const isParticipant = state.yourSide === 'WHITE' || state.yourSide === 'BLACK';
        const active = state.status === 'IN_PROGRESS';
        const resignBtn = document.getElementById('btn-resign');
        const drawOfferBtn = document.getElementById('btn-draw-offer');
        const drawAcceptBtn = document.getElementById('btn-draw-accept');

        if (resignBtn) resignBtn.style.display = isParticipant && active ? 'inline-flex' : 'none';
        if (drawOfferBtn) drawOfferBtn.style.display = isParticipant && active && !state.aiMatch ? 'inline-flex' : 'none';
        if (drawAcceptBtn) {
            const canAccept = isParticipant && active && state.drawOfferBy && state.drawOfferBy !== state.yourSide;
            drawAcceptBtn.style.display = canAccept ? 'inline-flex' : 'none';
        }
    }

    function showBanner(text, isError) {
        const toast = document.getElementById('toast-msg');
        if (!toast) return;
        toast.textContent = text;
        toast.style.color = isError ? '#ff7b72' : '#56d364';
        setTimeout(() => { toast.textContent = ''; }, 3500);
    }

    function bindControls() {
        document.getElementById('btn-flip')?.addEventListener('click', () => {
            flipped = !flipped;
            renderBoard();
            renderPlayersAndStatus();
        });

        document.getElementById('theme-select')?.addEventListener('change', (e) => {
            document.body.className = e.target.value;
            localStorage.setItem('chessarena_theme', e.target.value);
        });

        document.getElementById('btn-first')?.addEventListener('click', () => jumpToPly(0));
        document.getElementById('btn-prev')?.addEventListener('click', () => {
            const total = state.moves ? state.moves.length : 0;
            const cur = replayPly !== null ? replayPly : total;
            jumpToPly(cur - 1);
        });
        document.getElementById('btn-next')?.addEventListener('click', () => {
            const total = state.moves ? state.moves.length : 0;
            const cur = replayPly !== null ? replayPly : total;
            jumpToPly(cur + 1);
        });
        document.getElementById('btn-last')?.addEventListener('click', () => {
            replayPly = null;
            renderBoard();
            renderMoveList();
            renderEvalChart();
            renderEvalBar();
        });

        document.getElementById('btn-resign')?.addEventListener('click', async () => {
            await fetch(`/api/games/${state.matchId}/resign`, { method: 'POST' });
        });
        document.getElementById('btn-draw-offer')?.addEventListener('click', async () => {
            await fetch(`/api/games/${state.matchId}/draw-offer`, { method: 'POST' });
        });
        document.getElementById('btn-draw-accept')?.addEventListener('click', async () => {
            await fetch(`/api/games/${state.matchId}/draw-accept`, { method: 'POST' });
        });
        document.getElementById('btn-analyze')?.addEventListener('click', async () => {
            const btn = document.getElementById('btn-analyze');
            btn.disabled = true;
            btn.textContent = 'Analyzing...';
            try {
                const res = await fetch(`/api/games/${state.matchId}/analyze`, { method: 'POST' });
                if (res.ok) {
                    state.analysis = await res.json();
                    renderEvalChart();
                    renderEvalBar();
                }
            } finally {
                btn.disabled = false;
                btn.textContent = 'Run Analysis';
            }
        });
    }

    return { init };
})();
