package io.github.maltenn.skyblockultimate.core.sound;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;

/**
 * Turns a short MP3 clip into samples. A Java version of the Layer III part of minimp3
 * (github.com/lieff/minimp3, public domain, CC0 1.0). Neither Java nor Minecraft can read MP3.
 */
public final class Mp3 {
    /** Signed 16-bit little-endian samples, left and right in turn. */
    public record Pcm(int rate, int channels, byte[] samples) {}

    private static final int HEADER = 4;
    private static final int GRANULE = 576;
    private static final int SHORT_BLOCKS = 2;
    private static final int STOP_BLOCK = 3;
    private static final int RESERVOIR = 511;
    /** What a decoder adds before the first sample, on top of the encoder's own delay. */
    private static final int DECODER_DELAY = 529;
    private static final int[] BITRATES_1 = {0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320};
    private static final int[] BITRATES_2 = {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160};
    private static final int[] RATES = {44100, 48000, 32000};
    private static final int[] SCALE_BITS = {0, 1, 2, 3, 12, 5, 6, 7, 9, 10, 11, 13, 14, 15, 18, 19};
    private static final int[] SCALE_MODS = {5, 5, 4, 4, 5, 5, 4, 1, 4, 3, 1, 1, 5, 6, 6, 1, 4, 4, 4, 1, 4, 3, 1, 1};
    private static final int[] PREAMP = {1, 1, 1, 1, 2, 2, 3, 3, 3, 2};
    private static final float[] QUARTERS = {9.31322575e-10f, 7.83145814e-10f, 6.58544508e-10f, 5.53767716e-10f};
    private static final float[] PAN = {0, 1, 0.21132487f, 0.78867513f, 0.36602540f, 0.63397460f, 0.5f, 0.5f,
            0.63397460f, 0.36602540f, 0.78867513f, 0.21132487f, 1, 0};
    private static final float[] TWIDDLE_3 = {0.79335334f, 0.92387953f, 0.99144486f, 0.60876143f, 0.38268343f, 0.13052619f};
    /** x to the 4/3: first 0 to -15, then 0 to 128. */
    private static final float[] POWERS = new float[16 + 129];

    static {
        for (int i = 0; i < 16; i++) POWERS[i] = (float) -Math.pow(i, 4.0 / 3);
        for (int i = 0; i <= 128; i++) POWERS[16 + i] = (float) Math.pow(i, 4.0 / 3);
    }

    /** One channel's half of a frame, as its side information describes it. */
    private static final class Part {
        int length;
        int bigValues;
        int gain;
        int scaleCompress;
        int[] bands;
        int longBands;
        int shortBands;
        int blockType;
        boolean mixed;
        final int[] table = new int[3];
        final int[] regions = new int[3];
        final int[] subGain = new int[3];
        boolean preamp;
        int scaleShift;
        boolean quadsB;
        int reuse;
    }

    private static final class Bits {
        byte[] data;
        int pos;
        int limit;

        Bits on(byte[] bytes, int from, int to) {
            data = bytes;
            pos = from * 8;
            limit = to * 8;
            return this;
        }

        /** Zero past the end, so a cut clip reads as silence. */
        int get(int count) {
            int out = 0;
            if (pos + count > limit) {
                pos += count;
                return 0;
            }
            for (int left = count; left > 0; ) {
                int take = Math.min(8 - (pos & 7), left);
                int part = (data[pos >> 3] & 0xFF) >> 8 - (pos & 7) - take & (1 << take) - 1;
                out = out << take | part;
                pos += take;
                left -= take;
            }
            return out;
        }
    }

    private final byte[] mp3;
    private final int limit;
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final Bits bits = new Bits();
    private final Bits body = new Bits();
    private final Part[] parts = new Part[4];
    private final float[][] overlap = new float[2][9 * 32];
    private final float[] history = new float[15 * 64];
    private final byte[] reservoir = new byte[RESERVOIR];
    private int reserved;
    private final byte[] main = new byte[RESERVOIR + 2 * 2304];
    private final float[] spectrum = new float[2 * GRANULE];
    private final float[] work = new float[33 * 64];
    private final float[] scales = new float[40];
    private final int[][] positions = new int[2][40];
    private final short[] pcm = new short[2 * GRANULE];

    // The header of the frame being read.
    private int head1;
    private int head2;
    private int head3;

    private Mp3(byte[] mp3, int limit) {
        this.mp3 = mp3;
        this.limit = limit;
        Arrays.setAll(parts, i -> new Part());
    }

