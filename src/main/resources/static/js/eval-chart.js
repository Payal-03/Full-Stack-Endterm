/**
 * Interactive SVG per-move centipawn evaluation chart.
 * Clicking any point jumps the replay board directly to that ply.
 */
window.EvalChart = (() => {
    function render(containerId, analysisPoints, activePly, onSelectPly) {
        const container = document.getElementById(containerId);
        if (!container) return;

        if (!analysisPoints || analysisPoints.length === 0) {
            container.innerHTML = `<div style="color: var(--muted); font-size: 0.86rem; padding: 14px; text-align: center;">
                No evaluation data yet. Click <strong>Run Analysis</strong> to compute per-move centipawn evaluation.
            </div>`;
            return;
        }

        const w = 520;
        const h = 150;
        const padX = 24;
        const padY = 16;
        const midY = h / 2;

        const clampCp = (cp) => Math.max(-800, Math.min(800, cp));
        const xFor = (i) => {
            if (analysisPoints.length === 1) return w / 2;
            return padX + (i / (analysisPoints.length - 1)) * (w - padX * 2);
        };
        const yFor = (cp) => {
            const norm = clampCp(cp) / 800; // -1 to +1
            return midY - norm * (midY - padY);
        };

        let pathD = '';
        let areaD = '';
        analysisPoints.forEach((pt, idx) => {
            const x = xFor(idx).toFixed(1);
            const y = yFor(pt.evalCp).toFixed(1);
            pathD += (idx === 0 ? `M ${x} ${y}` : ` L ${x} ${y}`);
            areaD += (idx === 0 ? `M ${x} ${midY} L ${x} ${y}` : ` L ${x} ${y}`);
        });
        const lastX = xFor(analysisPoints.length - 1).toFixed(1);
        areaD += ` L ${lastX} ${midY} Z`;

        const dots = analysisPoints.map((pt, idx) => {
            const x = xFor(idx).toFixed(1);
            const y = yFor(pt.evalCp).toFixed(1);
            const isSelected = pt.ply === activePly;
            let color = '#58a6ff';
            if (pt.classification === 'BLUNDER') color = '#f85149';
            else if (pt.classification === 'MISTAKE') color = '#f0883e';
            else if (pt.classification === 'INACCURACY') color = '#e3b341';
            else if (pt.classification === 'BEST') color = '#56d364';

            const r = isSelected ? 5.5 : 3.4;
            const stroke = isSelected ? '#ffffff' : '#0d1117';
            const cpLabel = pt.mateIn != null ? `#${pt.mateIn}` : (pt.evalCp / 100).toFixed(2);
            return `<circle class="eval-node" data-ply="${pt.ply}" cx="${x}" cy="${y}" r="${r}"
                        fill="${color}" stroke="${stroke}" stroke-width="1.5" style="cursor:pointer;">
                        <title>Move ${pt.ply}: ${pt.san} (${cpLabel}) [${pt.classification}]</title>
                    </circle>`;
        }).join('');

        container.innerHTML = `
            <svg viewBox="0 0 ${w} ${h}" width="100%" height="150" style="background:#0d1117;border-radius:8px;border:1px solid var(--border);">
                <line x1="${padX}" y1="${midY}" x2="${w - padX}" y2="${midY}" stroke="#30363d" stroke-dasharray="4 4"/>
                <text x="4" y="16" fill="#8b949e" font-size="10">+8</text>
                <text x="6" y="${midY + 4}" fill="#8b949e" font-size="10">0</text>
                <text x="4" y="${h - 6}" fill="#8b949e" font-size="10">-8</text>
                <path d="${areaD}" fill="rgba(240, 180, 41, 0.16)"/>
                <path d="${pathD}" fill="none" stroke="#f0b429" stroke-width="2.2"/>
                ${dots}
            </svg>
        `;

        container.querySelectorAll('.eval-node').forEach(node => {
            node.addEventListener('click', () => {
                const ply = parseInt(node.getAttribute('data-ply'), 10);
                if (typeof onSelectPly === 'function') onSelectPly(ply);
            });
        });
    }

    return { render };
})();
