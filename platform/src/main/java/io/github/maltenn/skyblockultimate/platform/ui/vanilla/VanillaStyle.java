package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyInfo;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.ListEditor;
import io.github.maltenn.skyblockultimate.api.ui.Symbols;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.setting.ScopedRows;
import io.github.maltenn.skyblockultimate.domain.tab.TabChoice;
import io.github.maltenn.skyblockultimate.core.ui.CardEffect;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.TextEdge;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.board.BoardLook;
import io.github.maltenn.skyblockultimate.platform.menu.SkyblockMenus;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Our look on the game's own UI (design-language.md 9.6 to 9.10): tooltips, the chat backing, the
 * tab list, the scoreboard, the boss bar and the server colour table on chat and the action bar.
 * The feature {@code appearance.game_ui} (in the Appearance module) carries a switch for each
 * area; switching the feature off leaves the game's UI untouched.
 *
 * <p>The hooks are optional mixins (the mixin config is not required and every injector has
 * {@code require = 0}); each area that throws switches itself off for the session and the vanilla
 * drawing runs instead, so a broken hook never breaks the game's UI. Client thread only.
 */
public final class VanillaStyle {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    public static final Setting<Boolean> TOOLTIPS = Setting.toggle("appearance.game_ui.tooltips", true);
    public static final Setting<Boolean> CHAT = Setting.toggle("appearance.game_ui.chat", true);
    public static final Setting<Boolean> TAB_LIST = Setting.toggle("appearance.game_ui.tab_list", true);
    /** How the list is laid out: players and sections in two halves, a strip down the left edge, or three large numbers. */
    public static final Setting<String> TAB_DESIGN = Setting.choice("appearance.game_ui.tab_design", "halves", "halves",
            "strip", "numbers").onlyIf(TAB_LIST);
    /** Hypixel's tab list header and footer (ads, store links): hidden by default (9.8). */
    public static final Setting<Boolean> TAB_HEADER = Setting.toggle("appearance.game_ui.tab_header", false);
    /**
     * Which sections of the player list show and in what order ({@link TabChoice} rows, with a list of its own for
     * some islands). Empty is the list as {@code TabSheet} sorts it.
     */
    public static final Setting<String> TAB_SECTIONS = Setting.text("appearance.game_ui.tab_sections", "").main();
    /** A player's line: everything Hypixel sends after the name (emblems, profile marks), or the name alone. */
    public static final Setting<String> TAB_NAMES = Setting.choice("appearance.game_ui.tab_names", "full", "full", "name");
    public static final Setting<Boolean> TAB_LEVELS = Setting.toggle("appearance.game_ui.tab_levels", true);
    public static final Setting<Boolean> TAB_HEADS = Setting.toggle("appearance.game_ui.tab_heads", true);
    /** Tight rows and columns, for a list that covers less of the screen. */
    public static final Setting<Boolean> TAB_NARROW = Setting.toggle("appearance.game_ui.tab_narrow", false);
    /** The side the players stand on. */
    public static final Setting<String> TAB_PLAYERS = Setting.choice("appearance.game_ui.tab_players", "left", "left", "right")
            .onlyIf(TAB_DESIGN, "halves");
    /** The scoreboard as a HUD card; off is "vanilla scoreboard" (9.9). */
    public static final Setting<Boolean> SCOREBOARD = Setting.toggle("appearance.game_ui.scoreboard", true);
    /** Hypixel's "SKYBLOCK" title over the scoreboard: hidden by default. */
    public static final Setting<Boolean> SCOREBOARD_TITLE = Setting.toggle("appearance.game_ui.scoreboard_title", false);
    /** The server's website line and the lobby id on the scoreboard: hidden by default. */
    public static final Setting<Boolean> SCOREBOARD_SERVER = Setting.toggle("appearance.game_ui.scoreboard_server", false);
    /** How the scoreboard is drawn: the designs Marc kept (rounds 12 and 13), the same in every look. */
    public static final Setting<String> SCOREBOARD_STYLE = Setting.choice("appearance.game_ui.scoreboard_style",
            BoardLook.RECEIPT.id(), Arrays.stream(BoardLook.values()).map(BoardLook::id).toArray(String[]::new));
    /** The items on the scoreboard, beside the place and the money. */
    public static final Setting<Boolean> SCOREBOARD_ICONS = Setting.toggle("appearance.game_ui.scoreboard_icons", true);
    /** A currency with a symbol of its own shows that alone, on the scoreboard, the player list and every card. */
    public static final Setting<Boolean> SYMBOLS_ONLY = Setting.toggle("appearance.game_ui.symbols_only", false);
    /** The boxes item tooltips are drawn in: Overhaul's, Lite's or the game's. */
    public static final Setting<String> TOOLTIP_SKIN = Setting.choice("appearance.tooltip.skin", "modern", "modern",
            "lite", "vanilla");
    /** What moves on an item's card. */
    public static final Setting<String> TOOLTIP_EFFECT = Setting.choice("appearance.tooltip.effect",
            CardEffect.EMBERS.id(), Arrays.stream(CardEffect.values()).map(CardEffect::id).toArray(String[]::new));
    /** How strongly the header takes the rarity's colour, in percent. */
    public static final Setting<Long> TOOLTIP_HEADER = Setting.wholeNumber("appearance.tooltip.header", 46, 0, 100);
    /** Every enchantment at once, or the best few with the rest on Ctrl. */
    public static final Setting<String> TOOLTIP_ENCHANTS = Setting.choice("appearance.tooltip.enchants", "best", "best",
            "all");
    /** The experience bar: carved like our health and mana bars, or the game's own (round 17). */
    public static final Setting<String> XP_BAR = Setting.choice("appearance.game_ui.xp_bar", "matching", "game", "matching");
    /** The hotbar: one block like the cards with a bright selected slot, or the game's own (round 17). */
    public static final Setting<String> HOTBAR = Setting.choice("appearance.game_ui.hotbar", "slab", "game", "slab");
    public static final Setting<Boolean> BOSS_BAR = Setting.toggle("appearance.game_ui.boss_bar", true);
    /** Where a boss bar's name and value stand: over a thin bar, or on a taller one. */
    public static final Setting<String> BOSS_BAR_DESIGN = Setting.choice("appearance.game_ui.boss_bar_design", "above",
            "above", "inside").onlyIf(BOSS_BAR);
    /**
     * The potion effect icons on the HUD and the effect boxes beside the inventory (round 5, Marc:
     * "potion effects never displayed"): off by default in every look, Classic included.
     */
    public static final Setting<Boolean> POTION_EFFECTS = Setting.toggle("appearance.game_ui.potion_effects", false);
    /** Skips the server colour table everywhere (2.7). */
    public static final Setting<Boolean> ORIGINAL_COLORS = Setting.toggle("appearance.game_ui.original_colors", false);

