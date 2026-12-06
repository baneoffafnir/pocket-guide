package app.pocketguide.core.audio;

/**
 * The Game Boy sound hardware: two pulse channels (the first with frequency sweep), a wave channel and a noise channel,
 * driven by register writes from {@link GbEngine}. Renders stereo 16-bit samples.
 */
public final class GbApu {
    private static final int[][] DUTY = {{0, 0, 0, 0, 0, 0, 0, 1}, {1, 0, 0, 0, 0, 0, 0, 1}, {1, 0, 0, 0, 0, 1, 1, 1}, {0, 1, 1, 1, 1, 1, 1, 0}};
    private static final int OVERSAMPLE = 4;

    final int rate;
    final int[][] reg = new int[4][5];
    int term, master = 0x77, sweepReg = 0x08;
    final int[] wave = new int[32];

    private final boolean[] on = new boolean[4];
    private final int[] vol = new int[4], envTimer = new int[4];
    private final double[] phase = new double[4];
    private int lfsr = 0x7FFF;
    private double noiseAcc, seqAcc;
    private int seqStep;
    private int sweepShadow, sweepTimer;
    private boolean sweepOn;
    private double hpL, hpR, lastL, lastR, lpL, lpR;
    /** Per hardware channel: is a sound effect (rather than the music) playing on it? Set by the engine. */
    final boolean[] sfx = new boolean[4];
    public volatile float musicGain = 1f, sfxGain = 1f;

    public GbApu(int rate) {
        this.rate = rate;
        reg[2][0] = 0x80;   // NR30: the wave channel's DAC starts on
    }

    void write(int ch, int r, int v) {
        v &= 0xFF;
        reg[ch][r] = v;
        if (r == 4 && (v & 0x80) != 0) trigger(ch);
        if (r == 2 && ch != 2 && (v & 0xF8) == 0) on[ch] = false;   // DAC off
        // NR30: turning the wave DAC off stops the channel; turning it on again does not restart it, only a trigger does
        if (r == 0 && ch == 2 && (v & 0x80) == 0) on[2] = false;
    }

    private int freq(int ch) { return ((reg[ch][4] & 7) << 8) | reg[ch][3]; }

    private void trigger(int ch) {
        if (ch == 2) {
            on[2] = (reg[2][0] & 0x80) != 0;
            phase[2] = 0;
            return;
        }
        int env = reg[ch][2];
        on[ch] = (env & 0xF8) != 0;
        vol[ch] = env >> 4;
        envTimer[ch] = env & 7;
        if (ch == 3) lfsr = 0x7FFF;
        if (ch == 0) {
            sweepShadow = freq(0);
            int period = (sweepReg >> 4) & 7, shift = sweepReg & 7;
            sweepTimer = period == 0 ? 8 : period;
            sweepOn = period != 0 || shift != 0;
            if (shift != 0 && sweepCalc() > 2047) on[0] = false;
        }
    }

    private int sweepCalc() {
        int d = sweepShadow >> (sweepReg & 7);
        return (sweepReg & 8) != 0 ? sweepShadow - d : sweepShadow + d;
    }

    /** 512 Hz frame sequencer: sweep at 128 Hz, volume envelopes at 64 Hz. */
    private void sequencer() {
        seqStep = (seqStep + 1) & 7;
        if ((seqStep == 2 || seqStep == 6) && sweepOn && on[0]) {
            if (--sweepTimer <= 0) {
                int period = (sweepReg >> 4) & 7;
                sweepTimer = period == 0 ? 8 : period;
                if (period != 0) {
                    int nf = sweepCalc();
                    if (nf > 2047) on[0] = false;
                    else if ((sweepReg & 7) != 0) {
                        sweepShadow = nf;
                        reg[0][3] = nf & 0xFF;
                        reg[0][4] = (reg[0][4] & ~7) | (nf >> 8);
                        if (sweepCalc() > 2047) on[0] = false;
                    }
                }
            }
        }
        if (seqStep == 7) {
            for (int ch = 0; ch < 4; ch++) {
                if (ch == 2) continue;
                int env = reg[ch][2], period = env & 7;
                if (period == 0) continue;
                if (--envTimer[ch] <= 0) {
                    envTimer[ch] = period;
                    if ((env & 8) != 0) { if (vol[ch] < 15) vol[ch]++; } else if (vol[ch] > 0) vol[ch]--;
                }
            }
        }
    }