    /** @param limit the most bytes of samples to return, a longer clip is refused */
    public static Pcm decode(byte[] mp3, int limit) throws IOException {
        try {
            return new Mp3(mp3, limit).run();
        } catch (IndexOutOfBoundsException damaged) {
            throw new IOException("Damaged MP3", damaged);
        }
    }

    private Pcm run() throws IOException {
        int at = afterTag();
        int rate = 0;
        int channels = 0;
        int skip = 0;
        int end = 0;
        while (true) {
            at = next(at);
            if (at < 0) break;
            boolean first = rate == 0;
            int size = size(at);
            read(at);
            if (first) {
                rate = rate();
                channels = channels();
                int[] trim = trim(at, size);
                if (trim != null) {
                    // This frame only describes the rest.
                    skip = trim[0];
                    end = trim[1];
                    at += size;
                    continue;
                }
            }
            if (rate == rate() && channels == channels()) frame(at, size);
            if (out.size() > limit) throw new IOException("Clip too long");
            at += size;
        }
        byte[] samples = out.toByteArray();
        if (samples.length == 0) throw new IOException("No MP3 sound");
        int from = Math.min(samples.length, skip * channels * 2);
        int to = Math.max(from, samples.length - end * channels * 2);
        return new Pcm(rate, channels, Arrays.copyOfRange(samples, from, to));
    }

    private int afterTag() {
        if (mp3.length < 10 || mp3[0] != 'I' || mp3[1] != 'D' || mp3[2] != '3') return 0;
        int size = (mp3[6] & 0x7F) << 21 | (mp3[7] & 0x7F) << 14 | (mp3[8] & 0x7F) << 7 | mp3[9] & 0x7F;
        return 10 + size + ((mp3[5] & 0x10) != 0 ? 10 : 0);
    }

    // Headers.

    private boolean valid(int at) {
        int b1 = mp3[at + 1] & 0xFF;
        int b2 = mp3[at + 2] & 0xFF;
        return (mp3[at] & 0xFF) == 0xFF && ((b1 & 0xF0) == 0xF0 || (b1 & 0xFE) == 0xE2) && (b1 & 6) == 2
                && b2 >> 4 != 15 && b2 >> 4 != 0 && (b2 >> 2 & 3) != 3;
    }

    private boolean same(int one, int two) {
        return valid(two) && ((mp3[one + 1] ^ mp3[two + 1]) & 0xFE) == 0 && ((mp3[one + 2] ^ mp3[two + 2]) & 0x0C) == 0;
    }

    /** Where the next whole frame starts, or -1. Something that only looks like one has no other after it. */
    private int next(int from) {
        for (int at = from; at + HEADER <= mp3.length; at++) {
            if (!valid(at)) continue;
            int after = at + size(at);
            if (after > mp3.length) continue;
            if (after + HEADER > mp3.length || same(at, after) || after + 2 < mp3.length && mp3[after] == 'T' && mp3[after + 1] == 'A'
                    || mp3[after] == 0 && mp3[after + 1] == 0) return at;
        }
        return -1;
    }

    private int size(int at) {
        boolean one = (mp3[at + 1] & 8) != 0;
        int b2 = mp3[at + 2] & 0xFF;
        int rate = rate(mp3[at + 1], b2);
        return (one ? 1152 : 576) * (one ? BITRATES_1 : BITRATES_2)[b2 >> 4] * 125 / rate + (b2 >> 1 & 1);
    }

    private static int rate(int b1, int b2) {
        return RATES[b2 >> 2 & 3] >> ((b1 & 8) != 0 ? 0 : 1) >> ((b1 & 0x10) != 0 ? 0 : 1);
    }

    private void read(int at) {
        head1 = mp3[at + 1] & 0xFF;
        head2 = mp3[at + 2] & 0xFF;
        head3 = mp3[at + 3] & 0xFF;
    }

    private int rate() {
        return rate(head1, head2);
    }

    private boolean mpeg1() {
        return (head1 & 8) != 0;
    }

    private int channels() {
        return (head3 & 0xC0) == 0xC0 ? 1 : 2;
    }

    private boolean midSide() {
        return (head3 & 0xE0) == 0x60;
    }

    private boolean intensity() {
        return (head3 & 0x10) != 0;
    }