    /** The F3 screen: a small board with what a player looks up, or the game's own. */
    public static final Setting<String> F3 = Setting.choice("appearance.game_ui.f3", "clean", "clean", "game");
    /** Everything the game knows beside that board, as while Shift is held. Shift + Ctrl turns it. */
    public static final Setting<Boolean> F3_ALL = Setting.toggle("appearance.game_ui.f3_all", false).onlyIf(F3, "clean");

    static final Id FEATURE = Id.of("appearance.game_ui");
    private static final List<Setting<?>> SETTINGS = List.of(TOOLTIPS, CHAT, TAB_LIST, TAB_DESIGN, TAB_HEADER, TAB_SECTIONS, TAB_NAMES,
            TAB_LEVELS, TAB_HEADS, TAB_NARROW, TAB_PLAYERS, SCOREBOARD,
            SCOREBOARD_STYLE, SCOREBOARD_ICONS, SYMBOLS_ONLY, TOOLTIP_SKIN, TOOLTIP_EFFECT, TOOLTIP_HEADER, TOOLTIP_ENCHANTS, SCOREBOARD_TITLE, SCOREBOARD_SERVER, BOSS_BAR,
            BOSS_BAR_DESIGN, XP_BAR, HOTBAR, POTION_EFFECTS, ORIGINAL_COLORS, F3, F3_ALL);

    /** The areas, each switched by its setting and off for the session after a failure. */
    public enum Area {
        TOOLTIPS, CHAT, TAB_LIST, SCOREBOARD, BOSS_BAR, ACTION_BAR, XP_BAR, HOTBAR, F3
    }

    private static final Identifier XP_SPRITE = Identifier.withDefaultNamespace("hud/experience_bar_background");
    private static final Identifier HOTBAR_SPRITE = Identifier.withDefaultNamespace("hud/hotbar");

    private static HudHost host;
    private static Settings settings;
    private static SkyblockState state;
    private static boolean active;
    private static final boolean[] BROKEN = new boolean[Area.values().length];
    private static final MinecraftPainter PAINTER = new MinecraftPainter();

    private VanillaStyle() {
    }

    /** The feature that switches our look on the game's UI on and off. */
    public static FeatureDescriptor feature(Supplier<HudHost> hud) {
        Feature feature = context -> {
            host = hud.get();
            settings = context.service(Settings.class);
            state = context.service(SkyblockState.class);
            PAINTER.setAmbient(host.ambient());
            active = true;
            context.own(() -> active = false);
            symbols(settings.get(SYMBOLS_ONLY));
            context.own(settings.onChange(SYMBOLS_ONLY, VanillaStyle::symbols));
            context.own(() -> symbols(false));
            TabSectionList list = new TabSectionList(settings, context.service(SkyblockState.class));
            context.own(context.service(ModCommands.class).add(FEATURE, "tablist",
                    new TabListCommand(settings, list, context.service(ListEditor.class))));
        };
        return new FeatureDescriptor(FEATURE, Scope.always(), RulesRating.SAFE, true, () -> feature, () -> SETTINGS);
    }

    private static void symbols(boolean only) {
        Symbols.only(only);
        host.runtime().invalidateAll();
    }

