package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Moment;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.hud.LevelGrowth;
import io.github.maltenn.skyblockultimate.core.hud.MomentMotion;
import io.github.maltenn.skyblockultimate.core.hud.MomentPlace;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Confetti;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.platform.ui.MomentLayer.Digits;

/**
 * A new level in one of three designs (round 18), each with more to it the higher the level ({@link LevelGrowth}): a
 * track that shows the whole way to the highest level and fills up, a wide band with the number between two lines, and a
 * shield that gets a pair of wings with every ten. The highest level counts the whole way up once more. Everything is
 * drawn around the middle of its own box and cut to the player's side of the crosshair.
 */
final class LevelScene {
    private static final int NIGHT = 0xFF10122A;
    private static final int KEY = 0xFF05061A;
    private static final int WHITE = 0xFFFFFFFF;
    private static final TextStyle NAME = TextStyle.CARD_TITLE;
    private static final int[] PEAK_COLORS = {LevelGrowth.GOLD, 0xFFFFF0C4, LevelGrowth.color(0.65f), LevelGrowth.color(0.35f),
        LevelGrowth.color(0)};
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    private final Painter out;
    private final Theme theme;
    private final Moment moment;
    private final LevelGrowth growth;
    private final MomentMotion.Level motion;
    private final boolean still;
    private final Digits digits;
    /** What of it stands now: the level itself, or on the way up to the highest one a lower one. */
    private final int shown;
    private final int color;
    private float scale = 1;

    private LevelScene(Painter out, Theme theme, Moment moment, LevelGrowth growth, MomentMotion.Level motion, boolean still) {
        this.out = out;
        this.theme = theme;
        this.moment = moment;
        this.growth = growth;
        this.motion = motion;
        this.still = still;
        digits = Digits.of(growth);
        shown = growth.peak() ? Math.max(1, Math.round(moment.top() * motion.count())) : moment.level();
        color = growth.peak() ? LevelGrowth.color(shown / (float) moment.top()) : growth.color();
    }

    /** Draws a new level and returns where its box stands. */
    static Rect draw(Painter painter, AlphaPainter fader, Theme theme, String look, Moment moment, double age, boolean still,
            int width, int height, float ceiling, Rect bar) {
        LevelGrowth growth = LevelGrowth.of(moment.level(), moment.top());
        MomentMotion.Level motion = MomentMotion.level(age, still, growth);
        var scene = new LevelScene(fader.wrap(painter, motion.alpha() * Math.min(1, motion.in() * 2)), theme, moment, growth, motion, still);
        float w = switch (look) {
            case "band" -> 2 * growth.wide();
            case "crest" -> scene.crestWidth();
            default -> scene.trackBox();
        };
        float h = switch (look) {
            case "band" -> scene.digits.height() + 27;
            case "crest" -> CREST + 26;
            default -> scene.digits.height() + 23;
        };
        float own = Math.max(Math.min(1, Sizes.of(Sizes.NEW_LEVEL)), Math.min(Sizes.of(Sizes.NEW_LEVEL), (width - 8) / w));
        var place = MomentPlace.level(width, height, ceiling, bar, w * own, h * own, 0);
        scene.scale = place.scale() * own;
        Rect box = new Rect(place.centerX() - w * scene.scale / 2, place.bottom() - h * scene.scale, w * scene.scale, h * scene.scale);
        Rect room = MomentPlace.around(width, height, box);
        painter.pushClip(room.x(), room.y(), room.width(), room.height());
        painter.pushTransform(box.centerX(), box.centerY() + 10 * (1 - motion.in()), scene.scale);
        switch (look) {
            case "band" -> scene.band(h);
            case "crest" -> scene.crest(h);
            default -> scene.track(w, h);
        }
        painter.popTransform();
        if (!still && growth.peak()) {
            var area = new Confetti.Area(room.x(), room.y(), room.right(), room.bottom());
            Confetti.burst(painter, 70, motion.since(), box.centerX(), box.centerY(), 170, 60, area, PEAK_COLORS, 5);
        }
        painter.popClip();
        return box;
    }

    // ---- the number -------------------------------------------------------------------------------------------------