    /** How many samples to drop at both ends, when the first frame only describes the clip. Or null. */
    private int[] trim(int at, int size) {
        int side = mpeg1() ? channels() == 1 ? 17 : 32 : channels() == 1 ? 9 : 17;
        int tag = at + HEADER + side;
        int end = at + size;
        if (tag + 8 > end || !text(tag, "Xing") && !text(tag, "Info")) return null;
        int flags = mp3[tag + 7];
        int lame = tag + 8 + ((flags & 1) != 0 ? 4 : 0) + ((flags & 2) != 0 ? 4 : 0) + ((flags & 4) != 0 ? 100 : 0)
                + ((flags & 8) != 0 ? 4 : 0);
        if (lame + 24 > end || mp3[lame] == 0) return new int[] {0, 0};
        int delays = (mp3[lame + 21] & 0xFF) << 16 | (mp3[lame + 22] & 0xFF) << 8 | mp3[lame + 23] & 0xFF;
        return new int[] {(delays >> 12) + DECODER_DELAY, Math.max(0, (delays & 0xFFF) - DECODER_DELAY)};
    }

    private boolean text(int at, String text) {
        for (int i = 0; i < text.length(); i++) if (mp3[at + i] != text.charAt(i)) return false;
        return true;
    }

    // Frames.

    private void frame(int at, int size) {
        int channels = channels();
        int granules = mpeg1() ? 2 : 1;
        bits.on(mp3, at + HEADER, at + size);
        if ((head1 & 1) == 0) bits.get(16);
        int back = side();
        if (back < 0 || bits.pos > bits.limit) {
            reserved = 0;
            return;
        }
        int have = Math.min(reserved, back);
        int from = bits.pos / 8;
        int own = bits.limit / 8 - from;
        System.arraycopy(reservoir, reserved - have, main, 0, have);
        System.arraycopy(mp3, from, main, have, own);
        body.on(main, 0, have + own);
        for (int granule = 0; granule < granules; granule++) {
            Arrays.fill(spectrum, 0);
            // A frame that needs bytes of one we never had stays silent.
            if (have == back) granule(granule * channels, channels);
            synth(channels);
            for (int i = 0; i < GRANULE * channels; i++) {
                out.write(pcm[i]);
                out.write(pcm[i] >> 8);
            }
        }
        int pos = have == back ? (body.pos + 7) / 8 : 0;
        int remains = Math.min(RESERVOIR, body.limit / 8 - pos);
        reserved = Math.max(0, remains);
        System.arraycopy(main, body.limit / 8 - reserved, reservoir, 0, reserved);
    }

    /** Reads the side information. How far back the sound data starts, or -1 when it is damaged. */
    private int side() {
        int channels = channels();
        int count = channels;
        int same = 0;
        int back;
        int rate = (head2 >> 2 & 3) + ((head1 >> 3 & 1) + (head1 >> 4 & 1)) * 3;
        if (rate != 0) rate--;
        if (mpeg1()) {
            count *= 2;
            back = bits.get(9);
            same = bits.get(7 + count);
        } else {
            back = bits.get(8 + count) >> count;
        }
        int sum = 0;
        for (int i = 0; i < count; i++) {
            Part part = parts[i];
            if (channels == 1) same <<= 4;
            part.length = bits.get(12);
            sum += part.length;
            part.bigValues = bits.get(9);
            if (part.bigValues > 288) return -1;
            part.gain = bits.get(8);
            part.scaleCompress = bits.get(mpeg1() ? 4 : 9);
            part.bands = Mp3Tables.BANDS_LONG[rate];
            part.longBands = 22;
            part.shortBands = 0;
            part.blockType = 0;
            part.mixed = false;
            int tables;
            if (bits.get(1) != 0) {
                part.blockType = bits.get(2);
                if (part.blockType == 0) return -1;
                part.mixed = bits.get(1) != 0;
                part.regions[0] = 7;
                part.regions[1] = 255;
                if (part.blockType == SHORT_BLOCKS) {
                    same &= 0x0F0F;
                    if (part.mixed) {
                        part.bands = Mp3Tables.BANDS_MIXED[rate];
                        part.longBands = mpeg1() ? 8 : 6;
                        part.shortBands = 30;
                    } else {
                        part.regions[0] = 8;
                        part.bands = Mp3Tables.BANDS_SHORT[rate];
                        part.longBands = 0;
                        part.shortBands = 39;
                    }
                }
                tables = bits.get(10) << 5;
                for (int g = 0; g < 3; g++) part.subGain[g] = bits.get(3);
            } else {
                tables = bits.get(15);
                part.regions[0] = bits.get(4);
                part.regions[1] = bits.get(3);
                part.regions[2] = 255;
            }
            part.table[0] = tables >> 10;
            part.table[1] = tables >> 5 & 31;
            part.table[2] = tables & 31;
            part.preamp = mpeg1() ? bits.get(1) != 0 : part.scaleCompress >= 500;
            part.scaleShift = bits.get(1) + 1;
            part.quadsB = bits.get(1) != 0;
            part.reuse = same >> 12 & 15;
            same <<= 4;
        }
        return sum + bits.pos > bits.limit + back * 8 ? -1 : back;
    }

