package app.pocketguide.core.audio;

/**
 * A port of the Red/Blue sound engine (audio/engine_1.asm in pret/pokered): eight software channels (four music,
 * four sound effects) read the bytes from {@link GbAsm} once per video frame and write the sound registers of
 * {@link GbApu}. Music, sound effects and Pokémon cries play exactly as in the game.
 */
public final class GbEngine {
    public static final double FPS = 4194304.0 / 70224.0;
    private static final int[] PITCHES = {0xF82C, 0xF89D, 0xF907, 0xF96B, 0xF9CA, 0xFA23, 0xFA77, 0xFAC7, 0xFB12, 0xFB58, 0xFB9B, 0xFBDA};
    private static final int MUSIC = 300, SFX = 100, CRY = 200;   // sound ids: < 20 are noise instruments (drums)

    // flags1
    private static final int SOUND_CALL = 1, PERFECT_PITCH = 2, NOISE_OR_SFX = 4, VIBRATO_DOWN = 8, PITCH_SLIDE_ON = 16,
        PITCH_SLIDE_DEC = 32, ROTATE_DUTY = 64;
    // flags2
    private static final int EXECUTE_MUSIC = 1;

    public final GbAsm asm;
    public final GbApu apu;
    private final byte[] mem;

    private final int[] ptr = new int[8], ret = new int[8], id = new int[8], flags1 = new int[8], flags2 = new int[8],
        duty = new int[8], dutyPattern = new int[8], vibDelay = new int[8], vibReload = new int[8], vibExtent = new int[8],
        vibRate = new int[8], freqLow = new int[8], loops = new int[8], delay = new int[8], frac = new int[8],
        speed = new int[8], volume = new int[8], octave = new int[8], slideLen = new int[8], slideSteps = new int[8],
        slideStepsFrac = new int[8], slideFrac = new int[8], slideHi = new int[8], slideLo = new int[8],
        targetHi = new int[8], targetLo = new int[8];
    private int musicTempo = 0x100, musicWave, sfxWave, panning = 0xFF, freqMod, tempoMod, savedVolume;
    private double frameAcc;
    private String music;
    /**
     * For an engine that only plays effects: in the game the music takes a channel back when an effect ends on it.
     * Without music the last note would hang on (a jingle ending on a held wave note beeps forever), so it is cut.
     */
    public boolean effectsOnly;

    public GbEngine(GbAsm asm, int rate) {
        this.asm = asm;
        this.mem = asm.mem;
        this.apu = new GbApu(rate);
    }

    public String music() { return music; }

    public boolean musicPlaying() {
        for (int c = 0; c < 4; c++) if (id[c] != 0) return true;
        return false;
    }

    public boolean sfxPlaying() {
        for (int c = 4; c < 8; c++) if (id[c] != 0 && id[c] > 19) return true;
        return false;
    }

    // ------------------------------------------------------------------------------------------------ public API

    /** Starts a song by its header label, e.g. "Music_PalletTown". Null or unknown stops the music. */
    public void playMusic(String label) {
        music = label;
        int a = label == null ? -1 : asm.addr(label);
        for (int c = 0; c < 4; c++) { reset(c); id[c] = 0; }
        musicTempo = 0x100;
        musicWave = 0;
        sfxWave = 0;
        panning = 0xFF;
        apu.master = 0x77;
        apu.sweepReg = 0x08;
        apu.term &= 0x00;   // the engine clears all output; sound effects enable theirs again on their next note
        for (int c = 0; c < 4; c++) apu.write(c, 2, 0);
        if (a >= 0) start(a, MUSIC);
    }

    /** Plays a sound effect by header label, e.g. "SFX_Press_AB_1". */
    public void playSfx(String label) {
        int a = asm.addr(label);
        if (a >= 0) sfx(a, SFX);
    }

    /** Plays a Pokémon cry: base cry 0..37, pitch and length modifiers from data/pokemon/cries.asm. */
    public void playCry(int base, int pitch, int length) {
        int a = asm.addr(String.format("SFX_Cry%02X_1", base));
        if (a < 0) return;
        freqMod = pitch & 0xFF;
        tempoMod = length & 0xFF;
        sfx(a, CRY);
    }

