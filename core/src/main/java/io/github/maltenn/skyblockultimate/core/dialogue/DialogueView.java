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

/**
 * Draws the NPC dialogue box (issue #179; mock {@code docs/design/overhaul/mocks/r3-npc-dialogue.html})
 * in GUI pixels: a lit sheet above the hotbar and action bar, the portrait well at the left, the
 * name plate standing on the top edge with the signature gradient under it, the typed text with a
 * caret, the {@code n/m} counter, and the key hint ("Enter  Next", or "Close" on the last line)
 * with a chevron that bobs. Only the caret, the chevron and the drift move; text never moves.
 * The portrait itself (the NPC's head) is drawn by the platform into {@link Layout#portrait()}.
 */
public final class DialogueView {
    public static final float MAX_WIDTH = 380;
    public static final float HEIGHT = 70;
    /** Clear of the hotbar, hearts and the action bar (68 gp above the bottom, 13 tall). */
    public static final float BOTTOM = 80;
    static final float PAD = 10;
    static final float WELL = 50;
    static final float LINE = 11;

    private DialogueView() {
    }

    /** Where the parts go on a screen of this size, in GUI pixels. */
    public record Layout(Rect box, Rect portrait, Rect text) {
        public static Layout of(float screenWidth, float screenHeight) {
            float w = Math.min(MAX_WIDTH, Math.max(160, screenWidth - 32));
            float x = Math.round((screenWidth - w) / 2);
            float y = Math.round(Math.max(14, screenHeight - BOTTOM - HEIGHT));
            Rect box = new Rect(x, y, w, HEIGHT);
            Rect well = new Rect(x + PAD, y + PAD, WELL, WELL);
            float tx = well.right() + 12;
            Rect text = new Rect(tx, y + 18, x + w - PAD - 4 - tx, 3 * LINE);
            return new Layout(box, well, text);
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

        // The sheet: float shadow, lit fill with grain, a soft accent light from the portrait's
        // corner, the signature highlight on the top edge, the glass edge.
        Surfaces.floating(out, theme, Surfaces.Kind.SURFACE, b.x(), b.y(), b.width(), b.height(), radius,
                Colors.withAlpha(theme.color(ThemeTokens.SURFACE), 0xFF)); // opaque: chat and the world stay out of the text
        out.radialLight(b.x() + b.width() * 0.12f, b.y(), 160, 90, Colors.withAlpha(theme.color(ThemeTokens.ACCENT), 0x1A));
        Surfaces.signatureHighlight(out, theme, b.x(), b.y(), b.width(), radius);

        // The portrait well: sunken, a lit accent rim, an inner glow for the head to sit in.
        Rect p = l.portrait();
        out.strokeGradient(p.x() - 1, p.y() - 1, p.width() + 2, p.height() + 2, 1, radius,
                theme.color(ThemeTokens.ACCENT_TEXT), Colors.withAlpha(theme.color(ThemeTokens.ACCENT), 0x99), 0.6f);
        Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, p.x(), p.y(), p.width(), p.height(), radius - 1,
                theme.color(ThemeTokens.SURFACE_SUNKEN));
        out.radialLight(p.centerX(), p.bottom() - 6, 30, 22, Colors.withAlpha(theme.color(ThemeTokens.ACCENT), 0x40));

        // The name plate, standing on the top edge.
        String name = dialogue.speaker();
        float nameW = measure.width(name, TextStyle.CARD_TITLE);
        float plateX = l.text().x() - 6;
        float plateW = nameW + 16;
        float plateY = b.y() - 10;
        Surfaces.floating(out, theme, Surfaces.Kind.RAISED, plateX, plateY, plateW, 19, theme.number(ThemeTokens.RADIUS, 4),
                theme.color(ThemeTokens.SURFACE_RAISED));
        Surfaces.signatureFill(out, theme, plateX + 3, plateY + 17, plateW - 6, 1.5f, 0);
        out.text(name, plateX + 8, plateY + 5, TextStyle.CARD_TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);

        // The counter.
        String count = dialogue.number() + "/" + dialogue.count();
        float countW = measure.width(count, TextStyle.CAPTION);
        out.text(count, b.right() - PAD - countW, b.y() + 6, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED),
                TextShadow.NONE);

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

        // The key hint: a keycap, the word, and a chevron that bobs while there is more.
        String word = dialogue.last() && !typing ? "Close" : "Next";
        float wordW = measure.width(word, TextStyle.MEDIUM);
        float capW = measure.width(keyLabel, TextStyle.CHIP) + 10;
        float hintY = b.bottom() - PAD - 10;
        float wordX = b.right() - PAD - (dialogue.last() && !typing ? 0 : 9) - wordW;
        float capX = wordX - 6 - capW;
        Surfaces.fill(out, theme, Surfaces.Kind.RAISED, capX, hintY, capW, 11, 3, theme.color(ThemeTokens.SURFACE_RAISED));
        out.strokeRect(capX, hintY, capW, 11, 1, 3, Colors.withAlpha(theme.color(ThemeTokens.TEXT_MUTED), 0x80));
        out.fillRect(capX + 1, hintY + 10, capW - 2, 1, 0, Colors.withAlpha(0x000000, 0x40));
        out.text(keyLabel, capX + 5, hintY + 2, TextStyle.CHIP, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        out.text(word, wordX, hintY + 1, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
        if (!(dialogue.last() && !typing)) {
            float bob = motion ? (float) (Math.sin(now / 1800.0 * 2 * Math.PI) * 1.2) : 0;
            float cx = b.right() - PAD - 3;
            float cy = hintY + 4 + bob;
            int c = theme.color(ThemeTokens.ACCENT_TEXT);
            for (int i = -2; i <= 2; i++) {
                out.fillRect(cx + i, cy + 2 - Math.abs(i), 1, 1, 0, c);
            }
        }
        return l;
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