    /** You and, once Hypixel said who is in it, your party, by name. Asks nobody. */
    static Set<String> company() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.getConnection() == null) {
            return Set.of();
        }
        Set<String> out = new HashSet<>();
        out.add(client.player.getGameProfile().name());
        if (state != null) {
            state.party().filter(PartyInfo::inParty).ifPresent(party -> party.members().forEach(member -> {
                var info = client.getConnection().getPlayerInfo(UUID.fromString(member.uuid()));
                if (info != null) {
                    out.add(info.getProfile().name());
                }
            }));
        }
        return out;
    }

    /** Whether an area is drawn in our style now. */
    public static boolean on(Area area) {
        if (!active || host == null || settings == null || BROKEN[area.ordinal()]) {
            return false;
        }
        return switch (area) {
            case TOOLTIPS -> settings.get(TOOLTIPS) && !SkyblockMenus.theirs(Minecraft.getInstance().gui.screen());
            case CHAT -> settings.get(CHAT);
            case TAB_LIST -> settings.get(TAB_LIST);
            case SCOREBOARD -> settings.get(SCOREBOARD);
            case BOSS_BAR -> settings.get(BOSS_BAR);
            case ACTION_BAR -> true;
            case XP_BAR -> "matching".equals(settings.get(XP_BAR)) && !ServerArt.replaces(XP_SPRITE);
            case HOTBAR -> "slab".equals(settings.get(HOTBAR)) && !ServerArt.replaces(HOTBAR_SPRITE);
            case F3 -> "clean".equals(settings.get(F3));
        };
    }

    /**
     * Whether the game's potion effect icons and boxes are hidden now: unless the player turned
     * Potion effects on. Independent of the look and the theme. Before the settings load, the game
     * draws them as always.
     */
    public static boolean effectsHidden() {
        return settings != null && !settings.get(POTION_EFFECTS);
    }

    /** Whether the server colour table applies (our look is on and Original server colours is off). */
    public static boolean remapColors() {
        return active && settings != null && !settings.get(ORIGINAL_COLORS)
                && !"vanilla".equals(settings.get(Appearance.THEME));
    }

    /** The edge the player chose for text over the world. */
    static TextEdge edge() {
        return settings == null ? TextEdge.NONE : TextEdge.of(settings.get(Appearance.TEXT_EDGE));
    }

    /** The theme item tooltips are drawn in: the look's, or the one the player gave them. */
    static Theme tooltipTheme() {
        return settings == null ? theme() : Appearance.skin(settings, TOOLTIP_SKIN);
    }

    private static String tabSaved;
    private static String tabIsland;
    private static TabChoice tabChoice = TabChoice.NONE;

    /** The island a list of its own is saved under; empty outside SkyBlock. */
    static String island() {
        String island = host == null ? null : host.island();
        if (island == null) {
            return "";
        }
        String id = io.github.maltenn.skyblockultimate.api.skyblock.Islands.id(island);
        return ScopedRows.valid(id) ? id : "";
    }

    /** The player's sections for the island they are on; read again only when the setting or the island changes. */
    static TabChoice tabChoice() {
        if (settings == null) {
            return TabChoice.NONE;
        }
        String saved = settings.get(TAB_SECTIONS);
        if (saved.isEmpty()) {
            return TabChoice.NONE;
        }
        String island = island();
        if (!saved.equals(tabSaved) || !island.equals(tabIsland)) {
            tabSaved = saved;
            tabIsland = island;
            tabChoice = TabChoice.of(ScopedRows.rows(saved, island));
        }
        return tabChoice;
    }

    static <T> T choice(Setting<T> setting) {
        return settings == null ? setting.defaultValue() : settings.get(setting);
    }

    static boolean setting(Setting<Boolean> setting) {
        return settings != null && settings.get(setting);
    }

    /** The HUD's current theme (accent and opacity choices applied). */
    static Theme theme() {
        return host == null ? Themes.MODERN : host.runtime().theme();
    }

    static MinecraftPainter painter() {
        return PAINTER;
    }

    static HudHost host() {
        return host;
    }

    private static final long[] DRAWN = new long[Area.values().length];

    /** Counts a frame an area was drawn in our style (for {@code /sbu status} and the game test). */
    static void drawn(Area area) {
        DRAWN[area.ordinal()]++;
    }

    /** Frames an area was drawn in our style since the game started. */
    public static long frames(Area area) {
        return DRAWN[area.ordinal()];
    }

    /** Whether an area switched itself off after an error. */
    public static boolean broken(Area area) {
        return BROKEN[area.ordinal()];
    }

    /** Switches an area off for the session after it threw, so vanilla draws it from now on. */
    public static void fail(Area area, Throwable error) {
        if (!BROKEN[area.ordinal()]) {
            BROKEN[area.ordinal()] = true;
            LOG.error("Skyblock Ultimate could not restyle the {}; the game draws it from now on", area, error);
        }
    }

    /** The server colour for a named colour, or {@code rgb} unchanged when the table is off. */
    static int color(int rgb, ServerColors.Where where) {
        return remapColors() ? ServerColors.map(rgb, theme(), where) : rgb;
    }
}