    public void stopSfx() {
        for (int c = 4; c < 8; c++) { id[c] = 0; }
        for (int h = 0; h < 4; h++) apu.sfx[h] = false;
    }

    /** Renders n stereo frames, running the engine at the Game Boy's frame rate. */
    public void render(short[] out, int n) {
        int done = 0;
        double perFrame = apu.rate / FPS;
        while (done < n) {
            if (frameAcc <= 0) {
                update();
                frameAcc += perFrame;
            }
            int k = Math.min(n - done, (int) Math.ceil(frameAcc));
            if (k <= 0) k = 1;
            apu.render(out, done * 2, k);
            done += k;
            frameAcc -= k;
        }
    }

    // ------------------------------------------------------------------------------------------------ engine

    private int next(int c) { return mem[ptr[c]++] & 0xFF; }

    private void reset(int c) {
        ptr[c] = ret[c] = flags1[c] = flags2[c] = duty[c] = dutyPattern[c] = vibDelay[c] = vibExtent[c] = vibRate[c] = 0;
        freqLow[c] = vibReload[c] = slideLen[c] = slideSteps[c] = slideStepsFrac[c] = slideFrac[c] = slideHi[c] = 0;
        slideLo[c] = targetHi[c] = targetLo[c] = frac[c] = volume[c] = octave[c] = 0;
        loops[c] = 1;
        delay[c] = 1;
        speed[c] = 1;
    }

    private void sfx(int header, int sid) {
        int count = ((mem[header] & 0xFF) >> 6) + 1;
        for (int i = 0; i < count; i++) {
            int c = mem[header + 3 * i] & 0x0F;
            if (id[c] != 0 && c == 7 && sid < 20 && id[c] >= 20) return;   // a drum does not cut off a sound effect
            reset(c);
            id[c] = 0;
            if (c == 4) apu.sweepReg = 0x08;
        }
        start(header, sid);
    }

    private void start(int header, int sid) {
        int count = ((mem[header] & 0xFF) >> 6) + 1;
        int first = mem[header] & 0x0F;
        for (int i = 0; i < count; i++) {
            int h = header + 3 * i;
            int c = mem[h] & 0x0F;
            id[c] = sid;
            if (c >= 3) flags1[c] |= NOISE_OR_SFX;
            ptr[c] = (mem[h + 1] & 0xFF) | ((mem[h + 2] & 0xFF) << 8);
        }
        if (sid == CRY && first >= 4) {
            id[4] = id[5] = id[6] = id[7] = CRY;
            ptr[6] = asm.retByte;
            if (savedVolume == 0) { savedVolume = apu.master; apu.master = 0x77; }
        }
    }

    private boolean isCry() { return id[4] == CRY; }

    private void update() {
        for (int c = 0; c < 8; c++) {
            if (id[c] != 0) affects(c);
        }
        for (int h = 0; h < 4; h++) apu.sfx[h] = id[h + 4] != 0;
    }

    private void affects(int c) {
        if (delay[c] == 1) { nextNote(c); return; }
        delay[c] = (delay[c] - 1) & 0xFF;
        if (c < 4 && id[c + 4] != 0) return;
        if ((flags1[c] & ROTATE_DUTY) != 0) rotateDuty(c);
        if ((flags2[c] & EXECUTE_MUSIC) == 0 && (flags1[c] & NOISE_OR_SFX) != 0) return;
        if ((flags1[c] & PITCH_SLIDE_ON) != 0) { pitchSlide(c); return; }
        if (vibDelay[c] != 0) { vibDelay[c]--; return; }
        int ext = vibExtent[c];
        if (ext == 0) return;
        if ((vibRate[c] & 0xF) != 0) { vibRate[c]--; return; }
        int hi = vibRate[c] >> 4;
        vibRate[c] = (hi << 4) | hi;
        int e = freqLow[c], a;
        if ((flags1[c] & VIBRATO_DOWN) != 0) {
            flags1[c] &= ~VIBRATO_DOWN;
            a = e - (ext & 0xF);
            if (a < 0) a = 0;
        } else {
            flags1[c] |= VIBRATO_DOWN;
            a = e + (ext >> 4);
            if (a > 0xFF) a = 0xFF;
        }
        apu.write(c & 3, 3, a);
    }