    /** The number around {@code x} with its top at {@code y}: the old one rolls up out of sight and the new one follows. */
    private void number(float x, float y, int tint) {
        float roll = digits.height() + 6;
        float beat = growth.step() == 0 && !growth.peak() ? 0 : pulse(0, 320);
        out.pushClip(x - 90, y - 3, 180, roll);
        if (growth.peak()) {
            String text = Integer.toString(shown);
            digits.draw(out, text, x - digits.width(text) / 2, y - 2 * beat, tint);
        } else {
            float turn = moment.before().isEmpty() ? 1 : motion.flip();
            if (turn < 1) {
                digits.draw(out, moment.before(), x - digits.width(moment.before()) / 2, y - turn * roll, WHITE);
            }
            digits.draw(out, moment.after(), x - digits.width(moment.after()) / 2, y + (1 - turn) * roll - 2 * beat, tint);
        }
        out.popClip();
    }

    private void words(String text, float x, float y, int tint, boolean right) {
        float w = MEASURE.width(text, NAME);
        out.text(text, Math.round(right ? x - w : x), Math.round(y), NAME, tint, TextShadow.OUTLINE);
    }

    private void centred(String text, float y, int tint) {
        words(text, -MEASURE.width(text, NAME) / 2, y, tint, false);
    }

    /** 0 to 1 and back, {@code after} milliseconds from the new number. */
    private float pulse(double after, double ms) {
        return still ? 0 : (float) Math.sin(Math.PI * part(motion.since(), after, ms));
    }

    /** 1 as the new number comes, then falling to 0. */
    private float flash(double after, double ms) {
        double since = motion.since() - after;
        float left = still || since < 0 ? 0 : 1 - part(since, 0, ms);
        return left * left;
    }

    private static float part(double age, double from, double ms) {
        return (float) Math.clamp((age - from) / ms, 0, 1);
    }

    private static int faint(int color, float opacity) {
        return Colors.withAlpha(color, Math.round(255 * Math.clamp(opacity, 0, 1)));
    }

    // ---- track ------------------------------------------------------------------------------------------------------

    private static final float PAD = 7;
    private static final int TEN = 10;
    private static final int UNLIT = 0xFF262A4C;

    /** How many parts the track has: a level each, or without a highest level those of this ten. */
    private int parts() {
        return moment.top() >= moment.level() && moment.top() > 0 ? moment.top() : TEN;
    }

    private float pitch() {
        int parts = parts();
        return parts <= TEN ? 18 : parts <= 25 ? 7 : parts <= 50 ? 3.5f : 3;
    }

    private float trackWidth() {
        return parts() * pitch();
    }

    /** As wide as the track, or as the name beside a long number. */
    private float trackBox() {
        return Math.max(trackWidth() + 2 * PAD, digits.width(moment.after()) + 2 * (MEASURE.width(moment.label(), NAME) + PAD + 8));
    }

    /** The whole way as a track of small blocks: the new one drops in, and a ten makes its blocks hop. */
    private void track(float w, float h) {
        int parts = parts();
        boolean open = moment.top() < moment.level() || moment.top() == 0;
        int filled = open ? (moment.level() + TEN - 1) % TEN + 1 : shown;
        panel(-w / 2, -h / 2, w, h);
        float top = -h / 2 + 6;
        number(0, top, Colors.mix(color, WHITE, 0.75f));
        float line = top + digits.height() / 2 - 4;
        words(moment.label(), -w / 2 + PAD, line, Colors.mix(color, WHITE, 0.45f), false);
        String goal = growth.peak() ? motion.since() >= 0 ? "Max level" : "" : open ? "" : "of " + parts;
        words(goal, w / 2 - PAD, line, growth.peak() ? 0xFFFFDC8A : 0xFFB4B8DC, true);

        float pitch = pitch();
        float left = -trackWidth() / 2;
        float y = h / 2 - 12;
        out.fillRect(left - 1, y - 1, trackWidth() + 1.5f, 7, 0, KEY);
        float sweep = still ? 2 : part(motion.since(), -480, 420) * 1.15f;
        for (int i = 0; i < parts; i++) {
            float x = left + i * pitch;
            float wide = pitch - (pitch < 5 ? 0.5f : 1);
            float here = i == filled - 1 && !growth.peak() && !still ? part(motion.since(), -200, 200) : 1;
            if (i >= filled || here <= 0) {
                out.fillRect(x, y, wide, 5, 0, UNLIT);
                continue;
            }
            int own = LevelGrowth.color(open ? growth.heat() : (i + 0.5f) / parts);
            float light = Math.max(0, 1 - Math.abs(sweep - i / (float) filled) * 9) * 0.7f;
            float up = 12 * (1 - here * here);
            if (i == filled - 1 && !growth.peak()) {
                light = Math.max(light, flash(0, 700));
            }
            if (growth.step() > 0 && i >= filled - TEN || growth.peak()) {
                float hop = growth.peak() ? pulse(60 + 14 * i, 220) : pulse(260 + 45 * (i - filled + TEN), 240);
                up += 3 * hop;
                light = Math.max(light, hop);
            }
            int face = Colors.mix(own, WHITE, light);
            out.fillRect(x, y - up, wide, 5, 0, face);
            out.fillRect(x, y - up, wide, 1, 0, Colors.mix(face, WHITE, 0.45f));
            out.fillRect(x, y - up + 4, wide, 1, 0, Colors.mix(face, KEY, 0.35f));
        }
        for (int i = TEN; i < parts; i += TEN) {
            // The tens are notched.
            out.fillRect(left + i * pitch - 0.5f, y + 6, 1, 2, 0, i <= filled ? LevelGrowth.color(i / (float) parts) : 0xFF4A4F7C);
        }
    }

