package io.github.maltenn.skyblockultimate.core.dialogue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Draws the NPC dialogue box (issue #179, round 5; mock
 * {@code docs/design/overhaul/mocks/r5-npc-dialogue.html}, variant 3) in GUI pixels. Marc: "it
 * should cover your hotbar at the bottom while it happens", so the box sits at the bottom of the
 * screen over the hotbar, the hearts and the XP bar (the platform hides those while it is open).
 *
 * <p>Parts, back to front: a backdrop gradient across the whole bottom of the screen (the world
 * darkens towards the box, as in FFXIV and Genshin); the lit sheet with an accent edge along its top;
 * a large portrait frame that breaks out above the sheet at the left (Hades); the name plate on
 * the top edge in the signature gradient (Persona's energy, kept quiet); the typed line with a
 * caret; progress pips instead of {@code 2/4}; and the keys as key caps, {@code Enter ›} and
 * {@code Esc ×}, instead of words. Only the caret, the chevron, the plate's drift and the opening
 * rise move; text never moves. The platform draws the NPC's bust (its 3D skin, head and upper
 * body) into {@link Layout#portrait()}, then {@link #paintPortraitOverlay} over it.
 */
public final class DialogueView {
    public static final float MAX_WIDTH = 332;
    public static final float HEIGHT = 62;
    /** Gap under the box: it covers the hotbar (22 tall) and the hearts above it. */
    public static final float BOTTOM = 6;
    /** Height of the backdrop gradient across the bottom of the screen. */
    public static final float BACKDROP = 100;
    /** The portrait frame, and the head inside it. */
    public static final float FRAME = 64;
    public static final float FACE = 56;
    /** Height of everything the box covers, from the screen's bottom to the portrait frame's top. */
    public static final float TOP = BOTTOM + 6 + FRAME;
    static final float PAD = 10;
    static final float LINE = 12;
    /** More lines than this show as {@code n/m} instead of pips. */
    static final int MAX_PIPS = 8;

    private DialogueView() {
    }

    /**
     * Where the parts go on a screen of this size, in GUI pixels.
     *
     * @param frame the portrait frame, breaking out above the box
     * @param portrait where the head goes, inside the frame
     */
    public record Layout(Rect box, Rect frame, Rect portrait, Rect text) {
        public static Layout of(float screenWidth, float screenHeight) {
            float w = Math.min(MAX_WIDTH, Math.max(200, screenWidth - 24));
            float x = Math.round((screenWidth - w) / 2);
            float y = Math.round(Math.max(FRAME - HEIGHT + 14, screenHeight - BOTTOM - HEIGHT));
            Rect box = new Rect(x, y, w, HEIGHT);
            Rect frame = new Rect(x + 8, box.bottom() - 6 - FRAME, FRAME, FRAME);
            float inset = (FRAME - FACE) / 2;
            Rect face = new Rect(frame.x() + inset, frame.y() + inset, FACE, FACE);
            float tx = frame.right() + 11;
            Rect text = new Rect(tx, y + 15, x + w - PAD - tx, 3 * LINE);
            return new Layout(box, frame, face, text);
        }
    }

    /**
     * Draws the box for the dialogue's current line.
     *
     * @param keyLabel the next-line key's name, as bound (default "Enter")
     * @param now UI milliseconds, for typing, the caret and the chevron
     * @param motion false with reduced motion: no blinking or bobbing
     */
    public static Layout paint(Painter out, Theme theme, TextMeasurer measure, NpcDialogue dialogue, float screenWidth,
            float screenHeight, String keyLabel, double now, boolean motion) {
        Layout l = Layout.of(screenWidth, screenHeight);
        Rect b = l.box();
        float radius = theme.number(ThemeTokens.RADIUS_LARGE, 6);
        int accent = theme.color(ThemeTokens.ACCENT);
        int sunken = theme.color(ThemeTokens.SURFACE_SUNKEN);

        // The backdrop: the bottom of the world darkens towards the box, so the box reads as part
        // of the scene and not a sticker on it.
        float by = screenHeight - BACKDROP;
        out.fillGradient(0, by, screenWidth, BACKDROP, 0, Colors.withAlpha(sunken, 0),
                Colors.withAlpha(sunken, 0x70), 0.55f, Colors.withAlpha(sunken, 0xD0));

        // The sheet: float shadow, lit fill with grain, a soft accent light from the portrait's
        // side, the signature highlight, then a bright accent edge along the top that fades right.
        Surfaces.floating(out, theme, Surfaces.Kind.SURFACE, b.x(), b.y(), b.width(), b.height(), radius,
                Colors.withAlpha(theme.color(ThemeTokens.SURFACE), 0xFF)); // opaque: the world stays out of the text
        out.radialLight(l.frame().centerX(), b.y() + 8, 150, 70, Colors.withAlpha(accent, 0x24));
        Surfaces.signatureHighlight(out, theme, b.x(), b.y(), b.width(), radius);
        float edgeX = b.x() + radius;
        out.fillHorizontalGradient(edgeX, b.y(), b.width() - 2 * radius, 1, 0, accent, Colors.withAlpha(accent, 0x90),
                0.35f, Colors.withAlpha(accent, 0));

        // The portrait frame: lifted above the sheet, a lit accent rim, a sunken well for the head.
        Rect f = l.frame();
        float fr = Math.min(radius, 6);
        Surfaces.floating(out, theme, Surfaces.Kind.RAISED, f.x(), f.y(), f.width(), f.height(), fr,
                Colors.withAlpha(theme.color(ThemeTokens.SURFACE_RAISED), 0xFF));
        out.strokeGradient(f.x(), f.y(), f.width(), f.height(), 1, fr, theme.color(ThemeTokens.ACCENT_TEXT),
                Colors.withAlpha(accent, 0xB0), 0.7f);
        Rect p = l.portrait();
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, p.x() - 1, p.y() - 1, p.width() + 2, p.height() + 2,
                Math.max(0, fr - 2), sunken);
        portraitBackdrop(out, theme, p, accent, sunken);

        // The name plate on the top edge: the signature gradient, the name in caps on it.
        String name = dialogue.speaker().toUpperCase(Locale.ROOT);
        float nameW = measure.width(name, TextStyle.CARD_TITLE);
        float plateX = l.text().x() - 3;
        float plateW = nameW + 16;
        float plateH = 15;
        float plateY = b.y() - 8;
        float pr = Math.min(theme.number(ThemeTokens.RADIUS, 4), 3);
        out.shadow(plateX, plateY, plateW, plateH, pr, 4, 1, Colors.withAlpha(theme.color(ThemeTokens.SHADOW), 0x60));
        Surfaces.signatureFill(out, theme, plateX, plateY, plateW, plateH, pr);
        out.fillRect(plateX + pr, plateY, plateW - 2 * pr, 1, 0, 0x38FFFFFF); // lit top lip
        out.text(name, plateX + 8, plateY + Math.round((plateH - measure.lineHeight(TextStyle.CARD_TITLE)) / 2),
                TextStyle.CARD_TITLE, theme.color(ThemeTokens.TEXT_ON_ACCENT), TextShadow.NONE);

        // The text, typed. Wrapped on the whole line so words never jump to the next row mid-typing.
        String line = dialogue.line();
        int shown = dialogue.typedChars(now);
        List<String> rows = wrap(line, l.text().width(), measure);
        int left = shown;
        float ty = l.text().y();
        float caretX = l.text().x();
        float caretY = ty;
        for (int i = 0; i < rows.size() && i < 3; i++) {
            String row = rows.get(i);
            int take = Math.max(0, Math.min(row.length(), left));
            String part = row.substring(0, take);
            out.text(part, l.text().x(), ty, TextStyle.BODY, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
            if (take > 0 || i == 0) {
                caretX = l.text().x() + measure.width(part, TextStyle.BODY);
                caretY = ty;
            }
            left -= row.length();
            if (left <= 0) {
                break;
            }
            ty += LINE;
        }
        boolean typing = shown < line.length();
        if (typing && (!motion || (now % 1200) < 780)) {
            out.fillRect(caretX + 1, caretY - 1, 1, 10, 0, theme.color(ThemeTokens.ACCENT_TEXT));
        }

        // Progress: a pip per line, the current one a lit bar; n/m past eight lines.
        float rowY = b.bottom() - 12;
        progress(out, theme, measure, dialogue, l.text().x(), rowY + 4);

        // The keys, as key caps with a glyph: Enter ›, Esc ×; on the last line only Enter ×.
        boolean closing = dialogue.last() && !typing;
        float x = b.right() - PAD;
        int glyph = theme.color(ThemeTokens.ACCENT_TEXT);
        if (!closing) {
            x = cross(out, x - 5, rowY + 3, theme.color(ThemeTokens.TEXT_MUTED)) - 4;
            x = keyCap(out, theme, measure, "Esc", x, rowY) - 8;
            float bob = motion ? (float) (Math.sin(now / 1800.0 * 2 * Math.PI) * 1.2) : 0;
            x = chevron(out, x - 3 + bob, rowY + 3, glyph) - 4;
        } else {
            x = cross(out, x - 5, rowY + 3, glyph) - 4;
        }
        keyCap(out, theme, measure, keyLabel, x, rowY);
        return l;
    }

    /** How the theme draws the portrait: lit (Overhaul), flat pixel steps (Lite), or vanilla's plain well. */
    enum PortraitStyle {
        LIT, PIXEL, VANILLA;

        static PortraitStyle of(Theme theme) {
            if ("lite".equals(theme.id().value())) {
                // Round 6 squared Lite's corners like vanilla's; it keeps its own pixel portrait.
                return PIXEL;
            }
            if (theme.number(ThemeTokens.RADIUS, 4) <= 0) {
                return VANILLA;
            }
            return (theme.color(ThemeTokens.KEY_LIGHT) >>> 24) != 0 ? LIT : PIXEL;
        }
    }

    /**
     * The backdrop behind the NPC's bust: a soft accent glow behind the head (lit) or a lighter
     * band stepped in two-pixel rows (Lite), so the figure separates from the well. Vanilla keeps
     * the plain dark well of its inventory preview.
     */
    private static void portraitBackdrop(Painter out, Theme theme, Rect p, int accent, int sunken) {
        switch (PortraitStyle.of(theme)) {
            case LIT -> {
                out.fillGradient(p.x(), p.y(), p.width(), p.height(), 0, Colors.withAlpha(accent, 0x38),
                        Colors.withAlpha(accent, 0x18), 0.55f, Colors.withAlpha(sunken, 0));
                out.radialLight(p.centerX() + 4, p.y() + p.height() * 0.34f, 34, 28, Colors.withAlpha(accent, 0x90));
            }
            case PIXEL -> {
                float band = Math.round(p.height() * 0.6f / 2) * 2;
                for (int i = 0; i < 4; i++) {
                    float h = band - i * 8;
                    out.fillRect(p.x(), p.y() + (band - h) / 2, p.width(), h, 0, Colors.withAlpha(accent, 0x0E));
                }
            }
            case VANILLA -> {
            }
        }
    }

    /**
     * Drawn over the NPC's bust, inside the portrait well: the body fades into the well at the
     * bottom (a bust, not a cut-off figure), and a thin accent rim lights the well's sides from
     * behind (lit); Lite steps the same fade in two-pixel rows; vanilla adds nothing.
     */
    public static void paintPortraitOverlay(Painter out, Theme theme, Layout layout) {
        Rect p = layout.portrait();
        int accent = theme.color(ThemeTokens.ACCENT);
        int sunken = Colors.withAlpha(theme.color(ThemeTokens.SURFACE_SUNKEN), 0xFF);
        switch (PortraitStyle.of(theme)) {
            case LIT -> {
                float fadeH = 16;
                out.fillGradient(p.x(), p.bottom() - fadeH, p.width(), fadeH, 0, Colors.withAlpha(sunken, 0),
                        Colors.withAlpha(sunken, 0x90), 0.6f, Colors.withAlpha(sunken, 0xF0));
                out.fillGradient(p.x(), p.y(), 1, p.height(), 0, Colors.withAlpha(accent, 0),
                        Colors.withAlpha(accent, 0xA0), 0.4f, Colors.withAlpha(accent, 0));
                out.fillGradient(p.right() - 1, p.y(), 1, p.height(), 0, Colors.withAlpha(accent, 0),
                        Colors.withAlpha(accent, 0xA0), 0.4f, Colors.withAlpha(accent, 0));
                out.fillRect(p.x(), p.y(), p.width(), 1, 0, 0x14FFFFFF);
            }
            case PIXEL -> {
                int[] alphas = {0x50, 0x90, 0xD0};
                for (int i = 0; i < alphas.length; i++) {
                    out.fillRect(p.x(), p.bottom() - 6 + i * 2, p.width(), 2, 0, Colors.withAlpha(sunken, alphas[i]));
                }
                out.fillRect(p.x(), p.bottom() - 1, p.width(), 1, 0, Colors.withAlpha(accent, 0x90));
            }
            case VANILLA -> {
            }
        }
    }

    /**
     * The NPC's pose in the portrait at {@code now} (UI milliseconds): a slow breath and a small
     * drift of the head toward the text. With {@code motion} false the pose holds still.
     *
     * @param lift how far the bust rises on the in-breath, in blocks
     * @param bodyYaw the body's turn toward the text, in degrees
     * @param headYaw the head's extra turn, in degrees
     * @param headPitch the head's tilt, in degrees (positive looks down)
     */
    public record PortraitPose(float lift, float bodyYaw, float headYaw, float headPitch) {
        /** Milliseconds for one breath, and for one drift of the head. */
        static final double BREATH_MS = 4200;
        static final double LOOK_MS = 9000;

        public static PortraitPose at(double now, boolean motion) {
            if (!motion) {
                return new PortraitPose(0, 18, 8, 4);
            }
            double breath = Math.sin(now / BREATH_MS * 2 * Math.PI);
            double look = Math.sin(now / LOOK_MS * 2 * Math.PI);
            double nod = Math.sin(now / LOOK_MS * 2 * Math.PI * 1.7 + 1.1);
            return new PortraitPose((float) (breath * 0.012), 18, (float) (8 + look * 5), (float) (4 + nod * 2.5));
        }
    }

    private static void progress(Painter out, Theme theme, TextMeasurer measure, NpcDialogue dialogue, float x, float cy) {
        int count = dialogue.count();
        int current = dialogue.number();
        if (count <= 1) {
            return;
        }
        if (count > MAX_PIPS) {
            String text = current + "/" + count;
            out.text(text, x, cy - 4, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            return;
        }
        int done = theme.color(ThemeTokens.TEXT_SECONDARY);
        int ahead = Colors.withAlpha(theme.color(ThemeTokens.TEXT_MUTED), 0x80);
        for (int i = 1; i <= count; i++) {
            if (i == current) {
                Surfaces.signatureFill(out, theme, x, cy - 1.5f, 9, 3, 1.5f);
                x += 9 + 3;
            } else {
                out.fillRect(x, cy - 1.5f, 3, 3, 1.5f, i < current ? done : ahead);
                x += 3 + 3;
            }
        }
    }

    /** A key cap 12 tall ending at {@code right}: raised fill, lit top, a darker base. Returns its left edge. */
    private static float keyCap(Painter out, Theme theme, TextMeasurer measure, String label, float right, float y) {
        float w = Math.max(14, measure.width(label, TextStyle.CHIP) + 10);
        float x = right - w;
        float r = Math.min(theme.number(ThemeTokens.RADIUS_SMALL, 3), 3);
        out.fillRect(x, y + 1, w, 12, r, Colors.withAlpha(0x000000, 0x70)); // the key's depth
        Surfaces.fill(out, theme, Surfaces.Kind.RAISED, x, y, w, 12, r, theme.color(ThemeTokens.SURFACE_RAISED));
        out.strokeRect(x, y, w, 12, 1, r, Colors.withAlpha(theme.color(ThemeTokens.TEXT_MUTED), 0x90));
        out.fillRect(x + r, y + 1, w - 2 * r, 1, 0, 0x22FFFFFF);
        out.text(label, x + Math.round((w - measure.width(label, TextStyle.CHIP)) / 2),
                y + Math.round((12 - measure.lineHeight(TextStyle.CHIP)) / 2), TextStyle.CHIP,
                theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        return x;
    }

    /** A 4 x 7 chevron pointing right, its right edge at {@code right}. Returns its left edge. */
    private static float chevron(Painter out, float right, float y, int argb) {
        for (int i = -3; i <= 3; i++) {
            out.fillRect(right - 1 - Math.abs(i), y + 3 + i, 1, 1, 0, argb);
        }
        return right - 4;
    }

    /** A 5 x 5 cross centred at {@code cx}. Returns its left edge. */
    private static float cross(Painter out, float cx, float y, int argb) {
        for (int i = -2; i <= 2; i++) {
            out.fillRect(cx + i, y + 3 + i, 1, 1, 0, argb);
            out.fillRect(cx + i, y + 3 - i, 1, 1, 0, argb);
        }
        return cx - 3;
    }

    /** Splits a line into rows no wider than {@code width}, at spaces (a word longer than a row stays whole). */
    static List<String> wrap(String text, float width, TextMeasurer measure) {
        List<String> rows = new ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (String word : text.split(" ", -1)) {
            String candidate = row.isEmpty() ? word : row + " " + word;
            if (measure.width(candidate, TextStyle.BODY) <= width || row.isEmpty()) {
                row.setLength(0);
                row.append(candidate);
            } else {
                rows.add(row + " ");
                row.setLength(0);
                row.append(word);
            }
        }
        rows.add(row.toString());
        return rows;
    }
}