    private void nextNote(int c) {
        vibDelay[c] = vibReload[c];
        flags1[c] &= ~(PITCH_SLIDE_ON | PITCH_SLIDE_DEC);
        commands(c);
    }

    /** Executes commands until one takes time (a note, a rest) or the channel ends. */
    private void commands(int c) {
        for (int guard = 0; guard < 10000; guard++) {
            int d = next(c);
            if (d == 0xFF) {   // sound_ret
                if ((flags1[c] & SOUND_CALL) != 0) {
                    flags1[c] &= ~SOUND_CALL;
                    ptr[c] = ret[c];
                    continue;
                }
                if (c >= 3) {
                    flags1[c] &= ~NOISE_OR_SFX;
                    flags2[c] &= ~EXECUTE_MUSIC;
                    if (c == 6) { apu.write(2, 0, 0); apu.write(2, 0, 0x80); }   // restart the wave channel: it falls silent
                } else {
                    apu.term &= ~(0x11 << (c & 3));
                }
                if (isCry()) {
                    if (c != 4) {   // the other cry channels wait for channel 5
                        ptr[c]--;
                        return;
                    }
                    if (savedVolume != 0) { apu.master = savedVolume; savedVolume = 0; }
                }
                id[c] = 0;
                if (effectsOnly && c >= 4) apu.term &= ~(0x11 << (c & 3));
                return;
            }
            if (d == 0xFD) {   // sound_call
                int a = next(c) | (next(c) << 8);
                ret[c] = ptr[c];
                ptr[c] = a;
                flags1[c] |= SOUND_CALL;
                continue;
            }
            if (d == 0xFE) {   // sound_loop
                int count = next(c);
                if (count != 0) {
                    if (loops[c] == count) { loops[c] = 1; ptr[c] += 2; continue; }
                    loops[c]++;
                }
                ptr[c] = next(c) | (next(c) << 8);
                continue;
            }
            int hi = d & 0xF0;
            if (hi == 0xD0) {   // note_type / drum_speed
                speed[c] = d & 0xF;
                if (c == 3) continue;
                int p = next(c);
                if (c == 2 || c == 6) {
                    if (c == 2) musicWave = p & 0xF; else sfxWave = p & 0xF;
                    volume[c] = (p & 0x30) << 1;
                } else volume[c] = p;
                continue;
            }
            if (d == 0xE8) { flags1[c] ^= PERFECT_PITCH; continue; }
            if (d == 0xEA) {   // vibrato
                vibDelay[c] = vibReload[c] = next(c);
                int p = next(c), ext = p >> 4;
                vibExtent[c] = ((ext / 2 + ext % 2) << 4) | (ext / 2);
                vibRate[c] = ((p & 0xF) << 4) | (p & 0xF);
                continue;
            }
            if (d == 0xEB) {   // pitch_slide, followed by the note it slides from
                slideLen[c] = next(c);
                int p = next(c);
                int f = calcFreq(p & 0xF, p >> 4);
                targetHi[c] = f >> 8;
                targetLo[c] = f & 0xFF;
                flags1[c] |= PITCH_SLIDE_ON;
                noteLength(c, next(c));
                return;
            }
            if (d == 0xEC) { duty[c] = (next(c) << 6) & 0xC0; continue; }
            if (d == 0xED) {
                int t = (next(c) << 8) | next(c);
                if (c < 4) { musicTempo = t; for (int i = 0; i < 4; i++) frac[i] = 0; }
                else for (int i = 4; i < 8; i++) frac[i] = 0;
                continue;
            }
            if (d == 0xEE) { panning = next(c); continue; }
            if (d == 0xEF) { next(c); continue; }
            if (d == 0xFC) {
                int p = next(c);
                dutyPattern[c] = p;
                duty[c] = p & 0xC0;
                flags1[c] |= ROTATE_DUTY;
                continue;
            }
            if (d == 0xF0) { apu.master = next(c); continue; }
            if (d == 0xF8) { flags2[c] |= EXECUTE_MUSIC; continue; }
            if (hi == 0xE0) { octave[c] = d & 0xF; continue; }
            if (hi == 0x20 && c >= 3 && (flags2[c] & EXECUTE_MUSIC) == 0) {   // square_note / noise_note
                noteLength(c, d);
                apu.write(c & 3, 1, duty[c] | (delay[c] & 0x3F));
                apu.write(c & 3, 2, next(c));
                int e = next(c);
                int hiByte = c == 7 ? 0 : next(c);
                dutyAndLength(c);
                enableOutput(c);
                waveAndFrequency(c, e, hiByte);
                return;
            }
            if (d == 0x10 && c >= 4 && (flags2[c] & EXECUTE_MUSIC) == 0) { apu.sweepReg = next(c); continue; }
            if (c == 3 && hi <= 0xB0) {   // drums on the music noise channel
                int inst;
                if (hi == 0xB0) inst = next(c); else inst = hi >> 4;
                int a = asm.addr(String.format("SFX_Noise_Instrument%02d_1", inst));
                if (a >= 0) sfx(a, inst);
                noteLength(c, d & 0x0F);
                return;
            }
            noteLength(c, d);
            return;
        }
        id[c] = 0;   // runaway data
    }

