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
 * Draws the NPC dialogue box (issue #179) in GUI pixels. Marc, 2026-12-30: it must never be in the way. So the box is
 * small and stands over the hotbar and its bars, which stay in sight, below the crosshair and beside the chat; where the
 * chat leaves no room there, it hangs from the top of the screen ({@link Place}). The world behind it is not darkened. It is
 * one box for everything an NPC says in a row: it grows by a row when there is more to say, and past four rows the text
 * moves up.
 *
 * <p>Parts, back to front: the lit sheet with an accent edge along its top; the portrait frame that breaks out above it
 * at the left (Hades); the name plate on the top edge in the signature gradient; the text; and on the top edge at the
 * right the key that closes it. When the game asks for an answer, the answers stand under the text, each with its key;
 * the text then has fewer rows, so that the box keeps its place under the crosshair. The platform draws the NPC's bust (its 3D skin, head and upper body, posed by {@link
 * PortraitIdle}) into {@link Layout#portrait()}, then {@link #paintPortraitOverlay} over it.
 */
public final class DialogueView {
    public static final float WIDTH = 270;
    /** From the screen's bottom to the box: over the hotbar, the bars, the held item's name and the action bar. */
    public static final float BOTTOM = 76;
    /** From the middle of the screen to the box at least: the crosshair and what it points at stay free. */
    static final float UNDER_CROSSHAIR = 16;
    /** The portrait frame, and the head inside it. */
    public static final float FRAME = 46;
    public static final float FACE = 40;
    static final float LINE = 12;
    static final float TEXT_TOP = 11;
    static final float TEXT_BOTTOM = 5;
    static final int MOST_ROWS = 4;
    /** One row of answers, and the gap over the first. */
    static final float ANSWER = 13;
    static final float ANSWER_GAP = 3;
    private static final int MOST_COLUMNS = 3;
    /** The name plate and the key stand this far over the box's top edge. */
    private static final float PLATE_RISE = 8;

    private DialogueView() {
    }

    /**
     * Where the box stands.
     *
     * @param left what the closed chat takes at the left: over the hotbar the box moves over a little, at most until it
     *     starts where the hotbar does
     * @param top where it hangs from the top of the screen, or below 0 for over the hotbar
     * @param right where the scoreboard begins, for a box that hangs beside it; 0 for none
     */
    public record Place(float left, float top, float right) {
        public static final Place OVER_HOTBAR = new Place(0, -1, 0);

        /**
         * @param chat how far the closed chat reaches over the screen
         * @param underBossBars where the boss bars end
         * @param scoreboard where the scoreboard begins at the right, or 0
         */
        public static Place beside(float chat, float underBossBars, float scoreboard, float screenWidth, float screenHeight) {
            Place over = new Place(chat > 0 ? chat + 2 : 0, -1, 0);
            boolean room = chat < Layout.of(screenWidth, screenHeight, over, 1).box().x()
                    && screenHeight / 2 >= BOTTOM + UNDER_CROSSHAIR + PLATE_RISE + height(MOST_ROWS);
            return room ? over : new Place(0, underBossBars + 5, scoreboard);
        }
    }

    /**
     * The screen as the box sees it when it is drawn {@code size} times as large: everything is placed on a screen of this
     * width and height, drawn at that size and moved down, so the box keeps its distance to hotbar, crosshair and chat.
     */
    public record Screen(float width, float height, float size, Place place) {
        /** With the place that {@link Place#beside} finds for a box of that size. */
        public static Screen of(float screenWidth, float screenHeight, float size, float chat, float underBossBars, float board) {
            Screen over = overHotbar(screenWidth, screenHeight, size);
            Place place = Place.beside(chat / size, underBossBars / size, board / size, over.width, over.height);
            // From the top nothing moves down, so there the middle of the screen is the real one.
            return new Screen(over.width, place.top() >= 0 ? screenHeight / size : over.height, size, place);
        }

        public static Screen overHotbar(float screenWidth, float screenHeight, float size) {
            float width = screenWidth / size;
            float height = 2 * ((screenHeight / 2 - BOTTOM) / size + BOTTOM);
            return new Screen(width, height, size, Place.OVER_HOTBAR);
        }

        /** How far everything moves down after it was made larger. */
        public float down() {
            return place.top() >= 0 ? 0 : BOTTOM * (1 - size);
        }

        /** Where that is on the real screen. */
        public Rect real(Rect at) {
            return new Rect(at.x() * size, at.y() * size + down(), at.width() * size, at.height() * size);
        }
    }

    private static float height(float rows) {
        return height(rows, 0);
    }

    private static float height(float rows, float below) {
        return Math.max(FRAME - PLATE_RISE + 3, TEXT_TOP + rows * LINE + below + TEXT_BOTTOM);
    }

    /** Rows of text that leave the crosshair free over so many pixels of answers. */
    static int most(Place place, float screenHeight, float below) {
        float free = screenHeight / 2 - UNDER_CROSSHAIR - PLATE_RISE - (place.top() >= 0 ? place.top() : BOTTOM);
        return Math.clamp((int) ((free - TEXT_TOP - TEXT_BOTTOM - below) / LINE), 1, MOST_ROWS);
    }

    /** How the answers stand: side by side when they are short, one below the other otherwise. */
    private static int columns(List<NpcDialogue.Answer> answers, float width, TextMeasurer measure) {
        float widest = 0;
        for (var answer : answers) {
            widest = Math.max(widest, cap(answer, measure) + 4 + measure.width(answer.label(), TextStyle.BODY) + 8);
        }
        for (int columns = Math.min(MOST_COLUMNS, answers.size()); columns > 1; columns--) {
            if (widest * columns <= width) {
                return columns;
            }
        }
        return answers.size() > 4 ? 2 : 1; // more rows would reach the crosshair
    }

    private static float cap(NpcDialogue.Answer answer, TextMeasurer measure) {
        return answer.key().isEmpty() ? 7 : Math.max(11, measure.width(answer.key(), TextStyle.CHIP) + 6);
    }

    private static float below(List<NpcDialogue.Answer> answers, float width, TextMeasurer measure) {
        return answers.isEmpty() ? 0 : ANSWER_GAP + ANSWER * Math.ceilDiv(answers.size(), columns(answers, width, measure));
    }

    /** Where each answer stands, in the order of the answers. */
    public static List<Rect> answers(Layout layout, List<NpcDialogue.Answer> answers, TextMeasurer measure) {
        if (answers.isEmpty()) {
            return List.of();
        }
        Rect t = layout.text();
        int columns = columns(answers, t.width(), measure);
        float w = t.width() / columns;
        float y = layout.box().bottom() - TEXT_BOTTOM - ANSWER * Math.ceilDiv(answers.size(), columns);
        List<Rect> places = new ArrayList<>();
        for (int i = 0; i < answers.size(); i++) {
            places.add(new Rect(t.x() + i % columns * w, y + i / columns * ANSWER, w, ANSWER));
        }
        return places;
    }

    /** How many characters of plain text the box holds at once. */
    public static int room(float screenWidth, TextMeasurer measure, Page page) {
        float letter = measure.width("the quick brown fox jumps over it", TextStyle.BODY) / 33;
        float width = Layout.of(screenWidth, 360, Place.OVER_HOTBAR, 1).text().width();
        // A little less: rows break at words.
        return Math.max(30, (int) (page.most * width / letter * 0.85f));
    }

    /**
     * Where the parts go on a screen of this size, in GUI pixels.
     *
     * @param frame the portrait frame, breaking out above the box
     * @param portrait where the head goes, inside the frame
     */
    public record Layout(Rect box, Rect frame, Rect portrait, Rect text) {
        /** @param rows rows of text, also between two whole numbers while the box grows */
        public static Layout of(float screenWidth, float screenHeight, Place place, float rows) {
            return of(screenWidth, screenHeight, place, rows, 0);
        }

        public static Layout of(float screenWidth, float screenHeight, Place place, Page page) {
            return of(screenWidth, screenHeight, place, page.shown, page.below);
        }

        /** @param below what the answers take under the text */
        private static Layout of(float screenWidth, float screenHeight, Place place, float rows, float below) {
            float w = Math.min(WIDTH, screenWidth - 8);
            float middle = (screenWidth - w) / 2;
            float x = Math.round(Math.clamp(place.left(), middle,
                    Math.max(middle, Math.min(screenWidth / 2 - 91, screenWidth - w - 4))));
            if (place.right() > 0) {
                x = Math.round(Math.clamp(place.right() - 4 - w, Math.min(4, x), x));
            }
            float h = height(rows, below);
            // Over the hotbar it grows upwards, from the top downwards: the portrait stays where it is.
            boolean hangs = place.top() >= 0;
            float y = hangs ? place.top() + PLATE_RISE : screenHeight - BOTTOM - h;
            Rect box = new Rect(x, y, w, h);
            Rect frame = new Rect(x + 6, hangs ? place.top() : box.bottom() - 3 - FRAME, FRAME, FRAME);
            float inset = (FRAME - FACE) / 2;
            Rect face = new Rect(frame.x() + inset, frame.y() + inset, FACE, FACE);
            float tx = frame.right() + 9;
            return new Layout(box, frame, face, new Rect(tx, box.y() + TEXT_TOP, x + w - 9 - tx,
                    h - TEXT_TOP - TEXT_BOTTOM - below));
        }

        /** All of it: the box with what stands out above it. */
        public Rect all() {
            return new Rect(box.x(), box.y() - PLATE_RISE, box.width(), box.height() + PLATE_RISE).union(frame);
        }
    }

    /** The text in rows, and how far the box has grown and moved up. One for each box on screen. */
    public static final class Page {
        private static final double EASE_MS = 70;
        private String text = "";
        private float width;
        /** How wide the text is in the font it was broken for: another look brings another font. */
        private float drawn;
        private List<String> rows = List.of();
        private float shown = 1;
        private float top;
        private float below;
        private int most = MOST_ROWS;
        /** Only the last sentences stand here. */
        private boolean question;
        private int typed;
        private int hover = -1;
        private double at = Double.NEGATIVE_INFINITY;

        /** Brings the page up to {@code now}. A page not drawn for a moment starts at its place, without growing. */
        void update(NpcDialogue dialogue, Place place, float screenHeight, float textWidth, TextMeasurer measure, double now,
                boolean motion) {
            float targetBelow = DialogueView.below(dialogue.answers(), textWidth, measure);
            int before = most;
            most = targetBelow == 0 ? MOST_ROWS : most(place, screenHeight, targetBelow);
            float wide = measure.width(dialogue.text(), TextStyle.BODY);
            if (!dialogue.text().equals(text) || textWidth != width || wide != drawn || most != before) {
                text = dialogue.text();
                width = textWidth;
                drawn = wide;
                rows = page(text, width, measure);
                question = false;
                if (targetBelow > 0 && rows.size() > most) {
                    question(measure);
                }
            }
            typed = question ? Integer.MAX_VALUE : dialogue.typedChars(now);
            int used = 1;
            for (int i = 0, start = 0; i < rows.size() && start < typed; start += rows.get(i++).length()) {
                used = i + 1;
            }
            float target = Math.min(used, most);
            float targetTop = Math.max(0, used - most);
            double passed = now - at;
            at = now;
            float step = !motion || passed > 500 || passed < 0 ? 1 : (float) (1 - Math.exp(-passed / EASE_MS));
            shown = near(shown + (target - shown) * step, target);
            top = near(top + (targetTop - top) * step, targetTop);
            below = near(below + (targetBelow - below) * step, targetBelow);
        }

        /** The answers leave no room for all of it: as many of the last sentences as fit, since the question comes last. */
        private void question(TextMeasurer measure) {
            for (int i = 1; i < text.length(); i++) {
                char at = text.charAt(i);
                if (at == '\n' || at == ' ' && ".!?".indexOf(text.charAt(i - 1)) >= 0) {
                    List<String> last = page(text.substring(i + 1), width, measure);
                    if (last.size() <= most && !last.getFirst().isBlank()) {
                        rows = last;
                        question = true;
                        return;
                    }
                }
            }
        }

        private static float near(float value, float target) {
            return Math.abs(value - target) < 0.02f ? target : value;
        }

        /** Rows the box is tall now. */
        float shown() {
            return shown;
        }

        /** The answer under the mouse, or -1. */
        public void hover(int answer) {
            hover = answer;
        }
    }

    /** The rows of a text whose lines may end in line breaks; each break counts as the last character of its row. */
    static List<String> page(String text, float width, TextMeasurer measure) {
        List<String> rows = new ArrayList<>();
        String[] parts = text.split("\n", -1);
        for (int i = 0; i < parts.length; i++) {
            rows.addAll(wrap(parts[i], width, measure));
            if (i < parts.length - 1) {
                rows.set(rows.size() - 1, rows.getLast() + " ");
            }
        }
        return rows;
    }

    /**
     * Draws the box.
     *
     * @param keyLabel the name of the key that closes it, as bound (default "Enter")
     * @param now UI milliseconds, for typing and growing
     * @param motion false with reduced motion: no growing
     */
    public static Layout paint(Painter out, Theme theme, TextMeasurer measure, NpcDialogue dialogue, Page page,
            float screenWidth, float screenHeight, Place place, String keyLabel, double now, boolean motion) {
        float textWidth = Layout.of(screenWidth, screenHeight, place, 1).text().width();
        page.update(dialogue, place, screenHeight, textWidth, measure, now, motion);
        Layout l = Layout.of(screenWidth, screenHeight, place, page);
        Rect b = l.box();
        float radius = theme.number(ThemeTokens.RADIUS_LARGE, 6);
        int accent = theme.color(ThemeTokens.ACCENT);
        int sunken = theme.color(ThemeTokens.SURFACE_SUNKEN);

        // The sheet: float shadow, lit fill with grain, a soft accent light from the portrait's
        // side, the signature highlight, then a bright accent edge along the top that fades right.
        Surfaces.floating(out, theme, Surfaces.Kind.SURFACE, b.x(), b.y(), b.width(), b.height(), radius,
                Colors.withAlpha(theme.color(ThemeTokens.SURFACE), 0xFF)); // opaque: the world stays out of the text
        out.radialLight(l.frame().centerX(), b.y() + 8, 110, Math.min(50, b.height()), Colors.withAlpha(accent, 0x24));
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

        // The text. Wrapped as a whole, so words never jump to the next row while they are typed.
        Rect t = l.text();
        int before = page.typed;
        out.pushClip(t.x(), t.y() - 2, t.width() + 4, t.height() + 3);
        for (int i = 0; i < page.rows.size() && before > 0; i++) {
            String row = page.rows.get(i);
            float y = t.y() + (i - page.top) * LINE;
            if (y > t.y() - LINE) {
                out.text(row.substring(0, Math.min(row.length(), before)), t.x(), y, TextStyle.BODY,
                        theme.color(ThemeTokens.TEXT), TextShadow.NONE);
            }
            before -= row.length();
        }
        out.popClip();

        if (page.below > 0 && !dialogue.answers().isEmpty()) {
            out.pushClip(t.x() - 3, b.bottom() - TEXT_BOTTOM - page.below, t.width() + 6, page.below + 2);
            var places = answers(l, dialogue.answers(), measure);
            for (int i = 0; i < places.size(); i++) {
                answer(out, theme, measure, dialogue.answers().get(i), places.get(i), i == page.hover);
            }
            out.popClip();
        }

        // The name plate on the top edge: the signature gradient, the name in caps on it.
        float keyLeft = closeKey(out, theme, measure, keyLabel, b.right() - 7, b.y() - PLATE_RISE + 1);
        float plateX = t.x() - 3;
        String name = fit(dialogue.speaker().toUpperCase(Locale.ROOT), keyLeft - 6 - plateX - 16, TextStyle.CARD_TITLE, measure);
        float plateW = measure.width(name, TextStyle.CARD_TITLE) + 16;
        float plateH = 15;
        float plateY = b.y() - PLATE_RISE;
        float pr = Math.min(theme.number(ThemeTokens.RADIUS, 4), 3);
        out.shadow(plateX, plateY, plateW, plateH, pr, 4, 1, Colors.withAlpha(theme.color(ThemeTokens.SHADOW), 0x60));
        Surfaces.signatureFill(out, theme, plateX, plateY, plateW, plateH, pr);
        if (Surfaces.blocky(theme)) {
            out.strokeRect(plateX - 1, plateY - 1, plateW + 2, plateH + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
            Surfaces.bevel(out, theme, plateX, plateY, plateW, plateH, false);
        }
        out.fillRect(plateX + pr, plateY, plateW - 2 * pr, 1, 0, 0x38FFFFFF); // lit top lip
        out.text(name, plateX + 8, plateY + Math.round((plateH - measure.lineHeight(TextStyle.CARD_TITLE)) / 2),
                TextStyle.CARD_TITLE, theme.color(ThemeTokens.TEXT_ON_ACCENT), TextShadow.NONE);
        return l;
    }

    /** One answer: its key as a small cap, then its words. */
    private static void answer(Painter out, Theme theme, TextMeasurer measure, NpcDialogue.Answer answer, Rect at, boolean hover) {
        float cap = cap(answer, measure);
        float r = Math.min(theme.number(ThemeTokens.RADIUS_SMALL, 3), 2);
        int lit = theme.color(answer.again() ? ThemeTokens.WARNING : ThemeTokens.ACCENT_TEXT);
        if (hover) {
            out.fillRect(at.x() - 2, at.y(), at.width() - 1, ANSWER - 1, r, Colors.withAlpha(theme.color(ThemeTokens.ACCENT), 0x50));
        }
        if (answer.key().isEmpty()) {
            out.fillRect(at.x() + 2, at.y() + 5, 3, 3, 0, lit);
        } else {
            out.fillRect(at.x(), at.y() + 1, cap, 11, r, Colors.withAlpha(lit, 0x30));
            out.strokeRect(at.x(), at.y() + 1, cap, 11, 1, r, Colors.withAlpha(lit, 0xB0));
            out.text(answer.key(), at.x() + (cap - measure.width(answer.key(), TextStyle.CHIP)) / 2,
                    at.y() + 1 + Math.round((11 - measure.lineHeight(TextStyle.CHIP)) / 2), TextStyle.CHIP,
                    theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        }
        String words = answer.again() ? "Again: " + answer.label() : answer.label();
        out.text(fit(words, at.width() - cap - 8, TextStyle.BODY, measure), at.x() + cap + 4,
                at.y() + Math.round((ANSWER - measure.lineHeight(TextStyle.BODY)) / 2), TextStyle.BODY,
                answer.again() ? lit : theme.color(ThemeTokens.TEXT), TextShadow.NONE);
    }

    private static String fit(String name, float width, TextStyle style, TextMeasurer measure) {
        String out = name;
        while (out.length() > 4 && measure.width(out, style) > width) {
            out = out.substring(0, out.length() - 2).strip() + "…";
        }
        return out;
    }

    /** How the theme draws the portrait: lit (Overhaul), flat pixel steps (Lite), or vanilla's plain well. */
    enum PortraitStyle {
        LIT, PIXEL, VANILLA;

        static PortraitStyle of(Theme theme) {
            if (Surfaces.pixel(theme)) {
                return PIXEL;
            }
            // Square corners say nothing since round 8: Overhaul is blocky and lit.
            if (!Surfaces.blocky(theme) && theme.number(ThemeTokens.RADIUS, 4) <= 0) {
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
                // Round 7, Marc: the glow was too faint. The head covers the light's centre, so
                // what reads is the halo around it: a wide accent bloom and a lighter core just
                // larger than the head, clipped to the well, bright enough to rim a dark skin.
                float cx = p.centerX() + 3;
                float cy = p.y() + p.height() * 0.32f;
                out.pushClip(p.x(), p.y(), p.width(), p.height());
                out.fillGradient(p.x(), p.y(), p.width(), p.height(), 0, Colors.withAlpha(accent, 0x30),
                        Colors.withAlpha(accent, 0x10), 0.6f, Colors.withAlpha(sunken, 0));
                out.radialLight(cx, cy, 40, 36, Colors.withAlpha(accent, 0x90));
                out.radialLight(cx, cy, 30, 27, Colors.withAlpha(theme.color(ThemeTokens.ACCENT_TEXT), 0x70));
                out.popClip();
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

    /** The key that closes the box, as a key cap with a cross on it, ending at {@code right}. Returns its left edge. */
    private static float closeKey(Painter out, Theme theme, TextMeasurer measure, String label, float right, float y) {
        float w = measure.width(label, TextStyle.CHIP) + 19;
        float x = right - w;
        float r = Math.min(theme.number(ThemeTokens.RADIUS_SMALL, 3), 3);
        if (Surfaces.blocky(theme)) {
            Surfaces.control(out, theme, Surfaces.Kind.RAISED, x, y, w, 14, 2, 0, theme.color(ThemeTokens.SURFACE_RAISED));
        } else {
            out.fillRect(x, y + 1, w, 12, r, Colors.withAlpha(0x000000, 0x70)); // the key's depth
            Surfaces.fill(out, theme, Surfaces.Kind.RAISED, x, y, w, 12, r, theme.color(ThemeTokens.SURFACE_RAISED));
            out.strokeRect(x, y, w, 12, 1, r, Colors.withAlpha(theme.color(ThemeTokens.TEXT_MUTED), 0x90));
            out.fillRect(x + r, y + 1, w - 2 * r, 1, 0, 0x22FFFFFF);
        }
        out.text(label, x + 5, y + Math.round((12 - measure.lineHeight(TextStyle.CHIP)) / 2), TextStyle.CHIP,
                theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        cross(out, right - 8, y + 3, theme.color(ThemeTokens.ACCENT_TEXT));
        return x;
    }

    /** A 5 x 5 cross centred at {@code cx}. */
    private static void cross(Painter out, float cx, float y, int argb) {
        for (int i = -2; i <= 2; i++) {
            out.fillRect(cx + i, y + 3 + i, 1, 1, 0, argb);
            out.fillRect(cx + i, y + 3 - i, 1, 1, 0, argb);
        }
    }

    /** Splits a line into rows no wider than {@code width}, at spaces (a word longer than a row stays whole). */
    public static List<String> wrap(String text, float width, TextMeasurer measure) {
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
