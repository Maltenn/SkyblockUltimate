package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.hud.CardLook;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPage;
import io.github.maltenn.skyblockultimate.core.hud.Season;
import io.github.maltenn.skyblockultimate.core.hud.Dock;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.HighContrast;
import io.github.maltenn.skyblockultimate.core.ui.SafeColors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextEdge;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The look of the HUD, chosen by the player and applied live: theme, accent colour, how see-through
 * HUD cards are (or no card at all), the font (Oxanium or the game font), ambient colour motion and
 * reduced motion (docs/design-system.md, "Appearance settings"; design-language.md sections 2.3,
 * 2.5, 3.2, 7 and 7.1). Listed in {@code /sbu settings} as the module "Appearance"; switching the
 * feature off returns to the built-in {@code modern} look.
 */
public final class Appearance {
    private Appearance() {
    }

    /**
     * The look (docs/themes.md): {@code overhaul}, {@code lite} or {@code classic}. Choosing one
     * applies its Appearance preset ({@link Looks}); the code keeps reading the settings below.
     */
    public static final Setting<String> LOOK = Setting.choice("appearance.look", "overhaul", Looks.LEVELS.toArray(String[]::new));
    /** {@code modern} (Overhaul), {@code lite} (the calm, flat version) or {@code vanilla} (Classic). */
    public static final Setting<String> THEME = Setting.choice("appearance.style.theme", "modern", "modern", "lite",
            "vanilla");
    /**
     * {@code indigo} {@code #7C74FF} (the default), {@code blue} {@code #6E8BFF} and {@code violet} {@code #9472FF}; {@code tide},
     * {@code moss} and {@code graphite} (round 17) turn the panels too.
     */
    public static final Setting<String> ACCENT = Setting.choice("appearance.style.accent", Themes.DEFAULT_ACCENT.name(),
            Themes.ACCENTS.stream().map(Themes.Accent::name).toArray(String[]::new));
    /**
     * HUD card and scoreboard opacity in percent, the border included. The contrast test measures at 80
     * (hud_opacity_min); the text edge carries the text below that.
     */
    public static final Setting<Long> CARD_OPACITY = Setting.wholeNumber("appearance.style.card_opacity", 71, 0, 100);
    /** HUD text straight over the world with the game's shadow and no card. Hard to read over snow. */
    public static final Setting<Boolean> TEXT_ONLY = Setting.toggle("appearance.style.text_only", false);
    /** How a HUD card is arranged ({@link CardLook}). */
    public static final Setting<String> CARD_LOOK = Setting.choice("appearance.style.card_look", "badge", "badge", "line",
            "ring", "number", "tiles", "bare");
    /** How dark a shadow cards without a panel cast on the world, in percent. */
    public static final Setting<Long> DROP_SHADOW = Setting.wholeNumber("appearance.style.drop_shadow", 60, 0, 100)
            .onlyIf(CARD_LOOK, "bare");
    /**
     * How the cards at the top left and right stand (round 17, {@link io.github.maltenn.skyblockultimate.core.hud.Dock}):
     * {@code docked}, one column a side whose touching cards are one panel, or {@code free}, each on its own.
     */
    public static final Setting<String> HUD_RHYTHM = Setting.choice("appearance.style.hud_rhythm", "docked", "docked", "free");
    /** One size for all cards, in percent; the HUD editor's own control sets it too. */
    public static final Setting<Long> CARD_SIZE = Setting.wholeNumber("appearance.style.card_size", 100, 50, 200);
    /** The docked columns' widths in GUI pixels; the game's font is wider than Oxanium. */
    private static final Dock.Widths SMOOTH_DOCK = new Dock.Widths(122, 142, 122);
    private static final Dock.Widths GAME_DOCK = new Dock.Widths(134, 148, 134);
    /** The edge on text over the world: HUD cards, the scoreboard and chat. */
    public static final Setting<String> TEXT_EDGE = Setting.choice("appearance.style.text_edge", TextEdge.BOTH.id(),
            Arrays.stream(TextEdge.values()).map(TextEdge::id).toArray(String[]::new));
    /** The blocks menus are drawn in where Menu look is on: Overhaul's or Lite's. */
    public static final Setting<String> MENU_SKIN = Setting.choice("appearance.style.menu_skin", "modern", "modern", "lite");
    /** {@code smooth}: Oxanium at the exact screen size (the default); {@code game}: the game's pixel font. */
    public static final Setting<String> FONT = Setting.choice("appearance.style.font", "smooth", "smooth", "game");
    /**
     * A way over the ground: {@code dots} on it, solid where the player walked and hollow elsewhere, {@code line}, or
     * {@code pickup} for dots in the air that the player picks up on the way (Marc, 2026-12-29).
     */
    public static final Setting<String> GUIDE_LINE = Setting.choice("appearance.style.guide_line", "dots", "dots", "line", "pickup");
    /**
     * What a dot picked up sounds like: a key of our {@code typing} sound (Marc, 2026-12-29), a click with a soft
     * {@code note}, only the {@code click}, or nothing. It plays whether or not typing itself makes a sound.
     */
    public static final Setting<String> TRAIL_SOUND = Setting.choice("appearance.sounds.trail", "light", "light", "clean", "wood", "off")
            .onlyIf(GUIDE_LINE, "pickup");
    /** The slow colour loops of section 7.1 (the drifting signature gradient). Reduce motion stops them too. */
    public static final Setting<Boolean> AMBIENT_MOTION = Setting.toggle("appearance.style.ambient_motion", true);
    public static final Setting<Boolean> REDUCE_MOTION = Setting.toggle("appearance.style.reduce_motion", false);
    /** How everything of ours moves: a {@link MotionStyle}. Reduce motion is stronger than any of them. */
    public static final Setting<String> MOTION = Setting.choice("appearance.style.motion", MotionStyle.SLIDE.id(),
            Arrays.stream(MotionStyle.values()).map(MotionStyle::id).toArray(String[]::new));
    /** Colour-blind safe colours for good, soon, bad and information (docs/accessibility.md). */
    public static final Setting<Boolean> SAFE_COLORS = Setting.toggle("appearance.style.safe_colors", false);
    /**
     * Our look on the inventory, vanilla containers and SkyBlock chest menus (sections 9.4 and
     * 9.5). Off is "Use pack menus": the vanilla textures, or a resource pack's, come back.
     */
    public static final Setting<Boolean> MENU_LOOK = Setting.toggle("appearance.style.menu_look", true);
    /** Shows the filler panes that confirmed SkyBlock menus otherwise hide. */
    public static final Setting<Boolean> FILLER_PANES = Setting.toggle("appearance.style.filler_panes", false);
    /** The rarity tint at the bottom of a slot's well, for items with a known tier. */
    public static final Setting<Boolean> RARITY_TINT = Setting.toggle("appearance.style.rarity_tint", true);