    private void noteLength(int c, int d) {
        int len = (d & 0xF) + 1;
        int l = (len * speed[c]) & 0xFF;
        int tempo;   // sound effects always run at $100, cries at $80 plus their length modifier (Audio1_SetSfxTempo)
        if (c < 4) tempo = musicTempo;
        else if (c == 7) tempo = 0x100;
        else tempo = isCry() ? 0x80 + tempoMod : 0x100;
        int res = (frac[c] + l * tempo) & 0xFFFF;
        frac[c] = res & 0xFF;
        delay[c] = (res >> 8) & 0xFF;
        if ((flags2[c] & EXECUTE_MUSIC) == 0 && (flags1[c] & NOISE_OR_SFX) != 0) return;
        notePitch(c, d);
    }

    private void notePitch(int c, int d) {
        int hi = d & 0xF0;
        if (hi == 0xC0) {   // rest
            if (c < 4 && id[c + 4] != 0) return;
            if (c == 2 || c == 6) apu.term &= ~(0x11 << 2);
            else { apu.write(c & 3, 2, 0x08); apu.write(c & 3, 4, 0x80); }
            return;
        }
        int f = calcFreq(hi >> 4, octave[c]);
        if ((flags1[c] & PITCH_SLIDE_ON) != 0) initSlide(c, f);
        if (c < 4 && id[c + 4] != 0) return;
        apu.write(c & 3, 2, volume[c]);
        dutyAndLength(c);
        enableOutput(c);
        int e = f & 0xFF, hiByte = f >> 8;
        if ((flags1[c] & PERFECT_PITCH) != 0) e = (e + 1) & 0xFF;
        freqLow[c] = e;
        waveAndFrequency(c, e, hiByte);
    }

    private static int calcFreq(int note, int oct) {
        int v = (short) PITCHES[note % 12];
        for (int a = oct; a < 7; a++) v >>= 1;
        int e = v & 0xFF, d = ((v >> 8) + 8) & 0xFF;
        return (d << 8) | e;
    }

    private void dutyAndLength(int c) {
        if (c == 2 || c == 6) apu.write(2, 1, delay[c]);
        else apu.write(c & 3, 1, (delay[c] & 0x3F) | duty[c]);
    }

    private void enableOutput(int c) {
        int mask = 0x11 << (c & 3);
        if (c == 7 || (c < 4 && id[c + 4] == 0)) {
            apu.term = (apu.term & ~mask) | (panning & mask);
        } else {
            apu.term |= mask;
        }
    }