    /** Renders n stereo frames into out (interleaved L, R) starting at off. */
    void render(short[] out, int off, int n) {
        double seqStepLen = rate / 512.0;
        for (int i = 0; i < n; i++) {
            seqAcc += 1;
            while (seqAcc >= seqStepLen) { seqAcc -= seqStepLen; sequencer(); }
            double l = 0, r = 0;
            for (int ch = 0; ch < 4; ch++) {
                double s = sample(ch);
                double g = sfx[ch] ? sfxGain : musicGain;
                if ((term & (0x10 << ch)) != 0) l += s * g;
                if ((term & (1 << ch)) != 0) r += s * g;
            }
            l *= (((master >> 4) & 7) + 1) / 8.0;
            r *= ((master & 7) + 1) / 8.0;
            // the console's output capacitor: removes the DC offset
            double yl = l - lastL + 0.9985 * hpL, yr = r - lastR + 0.9985 * hpR;
            lastL = l; lastR = r; hpL = yl; hpR = yr;
            // a gentle low pass, like the tiny speaker
            lpL += (yl - lpL) * 0.55; lpR += (yr - lpR) * 0.55;
            out[off + 2 * i] = clip(lpL * 6500);
            out[off + 2 * i + 1] = clip(lpR * 6500);
        }
    }

    private static short clip(double v) {
        return (short) Math.max(-32767, Math.min(32767, v));
    }

    private double sample(int ch) {
        if (!on[ch]) return 0;
        int f = freq(ch);
        switch (ch) {
            case 0: case 1: {
                double hz = 131072.0 / (2048 - f);
                if (hz > rate / 2.0) return 0;
                int[] d = DUTY[reg[ch][1] >> 6];
                double step = hz * 8 / rate / OVERSAMPLE, acc = 0;
                for (int k = 0; k < OVERSAMPLE; k++) {
                    phase[ch] += step;
                    if (phase[ch] >= 8) phase[ch] -= 8;
                    acc += d[(int) phase[ch]];
                }
                return acc / OVERSAMPLE * vol[ch] / 15.0;
            }
            case 2: {
                int code = (reg[2][2] >> 5) & 3;
                if (code == 0) return 0;
                double hz = 65536.0 / (2048 - f);
                double step = hz * 32 / rate / OVERSAMPLE, acc = 0;
                for (int k = 0; k < OVERSAMPLE; k++) {
                    phase[2] += step;
                    if (phase[2] >= 32) phase[2] -= 32;
                    acc += wave[(int) phase[2]] >> (code - 1);
                }
                return acc / OVERSAMPLE / 15.0;
            }
            default: {
                int poly = reg[3][3];
                int s = poly >> 4, div = poly & 7;
                double clock = 524288.0 / (div == 0 ? 0.5 : div) / (1 << (s + 1));
                noiseAcc += clock / rate;
                int steps = (int) noiseAcc;
                noiseAcc -= steps;
                double acc = 0;
                int count = Math.max(1, Math.min(steps, 64));
                for (int k = 0; k < count; k++) {
                    if (k < steps) {
                        int bit = (lfsr ^ (lfsr >> 1)) & 1;
                        lfsr = (lfsr >> 1) | (bit << 14);
                        if ((poly & 8) != 0) lfsr = (lfsr & ~0x40) | (bit << 6);
                    }
                    acc += (~lfsr) & 1;
                }
                return acc / count * vol[3] / 15.0;
            }
        }
    }
}