    /**
     * Minecraft's own screens (title, pause, options) in our look (design-language.md 9.1 to 9.3).
     * Off: every vanilla screen keeps the game's look and layout.
     */
    public static final Setting<Boolean> VANILLA_MENUS = Setting.toggle("appearance.style.vanilla_menus", true);
    /**
     * The pause menu in our look with the name plate (round 9): on in Overhaul and Lite,
     * off in Classic. Of its own, so a player can keep it without the other game screens.
     */
    public static final Setting<Boolean> SURFACE_PAUSE = Setting.toggle("appearance.surface.pause", true);
    /** The title screen's splash text (hidden by default, section 9.1). */
    public static final Setting<Boolean> TITLE_SPLASH = Setting.toggle("appearance.style.title_splash", false);
    /** The title screen's button that joins Hypixel at once (Marc, round 14). */
    public static final Setting<Boolean> TITLE_HYPIXEL = Setting.toggle("appearance.style.title_hypixel", true);
    /** The title screen's Realms button (hidden by default, section 9.1). */
    public static final Setting<Boolean> TITLE_REALMS = Setting.toggle("appearance.style.title_realms", false);

    /**
     * How the title screen's buttons stand (round 17): in a column on the left, side by side along the bottom, or as
     * large words without a face.
     */
    public static final Setting<String> TITLE_BUTTONS = Setting.choice("appearance.style.title_buttons", "column", "column",
            "row", "words").onlyIf(VANILLA_MENUS);

    /**
     * Our look on the player inventory and vanilla containers (9.4). Off keeps their vanilla
     * textures while SkyBlock chest menus keep ours.
     */
    public static final Setting<Boolean> SURFACE_CONTAINERS = Setting.toggle("appearance.surface.containers", true);
    /** The NPC dialogue box (r3-npc-dialogue); off leaves the NPC's lines in chat (Classic). */
    public static final Setting<Boolean> SURFACE_NPC_DIALOGUE = Setting.toggle("appearance.surface.npc_dialogue", true);

