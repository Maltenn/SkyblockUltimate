package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import java.util.EnumMap;
import java.util.Map;

/**
 * Where the vanilla HUD elements are, in GUI pixels, from the game's own layout rules and a few
 * measured facts ({@link State}). Pure arithmetic, so it is tested without the game; the platform
 * fills in the state.
 *
 * <p>An element that is not showing right now (no boss bar, no title, no effects) still gets the
 * rectangle it would have with one typical entry, so a widget placed against it stays where the
 * user put it instead of jumping to the screen edge. Elements that grow with content (boss bars,
 * effects, sidebar, hearts) move widgets attached to them as they grow.
 *
 * <p>The numbers follow vanilla's HUD code as of Minecraft 26.4; when Mojang moves an element,
 * this class is the one place to change. Sound subtitles are not measured and always use the
 * typical box.
 */
public final class VanillaLayout {
    /** Line height of the vanilla font. */
    static final int LINE = 9;
    /** Width used for text that is not showing, so attached widgets have a stable target. */
    static final int TYPICAL_ACTION_BAR_WIDTH = 120;
    /** An action bar this wide (the hotbar's width) is SkyBlock's line of health, defense and mana, there all the time. */
    static final int STATS_WIDTH = 182;
    static final int TYPICAL_TITLE_WIDTH = 50;
    static final int TYPICAL_SIDEBAR_WIDTH = 120;
    static final int TYPICAL_SIDEBAR_LINES = 10;
    /** From the screen's bottom to just over the action bar's row. */
    private static final int BOTTOM_ZONE = 76;
    /** The upper part of that zone, as a share of its height: the action bar's row and the held item's name, down to the bars. */
    static final float EMPTY_ROWS = 32f / BOTTOM_ZONE;

    /**
     * What the platform measured this tick. Widths are in unscaled GUI pixels; 0 means "not
     * showing".
     *
     * @param bossBars boss bars showing
     * @param sidebarLines lines on the sidebar, without its title (0: no sidebar)
     * @param sidebarWidth width of the widest sidebar line or title
     * @param chatWidth chat width setting in pixels before chat scale ({@code floor(setting * 280 + 40)})
     * @param chatHeight unfocused chat height in pixels before chat scale ({@code floor(setting * 160 + 20)})
     * @param chatScale chat scale setting, 0 to 1
     * @param beneficialEffects effect icons in the top row
     * @param harmfulEffects effect icons in the second row
     * @param heartRows rows of hearts, including absorption (1 for 20 health)
     * @param armor whether the armour row shows above the hearts
     * @param actionBarWidth width of the action bar text showing now
     * @param titleWidth width of the title text showing now, before its 4x scale
     * @param subtitleWidth width of the title's subtitle, before its 2x scale
     */
    public record State(int bossBars, int sidebarLines, int sidebarWidth, int chatWidth, int chatHeight,
            double chatScale, int beneficialEffects, int harmfulEffects, int heartRows, boolean armor,
            int actionBarWidth, int titleWidth, int subtitleWidth) {
        /** Default settings, nothing showing: what the layout is before a world is joined. */
        public static final State DEFAULT = new State(0, 0, 0, 320, 180, 1, 0, 0, 1, false, 0, 0, 0);
    }

    private VanillaLayout() {
    }

