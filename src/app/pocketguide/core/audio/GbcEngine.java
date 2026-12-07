package app.pocketguide.core.audio;

/**
 * A port of the Gold/Silver/Crystal sound engine (audio/engine.asm in pret/pokecrystal): eight channels (four music,
 * four sound effects or cries) read the bytes from a {@link GbAsm} in its Gen 2 dialect once per video frame and write
 * the sound registers of {@link GbApu}. Notes, drums (drum kits of noise samples), vibrato, pitch slides, pitch offsets
 * and the cries' pitch and length modifiers work as in the game, quirks included.
 */
public final class GbcEngine {
    // CHANNEL_FLAGS1
    private static final int ON = 1, SUBROUTINE = 2, LOOPING = 4, SFX = 8, NOISE = 16, CRY = 32;
    // CHANNEL_FLAGS2
    private static final int VIBRATO = 1, PITCH_SLIDE = 2, DUTY_LOOP = 4, PITCH_OFFSET = 8;
    // CHANNEL_FLAGS3
    private static final int VIBRATO_DIR = 1, SLIDE_DIR = 2;
    // CHANNEL_NOTE_FLAGS
    private static final int DUTY_OVERRIDE = 1, FREQ_OVERRIDE = 2, PITCH_SWEEP = 4, NOISE_SAMPLING = 8, REST = 16, VIBRATO_OVERRIDE = 32;
    private static final int MAX_VOLUME = 0x77;

    public final GbAsm asm;
    public final GbApu apu;
    private final byte[] mem;
    private final int freqTable, drumkits;

    private final int[] flags1 = new int[8], flags2 = new int[8], flags3 = new int[8], noteFlags = new int[8], addr = new int[8],
        lastAddr = new int[8], condition = new int[8], loopCount = new int[8], tempo = new int[8], durMod = new int[8],
        noteDur = new int[8], noteLen = new int[8], octave = new int[8], transpose = new int[8], freq = new int[8], env = new int[8],
        duty = new int[8], dutyPattern = new int[8], vibDelay = new int[8], vibDelayCount = new int[8], vibExtent = new int[8],
        vibRate = new int[8], slideTarget = new int[8], slideAmount = new int[8], slideFrac = new int[8], field25 = new int[8],
        pitchOffset = new int[8], tracks = new int[8];
    private int volume = MAX_VOLUME, soundOutput, pitchSweep, sfxPriority, noiseAddr, noiseDelay, musicNoiseSet, sfxNoiseSet,
        curDuty, curEnv, curFreq, curNoteDuration, lastVolume;
    private double frameAcc;
    private String music;
    /** The game's stereo option (StereoTracks are the same as MonoTracks; only stereo_panning commands differ). */
    public boolean stereo = true;

    public GbcEngine(GbAsm asm, int rate) {
        if (!asm.gen2) throw new IllegalArgumentException("Gen 2 assembly expected");
        this.asm = asm;
        this.mem = asm.mem;
        this.apu = new GbApu(rate);
        freqTable = asm.addr("FrequencyTable");
        drumkits = asm.addr("Drumkits");
        apu.master = MAX_VOLUME;
    }

    public String music() { return music; }

    public boolean musicPlaying() {
        for (int c = 0; c < 4; c++) if ((flags1[c] & ON) != 0) return true;
        return false;
    }

    public boolean sfxPlaying() {
        for (int c = 4; c < 8; c++) if ((flags1[c] & ON) != 0) return true;
        return false;
    }

    // ------------------------------------------------------------------------------------------------ public API

    /** Starts a song by its header label, e.g. "Music_NewBarkTown". Null or unknown stops the music. */
    public void playMusic(String label) {
        music = label;
        for (int c = 0; c < 4; c++) { flags1[c] = 0; clearChannel(c); }
        noiseAddr = noiseDelay = musicNoiseSet = 0;
        int a = label == null ? -1 : asm.addr(label);
        if (a < 0) return;
        int count = ((mem[a] & 0xFF) >> 6) + 1;
        for (int i = 0; i < count; i++) {
            int c = loadChannel(a + 3 * i);
            startChannel(c);
        }
    }