    /** The dark card of the look with an edge in the colour of the level, which gets stronger on the way up. */
    private void panel(float x, float y, float w, float h) {
        if (!Surfaces.hudBlocky(theme)) {
            out.fillRect(x, y, w, h, 0, 0xC0000000);
            out.strokeRect(x, y, w, h, 1, 0, faint(color, 0.35f + 0.65f * growth.heat()));
            return;
        }
        int top = Colors.mix(0xFF2A2F58, color, 0.10f + 0.16f * growth.heat());
        int bottom = Colors.mix(NIGHT, color, 0.05f + 0.10f * growth.heat());
        out.fillRect(x - 1, y + h + 1, w + 2, 2, 0, 0x7005061A);
        out.fillRect(x - 1, y - 1, w + 2, h + 2, 0, KEY);
        if (Surfaces.pixel(theme)) {
            out.fillRect(x, y, w, h, 0, Colors.mix(top, bottom, 0.5f));
        } else {
            out.fillGradient(x, y, w, h, 0, top, Colors.mix(top, bottom, 0.5f), 0.5f, bottom);
            out.grain(x, y, w, h, 0, theme.number(ThemeTokens.GRAIN_RAISED, 0) / 1000f);
        }
        int edge = Colors.mix(0xFF4A5088, color, 0.35f + 0.65f * growth.heat());
        Surfaces.bevel(out, x, y, w, h, false, edge, 0x77000000);
        if (growth.step() > 0 || growth.peak()) {
            out.strokeRect(x, y, w, h, 1, 0, edge);
            corners(x, y, w, h, Colors.mix(edge, WHITE, 0.5f));
        }
        float lit = flash(0, 450) * (0.25f + 0.35f * growth.heat());
        if (lit > 0.01f) {
            out.fillRect(x, y, w, h, 0, faint(Colors.mix(color, WHITE, 0.5f), lit));
        }
    }

    private void corners(float x, float y, float w, float h, int tint) {
        for (int i = 0; i < 4; i++) {
            float cx = i % 2 == 0 ? x : x + w;
            float cy = i < 2 ? y : y + h;
            out.fillRect(cx - 2.5f, cy - 2.5f, 5, 5, 0, KEY);
            out.fillRect(cx - 1.5f, cy - 1.5f, 3, 3, 0, tint);
        }
    }

    // ---- band -------------------------------------------------------------------------------------------------------