    /**
     * What covers the game's loading screen while you change islands: {@code blocks} in the colour of the island,
     * {@code game} for the screen as the game has it, {@code look} for blocks in Overhaul and Lite only.
     */
    public static final Setting<String> WARP_SCREEN = Setting.choice("appearance.style.warp_screen", "look", "look", "blocks", "game");
    /** Snow, pumpkins or eggs on the top edge of every card at Christmas, Halloween and Easter ({@link Season}). */
    public static final Setting<Boolean> SEASON = Setting.toggle("appearance.style.season", true);

    static final Id FEATURE = Id.of("appearance.style");
    private static final List<Setting<?>> SETTINGS = java.util.stream.Stream.concat(List.<Setting<?>>of(LOOK, THEME, ACCENT, CARD_LOOK, DROP_SHADOW, CARD_OPACITY,
            TEXT_ONLY, FONT, TEXT_EDGE, MENU_SKIN, GUIDE_LINE, TRAIL_SOUND, HUD_RHYTHM, CARD_SIZE,
            AMBIENT_MOTION, MOTION, REDUCE_MOTION, SAFE_COLORS, MENU_LOOK, FILLER_PANES, RARITY_TINT, VANILLA_MENUS, SURFACE_PAUSE, TITLE_SPLASH,
            TITLE_REALMS, TITLE_HYPIXEL, TITLE_BUTTONS, SEASON, WARP_SCREEN, SettingsPage.ROWS, AlertCenter.CARDS, AlertCenter.DESIGN, LevelPlate.DISPLAY, HudEditorScreen.ACTIVITIES, SURFACE_CONTAINERS, SURFACE_NPC_DIALOGUE).stream(),
            io.github.maltenn.skyblockultimate.platform.MenuSounds.SETTINGS.stream()).toList();

    /** Nesting depth of {@link #batch}; while above 0 a change only marks the look as dirty. */
    private static int batchDepth;
    private static boolean dirty;
    private static Runnable applyNow;

    /** The built-in module that carries the appearance settings; the feature applies them to {@code host}. */
    public static ModuleDescriptor module(java.util.function.Supplier<HudHost> host, FeatureDescriptor dialogue) {
        Feature feature = context -> {
            HudHost hud = host.get();
            Settings settings = context.service(Settings.class);
            Runnable apply = () -> {
                if (batchDepth > 0) {
                    dirty = true;
                    return;
                }
                UiFonts.setGameFont("game".equals(settings.get(FONT)));
                hud.ambient().setEnabled(settings.get(AMBIENT_MOTION));
                // Also re-measures every widget, so a font change takes effect at once.
                Theme chosen = theme(settings.get(THEME), settings.get(ACCENT), settings.get(CARD_OPACITY),
                        settings.get(TEXT_ONLY));
                UiFonts.setPixelShadow(Surfaces.pixel(chosen));
                hud.runtime().setDropShadow(settings.get(DROP_SHADOW).intValue());
                hud.runtime().setCardLook(CardLook.of(settings.get(CARD_LOOK)));
                hud.runtime().setDock(!"docked".equals(settings.get(HUD_RHYTHM)) ? null
                        : "game".equals(settings.get(FONT)) ? GAME_DOCK : SMOOTH_DOCK);
                hud.layout().setCardScale(settings.get(CARD_SIZE) / 100f);
                hud.setTextEdge(TextEdge.of(settings.get(TEXT_EDGE)));
                hud.setSeasonal(settings.get(SEASON));
                String warp = settings.get(WARP_SCREEN);
                WarpWipe.setOn(warp.equals("blocks") || warp.equals("look") && !"vanilla".equals(settings.get(THEME)));
                hud.runtime().setTheme(chosen);
            };
            apply.run();
            applyNow = apply;
            for (Setting<?> setting : SETTINGS) {
                if (setting != LOOK && setting != REDUCE_MOTION && setting != MOTION && setting != SAFE_COLORS
                        && setting != AlertCenter.CARDS && setting != TITLE_BUTTONS && setting != GUIDE_LINE && setting != TRAIL_SOUND) {
                    context.own(settings.onChange(setting, value -> apply.run()));
                }
            }
            // Choosing a look applies its preset as one change, so the HUD re-themes once.
            context.own(settings.onChange(LOOK, look -> Looks.apply(settings, look)));
            context.own(() -> {
                applyNow = null;
                UiFonts.setGameFont(false);
                UiFonts.setPixelShadow(false);
                hud.ambient().setEnabled(true);
                hud.setTextEdge(null);
                hud.setSeasonal(false);
                WarpWipe.setOn(false);
                hud.runtime().setCardLook(CardLook.PLAIN);
                hud.runtime().setDock(null);
                hud.runtime().setTheme(comfortable(Themes.MODERN));
            });
        };
        return new ModuleDescriptor(Id.of("appearance"), Set.of(), List.of(new FeatureDescriptor(FEATURE,
                Scope.always(), RulesRating.SAFE, true, () -> feature, () -> SETTINGS),
                io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle.feature(host),
                io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle.feature(), Sizes.feature(host), dialogue));
    }