    /** Plays a cry by its header label ("Cry_Chikorita") with the species' pitch and length (data/pokemon/cries.asm). */
    public void playCry(String label, int pitch, int length) {
        int a = asm.addr(label);
        if (a < 0) return;
        stopSfx();
        int count = ((mem[a] & 0xFF) >> 6) + 1;
        for (int i = 0; i < count; i++) {
            int c = loadChannel(a + 3 * i);
            flags1[c] |= CRY;
            flags2[c] |= PITCH_OFFSET;
            pitchOffset[c] = pitch & 0xFFFF;
            if ((c & 3) < 3) tempo[c] = length & 0xFFFF;
            startChannel(c);
        }
        if (lastVolume == 0) { lastVolume = volume; volume = MAX_VOLUME; }
        sfxPriority = 1;
    }

    /** Plays a sound effect by header label (same channel setup as _PlaySFX). */
    public void playSfx(String label) {
        int a = asm.addr(label);
        if (a < 0) return;
        stopSfx();
        int count = ((mem[a] & 0xFF) >> 6) + 1;
        for (int i = 0; i < count; i++) {
            int c = loadChannel(a + 3 * i);
            flags1[c] |= SFX;
            startChannel(c);
        }
        sfxPriority = 0;
    }

    public void stopSfx() {
        for (int c = 4; c < 8; c++) {
            if ((flags1[c] & ON) == 0) continue;
            flags1[c] &= ~ON;
            clearChannel(c & 3);
            if (c == 4) { pitchSweep = 0; apu.sweepReg = 0; }
            if (c == 7) noiseAddr = 0;
        }
    }