    public static Map<VanillaElement, Rect> compute(int w, int h, State s) {
        Map<VanillaElement, Rect> out = new EnumMap<>(VanillaElement.class);
        float left = w / 2f - 91;
        out.put(VanillaElement.HOTBAR, new Rect(left, h - 22, 182, 22));
        out.put(VanillaElement.EXPERIENCE_BAR, new Rect(left, h - 29, 182, 5));
        out.put(VanillaElement.HEALTH_AND_FOOD, healthAndFood(left, h, s));
        out.put(VanillaElement.BOSS_BAR, bossBars(w, Math.max(1, s.bossBars())));
        out.put(VanillaElement.SIDEBAR, sidebar(w, h, s));
        out.put(VanillaElement.STATUS_EFFECTS, effects(w, s));
        out.put(VanillaElement.CHAT, chat(h, s));
        int actionBar = s.actionBarWidth() > 0 ? s.actionBarWidth() : TYPICAL_ACTION_BAR_WIDTH;
        out.put(VanillaElement.ACTION_BAR, new Rect(w / 2f - actionBar / 2f, h - 72, actionBar, LINE));
        out.put(VanillaElement.TITLE, title(w, h, s));
        // Sound subtitles: bottom right, above the hotbar row; three typical lines.
        out.put(VanillaElement.SUBTITLES, new Rect(w - 104, h - 65, 102, 30));
        // The held item's name: one centred line between the bars and the action bar, in the hotbar's width.
        out.put(VanillaElement.HELD_ITEM_NAME, new Rect(left, h - 59, 182, 10));
        return Map.copyOf(out);
    }

    /**
     * The middle of the screen's bottom edge, from the hotbar up to the action bar's row: cards at their
     * default spot stay out of it whether or not every part shows, so nothing moves as they come and go.
     */
    public static Rect bottomZone(int w, int h) {
        return new Rect(w / 2f - 91, h - BOTTOM_ZONE, 182, BOTTOM_ZONE);
    }

    /** Hearts rows pack closer as they add up (vanilla: max(10 - (rows - 2), 3) apart), armour sits on top. */
    static Rect healthAndFood(float left, int h, State s) {
        int rows = Math.max(1, s.heartRows());
        int rowStep = Math.max(10 - (rows - 2), 3);
        float extra = (rows - 1) * rowStep + (s.armor() ? 10 : 0);
        return new Rect(left, h - 39 - extra, 182, 10 + extra);
    }

    /** Bars start at y 12 with their name 9 above, one every 19 pixels. */
    static Rect bossBars(int w, int bars) {
        return new Rect(w / 2f - 91, 3, 182, 14 + (bars - 1) * 19);
    }

    /** Vertically centred on a third of its height below the middle, 3 pixels from the right edge. */
    static Rect sidebar(int w, int h, State s) {
        int lines = s.sidebarLines() > 0 ? s.sidebarLines() : TYPICAL_SIDEBAR_LINES;
        int width = s.sidebarLines() > 0 ? Math.max(s.sidebarWidth(), 1) : TYPICAL_SIDEBAR_WIDTH;
        int height = lines * LINE;
        int bottom = h / 2 + height / 3;
        return new Rect(w - width - 5, bottom - height - LINE - 1, width + 4, height + LINE + 1);
    }

    /** 24-pixel icons from the top right, 25 apart: good effects in the first row, bad ones 26 lower. */
    static Rect effects(int w, State s) {
        int good = s.beneficialEffects();
        int bad = s.harmfulEffects();
        if (good + bad == 0) {
            good = 1;
        }
        int columns = Math.max(good, bad);
        float top = good > 0 ? 1 : 27;
        float bottom = bad > 0 ? 27 + 24 : 1 + 24;
        return new Rect(w - 25 * columns, top, 25 * columns - 1, bottom - top);
    }

    /** Bottom left, its bottom 40 pixels up (above the hotbar), drawn at the chat scale. */
    static Rect chat(int h, State s) {
        double scale = s.chatScale() > 0 ? s.chatScale() : 1;
        float width = (float) Math.ceil((s.chatWidth() + 12) * scale);
        float height = (float) Math.ceil(s.chatHeight() * scale);
        return new Rect(0, h - 40 - height, width, height);
    }

    /** The title at 4x scale 40 above the middle, the subtitle at 2x scale 10 below it. */
    static Rect title(int w, int h, State s) {
        int title = s.titleWidth() > 0 || s.subtitleWidth() > 0 ? s.titleWidth() : TYPICAL_TITLE_WIDTH;
        float width = Math.max(title * 4f, s.subtitleWidth() * 2f);
        float top = h / 2f - 40;
        float bottom = s.subtitleWidth() > 0 ? h / 2f + 28 : top + 36;
        return new Rect(w / 2f - width / 2, top, width, bottom - top);
    }
}