    /** A wide band that opens between two lines and fades out to both sides; light runs along the lines. */
    private void band(float h) {
        float run = motion.in();
        float open = still ? 1 : Easing.EASE_OUT.apply(Math.clamp((run - 0.35f) / 0.65f, 0, 1));
        float wide = growth.wide() * run;
        float tall = (h - 4) * open;
        int body = Colors.mix(KEY, color, 0.10f + 0.16f * growth.heat());
        both(-tall / 2, wide, tall, faint(body, 0.86f), 0.62f);
        float lit = flash(0, 480) * (0.3f + 0.5f * growth.heat());
        if (lit > 0.01f) {
            both(-tall / 2, wide, tall, faint(Colors.mix(color, WHITE, 0.4f), lit), 0.4f);
        }
        int lines = 1 + (growth.heat() > 0.35f ? 1 : 0) + (growth.step() > 0 || growth.peak() ? 1 : 0);
        for (int i = 0; i < lines; i++) {
            float reach = wide * (1 - 0.24f * i);
            float thick = i == 0 && growth.heat() > 0.65f ? 2 : 1;
            float off = tall / 2 + 3 * i;
            int tint = faint(Colors.mix(color, WHITE, i == 0 ? 0.25f : 0), 1 - 0.3f * i);
            both(-off - thick, reach, thick, tint, 0.7f);
            both(off, reach, thick, tint, 0.7f);
        }
        int runs = still ? 0 : 1 + Math.round(2 * growth.heat()) + growth.step() + (growth.peak() ? 2 : 0);
        for (int i = 0; i < runs; i++) {
            float way = part(motion.since(), i * 260 - 60, 620);
            if (way > 0 && way < 1) {
                float at = Easing.EASE_OUT.apply(way) * growth.wide();
                int glint = faint(WHITE, (1 - way) * 0.95f);
                for (int side = -1; side <= 1; side += 2) {
                    out.fillRect(side * at - 7, -tall / 2 - 1, 14, 1, 0, glint);
                    out.fillRect(side * at - 7, tall / 2, 14, 1, 0, glint);
                }
            }
        }
        if (open < 0.6f) {
            return;
        }
        float top = -h / 2 + 5;
        centred(growth.peak() && motion.since() >= 0 ? moment.label() + " maxed" : moment.label(), top,
                Colors.mix(color, WHITE, 0.4f));
        number(0, top + 14, Colors.mix(color, WHITE, 0.8f));
        // Marks beside the number, one more on each side for every ten behind the player.
        int marks = growth.peak() ? WINGS : Math.min(WINGS, moment.top() > 0 ? moment.level() / TEN : Math.round(growth.heat() * WINGS));
        float from = digits.width(moment.after()) / 2 + 9;
        for (int i = 0; i < marks; i++) {
            boolean fresh = growth.step() > 0 && i == marks - 1;
            float here = still || !fresh ? growth.peak() ? part(motion.count(), i / (float) WINGS, 0.05) : 1 : part(motion.since(), 200, 260);
            float size = 3 * here * (1 + (fresh ? pulse(200, 420) : growth.peak() ? pulse(80 * i, 300) : 0));
            for (int side = -1; side <= 1 && size > 0; side += 2) {
                diamond(side * (from + i * 8), top + 14 + digits.height() / 2, size, LevelGrowth.color((i + 1) / (float) WINGS));
            }
        }
    }

    /** A bar that is solid in the middle and gone at both ends. */
    private void both(float y, float reach, float h, int tint, float solid) {
        if (reach <= 0 || h <= 0) {
            return;
        }
        int none = Colors.withAlpha(tint, 0);
        int half = Colors.scaleAlpha(tint, 0.8f);
        out.fillHorizontalGradient(-reach, y, reach, h, 0, none, half, solid, tint);
        out.fillHorizontalGradient(0, y, reach, h, 0, tint, half, 1 - solid, none);
    }

    private void diamond(float cx, float cy, float half, int tint) {
        int rows = Math.max(1, Math.round(half));
        for (int i = -rows - 1; i <= rows + 1; i++) {
            float wide = rows + 2 - Math.abs(i);
            out.fillRect(cx - wide + 0.5f, cy + i - 0.5f, 2 * wide - 1, 1, 0, KEY);
        }
        for (int i = -rows; i <= rows; i++) {
            float wide = rows + 1 - Math.abs(i);
            out.fillRect(cx - wide + 0.5f, cy + i - 0.5f, 2 * wide - 1, 1, 0, i < 0 ? Colors.mix(tint, WHITE, 0.4f) : tint);
        }
    }

    // ---- crest ------------------------------------------------------------------------------------------------------

    private static final int CREST = 40;
    private static final int WINGS = 6;

    private float crestHalf() {
        return Math.max(20, digits.width(moment.after()) / 2 + 7);
    }

    private float crestWidth() {
        return 2 * (crestHalf() + 46);
    }