    /** Renders n stereo frames, running the engine at the Game Boy's frame rate. */
    public void render(short[] out, int n) {
        int done = 0;
        double perFrame = apu.rate / GbEngine.FPS;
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

    // ------------------------------------------------------------------------------------------------ channels

    private int b(int a) { return mem[a & 0xFFFF] & 0xFF; }

    private int word(int a) { return b(a) | (b(a + 1) << 8); }

    private int next(int c) { int v = b(addr[c]); addr[c] = (addr[c] + 1) & 0xFFFF; return v; }

    /** LoadChannel + ChannelInit: the header entry names the channel and its start address. */
    private int loadChannel(int entry) {
        int c = b(entry) & 7;
        flags1[c] = flags2[c] = flags3[c] = noteFlags[c] = 0;
        lastAddr[c] = condition[c] = loopCount[c] = durMod[c] = noteDur[c] = octave[c] = transpose[c] = freq[c] = 0;
        env[c] = duty[c] = dutyPattern[c] = vibDelay[c] = vibDelayCount[c] = vibExtent[c] = vibRate[c] = 0;
        slideTarget[c] = slideAmount[c] = slideFrac[c] = field25[c] = pitchOffset[c] = tracks[c] = 0;
        tempo[c] = 0x100;
        noteLen[c] = 1;
        addr[c] = word(entry + 1);
        return c;
    }

    private void startChannel(int c) {
        tracks[c] = 0x11 << (c & 3);   // SetLRTracks: MonoTracks/StereoTracks
        flags1[c] |= ON;
    }

    private void clearChannel(int h) {
        if (h == 0) apu.sweepReg = 0; else apu.write(h, 0, 0);
        apu.write(h, 1, 0);
        apu.write(h, 2, 8);
        apu.write(h, 3, 0);
        apu.write(h, 4, 0x80);
    }

    /** _UpdateSound: one video frame. */
    private void update() {
        soundOutput = 0;
        for (int c = 0; c < 8; c++) {
            if ((flags1[c] & ON) == 0) continue;
            if (noteDur[c] < 2) {
                vibDelayCount[c] = vibDelay[c];
                flags2[c] &= ~PITCH_SLIDE;
                parseMusic(c);
            } else {
                noteDur[c]--;
            }
            applyPitchSlide(c);
            curDuty = duty[c];
            curEnv = env[c];
            curFreq = freq[c];
            trackVibrato(c);
            handleNoise(c);
            if (sfxPriority != 0 && c < 4 && sfxOn()) noteFlags[c] |= REST;
            if (c >= 4 || (flags1[c + 4] & ON) == 0) {
                updateChannel(c);
                soundOutput |= tracks[c];
            }
            noteFlags[c] = 0;
        }
        apu.master = volume;
        apu.term = soundOutput;
        for (int h = 0; h < 4; h++) apu.sfx[h] = (flags1[h + 4] & ON) != 0;
    }

    private boolean sfxOn() {
        for (int c = 4; c < 8; c++) if ((flags1[c] & ON) != 0) return true;
        return false;
    }

    /** UpdateChannels: what this frame writes to the hardware channel. */
    private void updateChannel(int c) {
        int h = c & 3, nf = noteFlags[c];
        switch (h) {
            case 0:
            case 1:
                if (h == 0 && (nf & PITCH_SWEEP) != 0) apu.sweepReg = pitchSweep;
                if ((nf & REST) != 0) { clearChannel(h); return; }
                if ((nf & NOISE_SAMPLING) != 0) {
                    apu.write(h, 1, 0x3F | curDuty);
                    apu.write(h, 2, curEnv);
                    apu.write(h, 3, curFreq & 0xFF);
                    apu.write(h, 4, ((curFreq >> 8) & 0xFF) | 0x80);
                    return;
                }
                if (h == 0 && (nf & FREQ_OVERRIDE) != 0) {
                    apu.write(0, 3, curFreq & 0xFF);
                    apu.write(0, 4, (curFreq >> 8) & 0xFF);
                } else if ((nf & VIBRATO_OVERRIDE) != 0) {
                    apu.write(h, 1, (apu.reg[h][1] & 0x3F) | curDuty);
                    apu.write(h, 3, curFreq & 0xFF);
                    return;
                }
                if ((nf & DUTY_OVERRIDE) != 0) apu.write(h, 1, (apu.reg[h][1] & 0x3F) | curDuty);
                return;
            case 2:
                if ((nf & REST) != 0) { clearChannel(2); return; }
                if ((nf & NOISE_SAMPLING) != 0) {
                    apu.write(2, 1, 0x3F);
                    apu.write(2, 0, 0);
                    int[] shape = asm.waves.get(Math.min(curEnv & 0xF, asm.waves.size() - 1));
                    System.arraycopy(shape, 0, apu.wave, 0, 32);
                    apu.write(2, 2, ((curEnv & 0xF0) << 1) & 0xFF);
                    apu.write(2, 0, 0x80);
                    apu.write(2, 3, curFreq & 0xFF);
                    apu.write(2, 4, ((curFreq >> 8) & 0xFF) | 0x80);
                    return;
                }
                if ((nf & VIBRATO_OVERRIDE) != 0) apu.write(2, 3, curFreq & 0xFF);
                return;
            default:
                if ((nf & REST) != 0) { clearChannel(3); return; }
                if ((nf & NOISE_SAMPLING) != 0) {
                    apu.write(3, 1, 0x3F);
                    apu.write(3, 2, curEnv);
                    apu.write(3, 3, curFreq & 0xFF);
                    apu.write(3, 4, 0x80);
                }
        }
    }

    // ------------------------------------------------------------------------------------------------ parsing

    private void parseMusic(int c) {
        for (int guard = 0; guard < 10000; guard++) {
            int d = next(c);
            if (d == 0xFF && (flags1[c] & SUBROUTINE) == 0) {   // sound_ret at the end of the channel
                boolean sfxBehind = c < 4 && (flags1[c + 4] & ON) != 0;
                if (!sfxBehind) {
                    if ((flags1[c] & CRY) != 0 && c == 4) restoreVolume();
                    if (c == 4) apu.sweepReg = 0;
                }
                flags1[c] &= ~ON;
                noteFlags[c] |= REST;
                return;
            }
            if (d >= 0xD0) { command(c, d); continue; }
            if ((flags1[c] & (SFX | CRY)) != 0) {   // ParseSFXOrCry: square_note / noise_note
                noteFlags[c] |= NOISE_SAMPLING;
                setNoteDuration(c, d);
                env[c] = next(c);
                int lo = next(c);
                freq[c] = (freq[c] & 0xFF00) | lo;
                if ((c & 3) != 3) freq[c] = (next(c) << 8) | lo;
                return;
            }
            if ((flags1[c] & NOISE) != 0) { noiseSample(c, d); return; }
            setNoteDuration(c, d & 0xF);
            int p = d >> 4;
            if (p == 0) { noteFlags[c] |= REST; return; }
            freq[c] = frequency(c, octave[c], p);
            noteFlags[c] |= NOISE_SAMPLING;
            loadNote(c);
            return;
        }
        flags1[c] &= ~ON;   // runaway data
    }

    /** RestoreVolume: a cry has ended on channel 5. */
    private void restoreVolume() {
        pitchOffset[5] = 0;
        pitchOffset[7] = 0;
        volume = lastVolume == 0 ? MAX_VOLUME : lastVolume;
        lastVolume = 0;
        sfxPriority = 0;
    }

    /** GetNoiseSample: a drum note picks a sample of the channel's drum kit. */
    private void noiseSample(int c, int d) {
        if ((c & 3) != 3) return;
        setNoteDuration(c, d & 0xF);
        int set;
        if (c >= 4) set = sfxNoiseSet;
        else {
            if ((flags1[7] & ON) != 0) return;
            set = musicNoiseSet;
        }
        if (drumkits < 0) return;
        int kit = word(drumkits + 2 * set);
        int inst = d >> 4;
        if (inst == 0) return;
        noiseAddr = word(kit + 2 * inst);
        noiseDelay = 0;
    }

    private void handleNoise(int c) {
        if ((flags1[c] & NOISE) == 0) return;
        if (c < 4 && (flags1[7] & ON) != 0 && (flags1[7] & NOISE) != 0) return;
        if (noiseDelay != 0) { noiseDelay--; return; }
        if (noiseAddr == 0) return;
        int a = b(noiseAddr);
        if (a == 0xFF) return;
        noiseDelay = (a & 0xF) + 1;
        curEnv = b(noiseAddr + 1);
        curFreq = b(noiseAddr + 2);
        noiseAddr = (noiseAddr + 3) & 0xFFFF;
        noteFlags[c] |= NOISE_SAMPLING;
    }

    /** SetNoteDuration: length x note length, then x tempo with the carried fraction. */
    private void setNoteDuration(int c, int a) {
        int e = (a + 1) & 0xFF;
        int lo = (noteLen[c] * e) & 0xFF;
        int r = (durMod[c] + lo * tempo[c]) & 0xFFFF;
        durMod[c] = r & 0xFF;
        noteDur[c] = r >> 8;
    }

    /** GetFrequency: the note's frequency in the channel's octave, transposed. */
    private int frequency(int c, int oct, int pitch) {
        int t = transpose[c];
        int a = ((t >> 4) & 0xF) + oct;
        int idx = (t & 0xF) + pitch;
        int v = (short) word(freqTable + 2 * idx);
        while (a < 7) { v >>= 1; a++; }
        return (((v >> 8) & 7) << 8) | (v & 0xFF);
    }

    /** LoadNote: a pitch slide towards the target over the note's duration. */
    private void loadNote(int c) {
        if ((flags2[c] & PITCH_SLIDE) == 0) return;
        int a = noteDur[c] - curNoteDuration;
        curNoteDuration = a < 0 ? 1 : a;
        int fLo = freq[c] & 0xFF, fHi = freq[c] >> 8, tLo = slideTarget[c] & 0xFF, tHi = slideTarget[c] >> 8;
        int e = fLo - tLo, borrow = e < 0 ? 1 : 0;
        e &= 0xFF;
        int d = fHi - borrow - tHi;
        if (d < 0) {   // the target is higher
            flags3[c] |= SLIDE_DIR;
            e = tLo - fLo;
            int br = e < 0 ? 1 : 0;
            e &= 0xFF;
            d = (tHi - ((fHi - br) & 0xFF)) & 0xFF;
        } else {
            flags3[c] &= ~SLIDE_DIR;
            d &= 0xFF;
        }
        int q = 0, len = curNoteDuration;
        for (int guard = 0; guard < 70000; guard++) {
            q++;
            int s = e - len;
            e = s & 0xFF;
            if (s >= 0) continue;
            if (d == 0) break;
            d--;
        }
        slideAmount[c] = q & 0xFF;
        slideFrac[c] = (e + len) & 0xFF;
        field25[c] = 0;
    }

    private void applyPitchSlide(int c) {
        if ((flags2[c] & PITCH_SLIDE) == 0) return;
        int de = freq[c];
        int e, d;
        int tLo = slideTarget[c] & 0xFF, tHi = slideTarget[c] >> 8;
        boolean finished;
        if ((flags3[c] & SLIDE_DIR) != 0) {
            de = (de + slideAmount[c]) & 0xFFFF;
            int s = slideFrac[c] + field25[c];
            field25[c] = s & 0xFF;
            de = (de + (s > 0xFF ? 1 : 0)) & 0xFFFF;
            d = de >> 8;
            e = de & 0xFF;
            finished = tHi < d || (tHi == d && tLo < e);
        } else {
            int s = (de & 0xFF) - slideAmount[c];
            e = s & 0xFF;
            d = ((de >> 8) - (s < 0 ? 1 : 0)) & 0xFF;
            int f = slideFrac[c] * 2;
            slideFrac[c] = f & 0xFF;
            int carry = f > 0xFF ? 1 : 0;
            s = e - carry;
            e = s & 0xFF;
            d = (d - (s < 0 ? 1 : 0)) & 0xFF;
            finished = d < tHi || (d == tHi && e < tLo);
        }
        if (finished) {
            flags2[c] &= ~PITCH_SLIDE;
            flags3[c] &= ~SLIDE_DIR;
            return;
        }
        freq[c] = (d << 8) | e;
        noteFlags[c] |= FREQ_OVERRIDE | DUTY_OVERRIDE;
    }

    /** HandleTrackVibrato: duty cycle patterns, pitch offset, vibrato. */
    private void trackVibrato(int c) {
        if ((flags2[c] & DUTY_LOOP) != 0) {
            int p = dutyPattern[c];
            p = ((p << 2) | (p >> 6)) & 0xFF;
            dutyPattern[c] = p;
            curDuty = p & 0xC0;
            noteFlags[c] |= DUTY_OVERRIDE;
        }
        if ((flags2[c] & PITCH_OFFSET) != 0) curFreq = (curFreq + pitchOffset[c]) & 0xFFFF;
        if ((flags2[c] & VIBRATO) == 0) return;
        if (vibDelayCount[c] != 0) { vibDelayCount[c]--; return; }
        int ext = vibExtent[c];
        if (ext == 0) return;
        if ((vibRate[c] & 0xF) != 0) { vibRate[c]--; return; }
        int r = vibRate[c];
        vibRate[c] = (r | ((r >> 4) | (r << 4))) & 0xFF;
        int e = curFreq & 0xFF, a;
        if ((flags3[c] & VIBRATO_DIR) != 0) {
            flags3[c] &= ~VIBRATO_DIR;
            a = e - (ext & 0xF);
            if (a < 0) a = 0;
        } else {
            flags3[c] |= VIBRATO_DIR;
            a = e + (ext >> 4);
            if (a > 0xFF) a = 0xFF;
        }
        curFreq = (curFreq & 0xFF00) | a;
        noteFlags[c] |= VIBRATO_OVERRIDE;
    }

    // ------------------------------------------------------------------------------------------------ commands

    private void command(int c, int d) {
        if (d < 0xD8) { octave[c] = d & 7; return; }
        switch (d) {
            case 0xD8:   // note_type / drum_speed
                noteLen[c] = next(c);
                if ((c & 3) != 3) env[c] = next(c);
                return;
            case 0xD9: transpose[c] = next(c); return;
            case 0xDA: { int t = (next(c) << 8) | next(c); setTempo(c, t); return; }
            case 0xDB: duty[c] = (rrca2(next(c))) & 0xC0; return;
            case 0xDC: env[c] = next(c); return;
            case 0xDD: pitchSweep = next(c); noteFlags[c] |= PITCH_SWEEP; return;
            case 0xDE: {
                int p = rrca2(next(c));
                dutyPattern[c] = p;
                duty[c] = p & 0xC0;
                flags2[c] |= DUTY_LOOP;
                return;
            }
            case 0xDF: flags1[c] ^= SFX; return;
            case 0xE0: {   // pitch_slide: the target note, reached over the next note
                curNoteDuration = next(c);
                int p = next(c);
                slideTarget[c] = frequency(c, p >> 4, p & 0xF);
                flags2[c] |= PITCH_SLIDE;
                return;
            }
            case 0xE1: {   // vibrato
                flags2[c] |= VIBRATO;
                flags3[c] &= ~VIBRATO_DIR;
                vibDelay[c] = vibDelayCount[c] = next(c);
                int p = next(c), hi = p >> 4;
                int half = hi >> 1, up = half + (hi & 1);
                vibExtent[c] = ((up << 4) | half) & 0xFF;
                vibRate[c] = ((p & 0xF) << 4) | (p & 0xF);
                return;
            }
            case 0xE2: next(c); return;
            case 0xE3: case 0xF0:   // toggle_noise (music) / sfx_toggle_noise
                if ((flags1[c] & NOISE) != 0) { flags1[c] &= ~NOISE; return; }
                flags1[c] |= NOISE;
                if (d == 0xE3) musicNoiseSet = next(c); else sfxNoiseSet = next(c);
                return;
            case 0xE4: tracks[c] = (0x11 << (c & 3)) & next(c); return;   // force_stereo_panning: SetLRTracks, then the mask
            case 0xE5: volume = next(c); return;
            case 0xE6: {
                flags2[c] |= PITCH_OFFSET;
                int hi = next(c), lo = next(c);
                pitchOffset[c] = (hi << 8) | lo;
                return;
            }
            case 0xE7: case 0xE8: next(c); return;
            case 0xE9: {
                int v = next(c);
                setTempo(c, (tempo[c] + (byte) v) & 0xFFFF);
                return;
            }
            case 0xEA: { int a = next(c) | (next(c) << 8); int h = word(a); loadChannelAt(h); return; }
            case 0xEB: next(c); next(c); return;   // new_song: unused
            case 0xEC: sfxPriority = 1; return;
            case 0xED: sfxPriority = 0; return;
            case 0xEE: next(c); next(c); return;
            case 0xEF: {   // stereo_panning: only with the stereo option
                int p = next(c);
                if (stereo) tracks[c] = (0x11 << (c & 3)) & p;
                return;
            }
            case 0xFA: condition[c] = next(c); return;
            case 0xFB: {
                int cond = next(c);
                if (cond == condition[c]) addr[c] = next(c) | (next(c) << 8);
                else addr[c] = (addr[c] + 2) & 0xFFFF;
                return;
            }
            case 0xFC: addr[c] = next(c) | (next(c) << 8); return;
            case 0xFD: {   // sound_loop
                int count = next(c);
                if ((flags1[c] & LOOPING) == 0) {
                    if (count == 0) { addr[c] = next(c) | (next(c) << 8); return; }
                    flags1[c] |= LOOPING;
                    loopCount[c] = count - 1;
                }
                if (loopCount[c] == 0) {
                    flags1[c] &= ~LOOPING;
                    addr[c] = (addr[c] + 2) & 0xFFFF;
                    return;
                }
                loopCount[c]--;
                addr[c] = next(c) | (next(c) << 8);
                return;
            }
            case 0xFE: {   // sound_call
                int a = next(c) | (next(c) << 8);
                lastAddr[c] = addr[c];
                addr[c] = a;
                flags1[c] |= SUBROUTINE;
                return;
            }
            case 0xFF:   // sound_ret inside a subroutine
                flags1[c] &= ~SUBROUTINE;
                addr[c] = lastAddr[c];
                return;
            default:   // music0xf1 .. 0xf9: nothing
        }
    }

    private void loadChannelAt(int entry) {
        int c = loadChannel(entry);
        startChannel(c);
    }

    private static int rrca2(int v) { return ((v >> 2) | (v << 6)) & 0xFF; }

    /** SetGlobalTempo: all music channels or all effect channels take the tempo and drop their fraction. */
    private void setTempo(int c, int t) {
        int from = c < 4 ? 0 : 4;
        for (int i = from; i < from + 4; i++) { tempo[i] = t; durMod[i] = 0; }
    }
}