    private void granule(int firstPart, int channels) {
        for (int ch = 0; ch < channels; ch++) {
            Part part = parts[firstPart + ch];
            int end = body.pos + part.length;
            scales(part, ch);
            values(ch * GRANULE, part, end);
        }
        if (intensity() && channels == 2) {
            intensity(parts[firstPart], parts[firstPart + 1].scaleCompress & 1);
        } else if (midSide()) {
            midSide(0, GRANULE);
        }
        for (int ch = 0; ch < channels; ch++) {
            Part part = parts[firstPart + ch];
            int at = ch * GRANULE;
            int longs = part.mixed ? mpeg1() || (head1 & 0x10) != 0 || (head2 >> 2 & 3) != 2 ? 2 : 4 : 0;
            int seams = 31;
            if (part.shortBands != 0) {
                seams = longs - 1;
                reorder(at + longs * 18, part);
            }
            alias(at, seams);
            float[] over = overlap[ch];
            if (longs > 0) longBlocks(at, over, 0, Mp3Tables.MDCT_WINDOW[0], longs);
            if (part.blockType == SHORT_BLOCKS) {
                shortBlocks(at, over, longs);
            } else {
                longBlocks(at, over, longs, Mp3Tables.MDCT_WINDOW[part.blockType == STOP_BLOCK ? 1 : 0], 32);
            }
            for (int band = 1; band < 32; band += 2) {
                for (int i = 1; i < 18; i += 2) spectrum[at + band * 18 + i] = -spectrum[at + band * 18 + i];
            }
        }
    }

    // How loud each band is.

    private static float quarters(float value, int exponent) {
        int left = exponent;
        float out = value;
        do {
            int now = Math.min(120, left);
            out *= QUARTERS[now & 3] * (1 << 30 >> (now >> 2));
            left -= now;
        } while (left > 0);
        return out;
    }

    private void scales(Part part, int ch) {
        int[] partition = Mp3Tables.PARTITIONS[(part.shortBands != 0 ? 1 : 0) + (part.longBands == 0 ? 1 : 0)];
        int[] size = new int[4];
        int start = 0;
        boolean old = !mpeg1();
        if (!old) {
            int both = SCALE_BITS[part.scaleCompress];
            size[0] = size[1] = both >> 2;
            size[2] = size[3] = both & 3;
        } else {
            int second = intensity() && ch == 1 ? 1 : 0;
            int left = part.scaleCompress >> second;
            for (start = second * 12; left >= 0; start += 4) {
                int product = 1;
                for (int i = 3; i >= 0; i--) {
                    size[i] = left / product % SCALE_MODS[start + i];
                    product *= SCALE_MODS[start + i];
                }
                left -= product;
            }
        }
        int[] raw = new int[40];
        int[] position = positions[ch];
        int at = 0;
        for (int i = 0; i < 4 && partition[start + i] != 0; i++) {
            int count = partition[start + i];
            boolean kept = !old && (part.reuse >> 3 - i & 1) != 0;
            int most = old ? (1 << size[i]) - 1 : -1;
            for (int k = at; k < at + count; k++) {
                if (kept) {
                    raw[k] = position[k];
                } else {
                    int read = size[i] == 0 ? 0 : body.get(size[i]);
                    raw[k] = read;
                    position[k] = size[i] != 0 && read == most ? 255 : read;
                }
            }
            at += count;
        }
        raw[at] = raw[at + 1 < 40 ? at + 1 : at] = raw[at + 2 < 40 ? at + 2 : at] = 0;
        if (part.shortBands != 0) {
            for (int i = 0; i < part.shortBands; i++) raw[part.longBands + i] += part.subGain[i % 3] << 3 - part.scaleShift;
        } else if (part.preamp) {
            for (int i = 0; i < 10; i++) raw[11 + i] += PREAMP[i];
        }
        float gain = quarters(1 << 11, 44 - (part.gain - 214 - (midSide() ? 2 : 0)));
        for (int i = 0; i < part.longBands + part.shortBands; i++) scales[i] = quarters(gain, raw[i] << part.scaleShift);
    }

    // The coded values themselves. The bit window is a copy, because these are the most read bits of all.

    private int window;
    private int spare;
    private int source;

    private void fill() {
        while (spare >= 0 && source < body.limit / 8) {
            window |= (main[source++] & 0xFF) << spare;
            spare -= 8;
        }
    }