    private void waveAndFrequency(int c, int e, int d) {
        if (c == 2 || c == 6) {
            int w = c == 2 ? musicWave : sfxWave;
            int[] shape = asm.waves.get(Math.min(w, asm.waves.size() - 1));
            apu.write(2, 0, 0);   // stop the wave channel while its pattern is loaded, then switch it on again
            System.arraycopy(shape, 0, apu.wave, 0, 32);
            apu.write(2, 0, 0x80);
        }
        d = (d | 0x80) & 0xC7;
        apu.write(c & 3, 3, e);
        apu.write(c & 3, 4, d);
        if (isCry() && c >= 4) {
            int s = e + freqMod;
            if (s > 0xFF) d++;
            apu.write(c & 3, 3, s & 0xFF);
            apu.write(c & 3, 4, d & 0xFF);
        }
    }

    private void rotateDuty(int c) {
        int p = dutyPattern[c];
        p = ((p << 2) | (p >> 6)) & 0xFF;
        dutyPattern[c] = p;
        apu.write(c & 3, 1, (apu.reg[c & 3][1] & 0x3F) | (p & 0xC0));
    }

    private void initSlide(int c, int f) {
        int d = f >> 8, e = f & 0xFF;
        slideHi[c] = d;
        slideLo[c] = e;
        int a = delay[c] - slideLen[c];
        if (a < 0) a = 1;
        if (a == 0) a = 1;
        slideLen[c] = a;
        int e2 = e - targetLo[c];
        int borrow = e2 < 0 ? 1 : 0;
        e2 &= 0xFF;
        int a2 = d - borrow - targetHi[c];
        if (a2 < 0) {   // target is higher (with the original's borrow bug)
            int le = targetLo[c] - slideLo[c];
            int b2 = le < 0 ? 1 : 0;
            e2 = le & 0xFF;
            int dd = (slideHi[c] - b2) & 0xFF;
            d = (targetHi[c] - dd) & 0xFF;
            flags1[c] &= ~PITCH_SLIDE_DEC;
        } else {
            d = a2 & 0xFF;
            flags1[c] |= PITCH_SLIDE_DEC;
        }
        int q = 0, len = slideLen[c];
        for (int guard = 0; guard < 70000; guard++) {
            q++;
            int s = e2 - len;
            e2 = s & 0xFF;
            if (s >= 0) continue;
            if (d == 0) break;
            d--;
        }
        int rem = (e2 + len) & 0xFF;
        slideSteps[c] = q & 0xFF;
        slideStepsFrac[c] = rem;
        slideFrac[c] = rem;
    }

    private void pitchSlide(int c) {
        int de;
        if ((flags1[c] & PITCH_SLIDE_DEC) == 0) {
            de = ((slideHi[c] << 8) | slideLo[c]) + slideSteps[c];
            int s = slideStepsFrac[c] + slideFrac[c];
            slideFrac[c] = s & 0xFF;
            if (s > 0xFF) de++;
            de &= 0xFFFF;
            int d = de >> 8, e = de & 0xFF;
            if (targetHi[c] < d || (targetHi[c] == d && targetLo[c] < e)) { reached(c); return; }
        } else {
            de = ((slideHi[c] << 8) | slideLo[c]) - slideSteps[c];
            int s = slideStepsFrac[c] * 2;
            slideStepsFrac[c] = s & 0xFF;
            if (s > 0xFF) de--;
            de &= 0xFFFF;
            int d = de >> 8, e = de & 0xFF;
            if (d < targetHi[c] || (d == targetHi[c] && e < targetLo[c])) { reached(c); return; }
        }
        slideHi[c] = de >> 8;
        slideLo[c] = de & 0xFF;
        apu.write(c & 3, 3, de & 0xFF);
        apu.reg[c & 3][4] = (apu.reg[c & 3][4] & ~7) | ((de >> 8) & 7);
    }

    private void reached(int c) { flags1[c] &= ~(PITCH_SLIDE_ON | PITCH_SLIDE_DEC); }
}