    /**
     * What the player needs rather than likes, and how everything moves: reduced motion, the style of motion, safe colours and the game's High Contrast. These
     * follow the settings for as long as the game runs, also while the custom look is switched off.
     */
    static void comfort(HudHost hud, Settings settings) {
        hud.clock().setReducedMotion(settings.get(REDUCE_MOTION));
        settings.onChange(REDUCE_MOTION, hud.clock()::setReducedMotion);
        hud.clock().setStyle(MotionStyle.of(settings.get(MOTION)));
        settings.onChange(MOTION, id -> hud.clock().setStyle(MotionStyle.of(id)));
        safeColors = settings.get(SAFE_COLORS);
        settings.onChange(SAFE_COLORS, on -> {
            safeColors = on;
            reapply(hud);
        });
        reapply(hud);
    }

    /** The game's High Contrast option, asked every tick: it has no event. */
    static void setHighContrast(HudHost hud, boolean on) {
        if (highContrast != on) {
            highContrast = on;
            reapply(hud);
        }
    }

    private static void reapply(HudHost hud) {
        SKINS.clear();
        if (applyNow != null) {
            applyNow.run();
        } else {
            hud.runtime().setTheme(comfortable(Themes.MODERN));
        }
    }

    private static boolean safeColors;
    private static boolean highContrast;

    /** The theme itself while both are off. */
    private static Theme comfortable(Theme theme) {
        return HighContrast.apply(SafeColors.apply(theme, safeColors), highContrast);
    }

    /**
     * Runs {@code changes} (several appearance settings at once) and applies the result once at
     * the end, instead of once per setting.
     */
    static void batch(Runnable changes) {
        batchDepth++;
        try {
            changes.run();
        } finally {
            if (--batchDepth == 0 && dirty) {
                dirty = false;
                if (applyNow != null) {
                    applyNow.run();
                }
            }
        }
    }

    /**
     * The theme for these choices; {@link #OWN_OPACITY} keeps the theme's own card opacity. The accent applies to {@code modern} and {@code lite} ({@code vanilla} keeps the
     * game's aqua); Lite draws it flat.
     */
    static final long OWN_OPACITY = -1;

    /** The theme {@code setting} names, in the player's accent. */
    public static Theme skin(Settings settings, Setting<String> setting) {
        String base = settings.get(setting);
        String accent = settings.get(ACCENT);
        return SKINS.computeIfAbsent(base + accent, key -> theme(base, accent, OWN_OPACITY, false));
    }

    private static final Map<String, Theme> SKINS = new HashMap<>();

    public static Theme theme(String base, String accent, long opacityPercent, boolean textOnly) {
        Theme parent = switch (base) {
            case "vanilla" -> Themes.VANILLA;
            case "lite" -> Themes.LITE;
            default -> Themes.MODERN;
        };
        Themes.Accent choice = Themes.accent(accent);
        if (parent != Themes.VANILLA && choice == Themes.DEFAULT_ACCENT && !textOnly
                && opacityPercent == OWN_OPACITY) {
            return comfortable(parent);
        }
        Map<Id, Integer> colors = new HashMap<>();
        if (parent != Themes.VANILLA) {
            colors.putAll(Themes.colors(parent, choice));
        }
        Theme worn = parent.derive(parent.id(), colors, Map.of());
        int background = worn.color(ThemeTokens.HUD_BACKGROUND);
        if (textOnly) {
            colors.put(Id.of("hud_background"), 0);
            colors.put(Id.of("hud_border"), 0);
        } else if (opacityPercent != OWN_OPACITY) {
            int alpha = (int) Math.round(Math.clamp(opacityPercent, 0, 100) * 255 / 100.0);
            colors.put(Id.of("hud_background"), alpha << 24 | background & 0xFFFFFF);
            // The border fades with the card (round 10), from three quarters down.
            colors.put(Id.of("hud_border"), Colors.scaleAlpha(worn.color(ThemeTokens.HUD_BORDER),
                    Math.min(1, opacityPercent / 75f)));
        }
        return comfortable(parent.derive(Id.of("custom_" + parent.id().value()), colors,
                parent == Themes.VANILLA ? Map.of() : Themes.worn(choice)));
    }
}