    private int peek(int count) {
        return window >>> 32 - count;
    }

    private void drop(int count) {
        window <<= count;
        spare += count;
    }

    private int position() {
        return source * 8 - 24 + spare;
    }

    private void values(int to, Part part, int end) {
        source = body.pos / 8;
        window = 0;
        for (int i = 0; i < 4; i++) window = window << 8 | (source + i < body.limit / 8 ? main[source + i] & 0xFF : 0);
        source += 4;
        window <<= body.pos & 7;
        spare = (body.pos & 7) - 8;

        int left = part.bigValues;
        int band = 0;
        int dst = to;
        float scale = 0;
        for (int region = 0; left > 0 && position() <= end; region++) {
            int table = part.table[region];
            int start = Mp3Tables.HUFFMAN_START[table];
            int extra = Mp3Tables.LINBITS[table];
            int bands = part.regions[region];
            int pairs;
            do {
                pairs = part.bands[band] / 2;
                scale = scales[band++];
                for (int n = Math.min(left, pairs); n > 0 && position() <= end; n--) {
                    int width = 5;
                    int leaf = Mp3Tables.HUFFMAN[start + peek(width)];
                    while (leaf < 0) {
                        drop(width);
                        width = leaf & 7;
                        leaf = Mp3Tables.HUFFMAN[start + peek(width) - (leaf >> 3)];
                    }
                    drop(leaf >> 8);
                    for (int j = 0; j < 2; j++, leaf >>= 4) {
                        int value = leaf & 15;
                        if (value == 15 && extra != 0) {
                            value += peek(extra);
                            drop(extra);
                            fill();
                            spectrum[dst++] = scale * power(value) * (window < 0 ? -1 : 1);
                        } else {
                            spectrum[dst++] = POWERS[16 + value - 16 * (window >>> 31)] * scale;
                        }
                        if (value != 0) drop(1);
                    }
                    fill();
                }
                left -= pairs;
            } while (left > 0 && --bands >= 0);
        }
        int pairs = 1 - left;
        int[] codes = part.quadsB ? Mp3Tables.QUADS_B : Mp3Tables.QUADS_A;
        for (; ; dst += 4) {
            int leaf = codes[peek(4)];
            if ((leaf & 8) == 0) leaf = codes[(leaf >> 3) + (window << 4 >>> 32 - (leaf & 3))];
            drop(leaf & 7);
            if (position() > end) break;
            boolean done = false;
            for (int s = 0; s < 4; s++) {
                if ((s & 1) == 0 && --pairs == 0) {
                    pairs = part.bands[band] / 2;
                    if (pairs == 0) {
                        done = true;
                        break;
                    }
                    scale = scales[band++];
                }
                if ((leaf & 128 >> s) != 0) {
                    spectrum[dst + s] = window < 0 ? -scale : scale;
                    drop(1);
                }
            }
            if (done) break;
            fill();
        }
        body.pos = end;
    }

    private static float power(int value) {
        if (value < 129) return POWERS[16 + value];
        int factor = 256;
        int x = value;
        if (x < 1024) {
            factor = 16;
            x <<= 3;
        }
        int sign = 2 * x & 64;
        float rest = (float) ((x & 63) - sign) / ((x & ~63) + sign);
        return POWERS[16 + (x + sign >> 6)] * (1f + rest * (4f / 3 + rest * (2f / 9))) * factor;
    }

    // Two channels that share what they have in common.

    private void midSide(int at, int count) {
        for (int i = at; i < at + count; i++) {
            float a = spectrum[i];
            float b = spectrum[i + GRANULE];
            spectrum[i] = a + b;
            spectrum[i + GRANULE] = a - b;
        }
    }

    private void intensity(Part part, int shift) {
        int bands = part.longBands + part.shortBands;
        int[] position = positions[1];
        int[] top = {-1, -1, -1};
        int at = GRANULE;
        for (int i = 0; i < bands; at += part.bands[i++]) {
            for (int k = 0; k < part.bands[i]; k++) if (spectrum[at + k] != 0) top[i % 3] = i;
        }
        if (part.longBands != 0) Arrays.fill(top, Math.max(Math.max(top[0], top[1]), top[2]));
        int blocks = part.shortBands != 0 ? 3 : 1;
        for (int i = 0; i < blocks; i++) {
            int last = bands - blocks + i;
            int before = last - blocks;
            position[last] = top[i] >= before ? mpeg1() ? 3 : 0 : position[before];
        }
        boolean midSide = (head3 & 0x20) != 0;
        at = 0;
        for (int i = 0; part.bands[i] != 0; at += part.bands[i++]) {
            int pan = position[i];
            if (i > top[i % 3] && pan < (mpeg1() ? 7 : 64)) {
                float left;
                float right;
                if (mpeg1()) {
                    left = PAN[2 * pan];
                    right = PAN[2 * pan + 1];
                } else {
                    float less = quarters(1, pan + 1 >> 1 << shift);
                    left = (pan & 1) != 0 ? less : 1;
                    right = (pan & 1) != 0 ? 1 : less;
                }
                float level = midSide ? 1.41421356f : 1;
                for (int k = at; k < at + part.bands[i]; k++) {
                    spectrum[k + GRANULE] = spectrum[k] * right * level;
                    spectrum[k] = spectrum[k] * left * level;
                }
            } else if (midSide) {
                midSide(at, part.bands[i]);
            }
        }
    }