    /** A shield with a pair of wings for every ten, a row of small lights for the levels since, and a crown at the top. */
    private void crest(float h) {
        float half = crestHalf();
        float top = -h / 2 + 7;
        int wings = growth.peak() ? Math.round(WINGS * motion.count())
                : Math.min(WINGS, moment.top() > 0 ? Math.round(WINGS * (moment.level() / TEN * TEN) / (float) moment.top())
                        : Math.round(WINGS * growth.heat()));
        for (int i = wings - 1; i >= 0; i--) {
            boolean fresh = growth.step() > 0 && i == wings - 1;
            float here = still ? 1 : growth.peak() ? Easing.EASE_OUT.apply(part(motion.count() * WINGS, i, 1))
                    : Easing.EASE_OUT.apply(fresh ? part(motion.since(), 120, 320) : part(motion.since(), -420 + 60 * i, 260));
            wing(half, top + 8 + i * 5, 40 - 5 * i, here, LevelGrowth.color((i + 1) / (float) WINGS), fresh ? flash(300, 500) : flash(0, 420));
        }
        if (growth.peak() && motion.since() >= 0) {
            crown(top + 1 - 14 * (1 - Easing.EASE_OUT.apply(still ? 1 : part(motion.since(), 0, 260))));
        }
        shield(top, half);
        number(0, top + 5 + (24 - digits.height()) / 2, Colors.mix(color, WHITE, 0.8f));
        int lit = growth.peak() || moment.level() % TEN == 0 ? TEN : moment.level() % TEN;
        float y = top + CREST + 3;
        for (int i = 0; i < TEN; i++) {
            boolean on = growth.peak() ? i < motion.count() * TEN : i < lit - (motion.since() >= 0 || still ? 0 : 1);
            float x = (i - TEN / 2f) * 6 + 1;
            out.fillRect(x - 1, y - 1, 6, 5, 0, KEY);
            int tint = on ? Colors.mix(color, WHITE, i == lit - 1 ? flash(0, 600) : 0) : UNLIT;
            out.fillRect(x, y, 4, 3, 0, tint);
            if (on) {
                out.fillRect(x, y, 4, 1, 0, Colors.mix(tint, WHITE, 0.45f));
            }
        }
        centred(growth.peak() && motion.since() >= 0 ? moment.label() + " maxed" : moment.label(), y + 6, Colors.mix(color, WHITE, 0.4f));
    }

    /** One feather on each side, in steps that rise outward. */
    private void wing(float half, float y, float length, float here, int tint, float light) {
        int steps = 5;
        float each = length / steps;
        for (int side = -1; side <= 1; side += 2) {
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < steps * here; i++) {
                    float x = side < 0 ? -half + 3 - (i + 1) * each : half - 3 + i * each;
                    float up = y - i * 1.5f;
                    float tall = 4 - i * 0.4f;
                    if (pass == 0) {
                        out.fillRect(x - 1, up - 1, each + 2, tall + 2, 0, KEY);
                    } else {
                        int face = Colors.mix(Colors.mix(tint, KEY, 0.28f - 0.07f * i), WHITE, light);
                        out.fillRect(x, up, each, tall, 0, face);
                        out.fillRect(x, up, each, 1, 0, Colors.mix(face, WHITE, 0.4f));
                    }
                }
            }
        }
    }

    /** Half the width of row {@code i} of the shield: straight sides, then a point. */
    private static float row(int i, float half) {
        int straight = CREST * 6 / 10;
        if (i < 2) {
            return half - 2 + i;
        }
        if (i < straight) {
            return half;
        }
        float down = (i - straight + 1) / (float) (CREST - straight);
        return Math.max(1, Math.round(half * (1 - down * down)));
    }

    private void shield(float top, float half) {
        int rim = Math.round(2 + 2 * growth.heat());
        for (int i = -1; i <= CREST; i++) {
            float wide = row(Math.clamp(i, 0, CREST - 1), half) + 1;
            out.fillRect(-wide, top + i, 2 * wide, 1, 0, KEY);
        }
        float light = flash(0, 450);
        for (int i = 0; i < CREST; i++) {
            float wide = row(i, half);
            float deep = i / (float) CREST;
            int edge = Colors.mix(Colors.mix(color, WHITE, 0.35f), Colors.mix(color, KEY, 0.45f), deep);
            out.fillRect(-wide, top + i, 2 * wide, 1, 0, Colors.mix(edge, WHITE, light));
            float inner = i < rim ? 0 : Math.min(wide - rim, row(Math.min(CREST - 1, i + rim), half) - rim * 0.5f);
            if (inner > 0) {
                int face = Colors.mix(Colors.mix(0xFF2A2F58, color, 0.32f), Colors.mix(NIGHT, color, 0.14f), deep);
                out.fillRect(-inner, top + i, 2 * inner, 1, 0, Colors.mix(face, WHITE, light * 0.6f));
            }
        }
    }

    private void crown(float foot) {
        float[][] parts = {{-11, 3, 22, 4}, {-11, 8, 3, 6}, {-1.5f, 10, 3, 8}, {8, 8, 3, 6}, {-6, 5, 2, 3}, {4, 5, 2, 3}};
        for (float[] p : parts) {
            out.fillRect(p[0] - 1, foot - p[1] - 1, p[2] + 2, p[3] + 2, 0, KEY);
        }
        for (float[] p : parts) {
            out.fillRect(p[0], foot - p[1], p[2], p[3], 0, LevelGrowth.GOLD);
            out.fillRect(p[0], foot - p[1], p[2], 1, 0, 0xFFFFF0C4);
        }
    }
}
