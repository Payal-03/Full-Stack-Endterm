/**
 * Lightweight Web Audio synthesizer for chess move, capture, check, and match end sounds.
 */
window.ArenaAudio = (() => {
    let ctx = null;
    function getCtx() {
        if (!ctx && (window.AudioContext || window.webkitAudioContext)) {
            const Ctor = window.AudioContext || window.webkitAudioContext;
            ctx = new Ctor();
        }
        return ctx;
    }

    function beep(freq, durationMs, type = 'sine', gainVal = 0.08) {
        try {
            const audio = getCtx();
            if (!audio) return;
            const osc = audio.createOscillator();
            const gain = audio.createGain();
            osc.type = type;
            osc.frequency.setValueAtTime(freq, audio.currentTime);
            gain.gain.setValueAtTime(gainVal, audio.currentTime);
            gain.gain.exponentialRampToValueAtTime(0.001, audio.currentTime + durationMs / 1000);
            osc.connect(gain);
            gain.connect(audio.destination);
            osc.start();
            osc.stop(audio.currentTime + durationMs / 1000);
        } catch (_) {}
    }

    return {
        move: () => beep(320, 70, 'triangle', 0.08),
        capture: () => beep(210, 95, 'sawtooth', 0.07),
        check: () => beep(620, 140, 'square', 0.06),
        gameEnd: () => {
            beep(440, 120, 'sine', 0.08);
            setTimeout(() => beep(554, 180, 'sine', 0.08), 110);
        }
    };
})();