    // From frequencies to samples.

    private void reorder(int at, Part part) {
        int src = at;
        int to = 0;
        int length;
        for (int band = part.longBands; (length = part.bands[band]) != 0; band += 3, src += 2 * length) {
            for (int i = 0; i < length; i++, src++) {
                work[to++] = spectrum[src];
                work[to++] = spectrum[src + length];
                work[to++] = spectrum[src + 2 * length];
            }
        }
        System.arraycopy(work, 0, spectrum, at, to);
    }

    private void alias(int from, int seams) {
        for (int at = from; at < from + seams * 18; at += 18) {
            for (int i = 0; i < 8; i++) {
                float up = spectrum[at + 18 + i];
                float down = spectrum[at + 17 - i];
                spectrum[at + 18 + i] = up * Mp3Tables.ALIAS[0][i] - down * Mp3Tables.ALIAS[1][i];
                spectrum[at + 17 - i] = up * Mp3Tables.ALIAS[1][i] + down * Mp3Tables.ALIAS[0][i];
            }
        }
    }

    private static void dct9(float[] y) {
        float t0 = y[0] + y[6] * 0.5f;
        float s0 = y[0] - y[6];
        float t4 = (y[4] + y[2]) * 0.93969262f;
        float t2 = (y[8] + y[2]) * 0.76604444f;
        float s6 = (y[4] - y[8]) * 0.17364818f;
        float s4 = y[4] + y[8] - y[2];
        float s2 = s0 - s4 * 0.5f;
        final float middle = s4 + s0;
        float s8 = t0 - t2 + s6;
        s0 = t0 - t4 + t2;
        s4 = t0 + t4 - s6;
        float s3 = y[3] * 0.86602540f;
        t0 = (y[5] + y[1]) * 0.98480775f;
        t4 = (y[5] - y[7]) * 0.34202014f;
        t2 = (y[1] + y[7]) * 0.64278761f;
        float s1 = (y[1] - y[5] - y[7]) * 0.86602540f;
        float s5 = t0 - s3 - t2;
        float s7 = t4 - s3 - t0;
        s3 = t4 + s3 - t2;
        y[0] = s4 - s7;
        y[1] = s2 + s1;
        y[2] = s0 - s3;
        y[3] = s8 + s5;
        y[4] = middle;
        y[5] = s8 - s5;
        y[6] = s0 + s3;
        y[7] = s2 - s1;
        y[8] = s4 + s7;
    }

    private final float[] cosines = new float[9];
    private final float[] sines = new float[9];

    private void longBlocks(int channel, float[] over, int from, float[] shape, int to) {
        float[] twiddle = Mp3Tables.TWIDDLE_9;
        for (int band = from; band < to; band++) {
            int at = channel + band * 18;
            cosines[0] = -spectrum[at];
            sines[0] = spectrum[at + 17];
            for (int i = 0; i < 4; i++) {
                sines[8 - 2 * i] = spectrum[at + 4 * i + 1] - spectrum[at + 4 * i + 2];
                cosines[1 + 2 * i] = spectrum[at + 4 * i + 1] + spectrum[at + 4 * i + 2];
                sines[7 - 2 * i] = spectrum[at + 4 * i + 4] - spectrum[at + 4 * i + 3];
                cosines[2 + 2 * i] = -(spectrum[at + 4 * i + 3] + spectrum[at + 4 * i + 4]);
            }
            dct9(cosines);
            dct9(sines);
            for (int i = 1; i < 9; i += 2) sines[i] = -sines[i];
            for (int i = 0; i < 9; i++) {
                float before = over[band * 9 + i];
                float sum = cosines[i] * twiddle[9 + i] + sines[i] * twiddle[i];
                over[band * 9 + i] = cosines[i] * twiddle[i] - sines[i] * twiddle[9 + i];
                spectrum[at + i] = before * shape[i] - sum * shape[9 + i];
                spectrum[at + 17 - i] = before * shape[9 + i] + sum * shape[i];
            }
        }
    }

