/**
 * Original vector SVG chess piece artwork designed for Online Chess Arena.
 * Each piece returns clean, crisp inline SVG without external sprite dependencies.
 */
window.ChessSvg = (() => {
    function palette(color) {
        if (color === 'w') {
            return {
                fill: '#fcfaf2',
                stroke: '#1f2937',
                detail: '#d97706'
            };
        }
        return {
            fill: '#1e2430',
            stroke: '#0b0e14',
            detail: '#f0b429'
        };
    }

    function renderPiece(fenChar) {
        if (!fenChar) return '';
        const isWhite = fenChar === fenChar.toUpperCase();
        const p = palette(isWhite ? 'w' : 'b');
        const type = fenChar.toLowerCase();
        const innerStroke = isWhite ? '#374151' : '#e5e7eb';

        const shapes = {
            p: `
                <circle cx="22.5" cy="14" r="6" fill="${p.fill}" stroke="${p.stroke}" stroke-width="2"/>
                <path d="M16 21 C16 19 29 19 29 21 L26 30 L19 30 Z" fill="${p.fill}" stroke="${p.stroke}" stroke-width="2"/>
                <rect x="12" y="31" width="21" height="5" rx="2.5" fill="${p.fill}" stroke="${p.stroke}" stroke-width="2"/>
                <line x1="15" y1="33.5" x2="30" y2="33.5" stroke="${p.detail}" stroke-width="1.5"/>
            `,
            r: `
                <path d="M12 10 H16 V14 H20 V10 H25 V14 H29 V10 H33 V17 L30 20 V31 H15 V20 L12 17 Z" fill="${p.fill}" stroke="${p.stroke}" stroke-width="2" stroke-linejoin="round"/>
                <rect x="11" y="32" width="23" height="5" rx="2" fill="${p.fill}" stroke="${p.stroke}" stroke-width="2"/>
                <line x1="16" y1="22" x2="29" y2="22" stroke="${p.detail}" stroke-width="1.6"/>
            `,
            n: `
                <path d="M14 33 L16 22 L12 19 L17 11 L22 9 L24 12 C30 13 33 19 32 33 Z" fill="${p.fill}" stroke="${p.stroke}" stroke-width="2" stroke-linejoin="round"/>
                <circle cx="19" cy="15.5" r="1.4" fill="${p.detail}"/>
                <rect x="11" y="32" width="23" height="5" rx="2" fill="${p.fill}" stroke="${p.stroke}" stroke-width="2"/>
            `,
            b: `
                <circle cx="22.5" cy="9" r="2.6" fill="${p.detail}" stroke="${p.stroke}" stroke-width="1.5"/>
                <path d="M22.5 12 C15 16 14 25 16 31 H29 C31 25 30 16 22.5 12 Z" fill="${p.fill}" stroke="${p.stroke}" stroke-width="2"/>
                <path d="M19 20 L26 26 M26 20 L19 26" stroke="${innerStroke}" stroke-width="1.6" stroke-linecap="round"/>
                <rect x="11" y="32" width="23" height="5" rx="2" fill="${p.fill}" stroke="${p.stroke}" stroke-width="2"/>
            `,
            q: `
                <circle cx="10" cy="14" r="2.2" fill="${p.detail}" stroke="${p.stroke}" stroke-width="1.3"/>
                <circle cx="16.5" cy="10" r="2.2" fill="${p.detail}" stroke="${p.stroke}" stroke-width="1.3"/>
                <circle cx="22.5" cy="8.5" r="2.4" fill="${p.detail}" stroke="${p.stroke}" stroke-width="1.3"/>
                <circle cx="28.5" cy="10" r="2.2" fill="${p.detail}" stroke="${p.stroke}" stroke-width="1.3"/>
                <circle cx="35" cy="14" r="2.2" fill="${p.detail}" stroke="${p.stroke}" stroke-width="1.3"/>
                <path d="M11 16 L16 26 L17 13 L22.5 25 L28 13 L29 26 L34 16 L31 31 H14 Z" fill="${p.fill}" stroke="${p.stroke}" stroke-width="2" stroke-linejoin="round"/>
                <rect x="11" y="32" width="23" height="5" rx="2" fill="${p.fill}" stroke="${p.stroke}" stroke-width="2"/>
            `,
            k: `
                <path d="M22.5 6 V13 M19 9.5 H26" stroke="${p.detail}" stroke-width="2.4" stroke-linecap="round"/>
                <path d="M14 31 C11 23 13 15 19 15 C21 15 22.5 17 22.5 17 C22.5 17 24 15 26 15 C32 15 34 23 31 31 Z" fill="${p.fill}" stroke="${p.stroke}" stroke-width="2" stroke-linejoin="round"/>
                <line x1="22.5" y1="17" x2="22.5" y2="30" stroke="${innerStroke}" stroke-width="1.6"/>
                <rect x="11" y="32" width="23" height="5" rx="2" fill="${p.fill}" stroke="${p.stroke}" stroke-width="2"/>
            `
        };

        return `<svg viewBox="0 0 45 45" width="100%" height="100%" aria-label="${fenChar}">${shapes[type] || ''}</svg>`;
    }

    return { renderPiece };
})();