    private static void dct3(float x0, float x1, float x2, float[] to) {
        float side = x1 * 0.86602540f;
        float base = x0 - x2 * 0.5f;
        to[1] = x0 + x2;
        to[0] = base + side;
        to[2] = base - side;
    }

    private void block12(float[] x, int at, float[] dst, int to, float[] over, int o) {
        dct3(-x[at], x[at + 6] + x[at + 3], x[at + 12] + x[at + 9], cosines);
        dct3(x[at + 15], x[at + 12] - x[at + 9], x[at + 6] - x[at + 3], sines);
        sines[1] = -sines[1];
        for (int i = 0; i < 3; i++) {
            float before = over[o + i];
            float sum = cosines[i] * TWIDDLE_3[3 + i] + sines[i] * TWIDDLE_3[i];
            over[o + i] = cosines[i] * TWIDDLE_3[i] - sines[i] * TWIDDLE_3[3 + i];
            dst[to + i] = before * TWIDDLE_3[2 - i] - sum * TWIDDLE_3[5 - i];
            dst[to + 5 - i] = before * TWIDDLE_3[5 - i] + sum * TWIDDLE_3[2 - i];
        }
    }

    private void shortBlocks(int channel, float[] over, int from) {
        float[] copy = new float[18];
        for (int band = from; band < 32; band++) {
            int at = channel + band * 18;
            int o = band * 9;
            System.arraycopy(spectrum, at, copy, 0, 18);
            System.arraycopy(over, o, spectrum, at, 6);
            block12(copy, 0, spectrum, at + 6, over, o + 6);
            block12(copy, 1, spectrum, at + 12, over, o + 6);
            block12(copy, 2, over, o, over, o + 6);
        }
    }

    private void dct32(int channel) {
        float[] t = new float[32];
        for (int k = channel; k < channel + 18; k++) {
            for (int i = 0; i < 8; i++) {
                float x0 = spectrum[k + i * 18];
                float x1 = spectrum[k + (15 - i) * 18];
                float x2 = spectrum[k + (16 + i) * 18];
                float x3 = spectrum[k + (31 - i) * 18];
                float t0 = x0 + x3;
                float t1 = x1 + x2;
                float t2 = (x1 - x2) * Mp3Tables.SECANTS[3 * i];
                float t3 = (x0 - x3) * Mp3Tables.SECANTS[3 * i + 1];
                t[i] = t0 + t1;
                t[8 + i] = (t0 - t1) * Mp3Tables.SECANTS[3 * i + 2];
                t[16 + i] = t3 + t2;
                t[24 + i] = (t3 - t2) * Mp3Tables.SECANTS[3 * i + 2];
            }
            for (int x = 0; x < 32; x += 8) dct8(t, x);
            for (int i = 0; i < 8; i++) {
                float more = i < 7 ? t[24 + i + 1] : 0;
                spectrum[k + 4 * i * 18] = t[i];
                spectrum[k + (4 * i + 1) * 18] = t[16 + i] + t[24 + i] + more;
                spectrum[k + (4 * i + 2) * 18] = t[8 + i] + (i < 7 ? t[8 + i + 1] : 0);
                spectrum[k + (4 * i + 3) * 18] = i < 7 ? t[16 + i + 1] + t[24 + i] + more : t[24 + i];
            }
        }
    }

    private static void dct8(float[] x, int at) {
        float a = x[at] + x[at + 7];
        float b = x[at + 1] + x[at + 6];
        float c = x[at + 2] + x[at + 5];
        float d = x[at + 3] + x[at + 4];
        float e = x[at + 3] - x[at + 4];
        float f = x[at + 2] - x[at + 5];
        float g = x[at + 1] - x[at + 6];
        float h = x[at] - x[at + 7];
        float ad = a + d;
        float bc = b + c;
        float x4 = a - d;
        float x3 = (b - c + x4) * 0.70710677f;
        float x5 = e + f;
        float x6 = (f + g) * 0.70710677f;
        float x7 = g + h;
        x5 -= x7 * 0.198912367f;
        x7 += x5 * 0.382683432f;
        x5 -= x7 * 0.198912367f;
        float low = h - x6;
        float high = h + x6;
        x[at] = ad + bc;
        x[at + 1] = (high + x7) * 0.50979561f;
        x[at + 2] = (x4 + x3) * 0.54119611f;
        x[at + 3] = (low - x5) * 0.60134488f;
        x[at + 4] = (ad - bc) * 0.70710677f;
        x[at + 5] = (low + x5) * 0.89997619f;
        x[at + 6] = (x4 - x3) * 1.30656302f;
        x[at + 7] = (high - x7) * 2.56291556f;
    }

    private void synth(int channels) {
        for (int ch = 0; ch < channels; ch++) dct32(ch * GRANULE);
        System.arraycopy(history, 0, work, 0, history.length);
        for (int i = 0; i < 18; i += 2) synth(i, channels, 32 * channels * i, i * 64);
        System.arraycopy(work, 18 * 64, history, 0, history.length);
    }

    private static short clip(float sample) {
        return (short) Math.clamp(Math.round(sample), Short.MIN_VALUE, Short.MAX_VALUE);
    }

    private void pair(int to, int channels, int z) {
        float[] w = work;
        pcm[to] = clip((w[z + 14 * 64] - w[z]) * 29 + (w[z + 64] + w[z + 13 * 64]) * 213
                + (w[z + 12 * 64] - w[z + 2 * 64]) * 459 + (w[z + 3 * 64] + w[z + 11 * 64]) * 2037
                + (w[z + 10 * 64] - w[z + 4 * 64]) * 5153 + (w[z + 5 * 64] + w[z + 9 * 64]) * 6574
                + (w[z + 8 * 64] - w[z + 6 * 64]) * 37489 + w[z + 7 * 64] * 75038);
        pcm[to + 16 * channels] = clip(w[z + 2 + 14 * 64] * 104 + w[z + 2 + 12 * 64] * 1567 + w[z + 2 + 10 * 64] * 9727
                + w[z + 2 + 8 * 64] * 64019 - w[z + 2 + 6 * 64] * 9975 - w[z + 2 + 4 * 64] * 45
                + w[z + 2 + 2 * 64] * 146 - w[z + 2] * 5);
    }

    private void synth(int xl, int channels, int left, int lines) {
        int xr = xl + GRANULE * (channels - 1);
        int right = left + channels - 1;
        int z = lines + 15 * 64;
        put(z + 4 * 15, xl + 18 * 16, xr + 18 * 16, xl, xr);
        put(z + 4 * 31, xl + 1 + 18 * 16, xr + 1 + 18 * 16, xl + 1, xr + 1);
        pair(right, channels, lines + 4 * 15 + 1);
        pair(right + 32 * channels, channels, lines + 4 * 15 + 64 + 1);
        pair(left, channels, lines + 4 * 15);
        pair(left + 32 * channels, channels, lines + 4 * 15 + 64);
        int w = 0;
        float[] a = new float[4];
        float[] b = new float[4];
        for (int i = 14; i >= 0; i--) {
            int at = z + 4 * i;
            put(at, xl + 18 * (31 - i), xr + 18 * (31 - i), xl + 1 + 18 * (31 - i), xr + 1 + 18 * (31 - i));
            work[at + 64] = spectrum[xl + 1 + 18 * (1 + i)];
            work[at + 65] = spectrum[xr + 1 + 18 * (1 + i)];
            work[at - 62] = spectrum[xl + 18 * (1 + i)];
            work[at - 61] = spectrum[xr + 18 * (1 + i)];
            Arrays.fill(a, 0);
            Arrays.fill(b, 0);
            for (int k = 0; k < 8; k++) {
                float w0 = Mp3Tables.WINDOW[w++];
                float w1 = Mp3Tables.WINDOW[w++];
                int sign = (k & 1) == 0 ? 1 : -1;
                for (int j = 0; j < 4; j++) {
                    float vz = work[at - k * 64 + j];
                    float vy = work[at - (15 - k) * 64 + j];
                    b[j] += vz * w1 + vy * w0;
                    a[j] += sign * (vz * w0 - vy * w1);
                }
            }
            pcm[right + (15 - i) * channels] = clip(a[1]);
            pcm[right + (17 + i) * channels] = clip(b[1]);
            pcm[left + (15 - i) * channels] = clip(a[0]);
            pcm[left + (17 + i) * channels] = clip(b[0]);
            pcm[right + (47 - i) * channels] = clip(a[3]);
            pcm[right + (49 + i) * channels] = clip(b[3]);
            pcm[left + (47 - i) * channels] = clip(a[2]);
            pcm[left + (49 + i) * channels] = clip(b[2]);
        }
    }

    private void put(int at, int one, int two, int three, int four) {
        work[at] = spectrum[one];
        work[at + 1] = spectrum[two];
        work[at + 2] = spectrum[three];
        work[at + 3] = spectrum[four];
    }
}
