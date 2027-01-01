package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.hud.PartSizes;
import io.github.maltenn.skyblockultimate.core.hud.VanillaMoves;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import io.github.maltenn.skyblockultimate.platform.ui.Sizes;
import io.github.maltenn.skyblockultimate.platform.ui.Styles;
import io.github.maltenn.skyblockultimate.platform.ui.StylesScreen;
import io.github.maltenn.skyblockultimate.platform.ui.WelcomeScreen;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * The first-launch setup, driven as a player drives it: real pointer moves, clicks, drags and keys.
 * {@code -PsbuSetup} runs only this, with every part in every look and at GUI scales 2, 3 and 4.
 */
final class SetupGameTest {
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    SetupGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        this.context = context;
        this.mod = mod;
        this.check = check;
    }

    /** @param every every part in every look and at every scale; else one pass at the usual scale */
    void run(boolean every) {
        int scaleBefore = context.computeOnClient(client -> client.options.guiScale().get());
        context.runOnClient(client -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            Looks.choose(mod.kernel().settings(), "overhaul");
        });
        scale(4);
        newcomer();
        looks();
        parts();
        realSizes();
        keys();
        styles();
        if (every) {
            for (String look : Looks.LEVELS) {
                pages(look, 4);
            }
            pages("overhaul", 3);
            pages("overhaul", 2);
            pages("overhaul", 6);
        }
        scale(scaleBefore);
        context.runOnClient(client -> Looks.choose(mod.kernel().settings(), "overhaul"));
        context.waitTicks(5);
    }

    /** Somebody who never saw the setup is asked how much the mod shows; going past it writes nothing. */
    private void newcomer() {
        var presets = mod.kernel().presets();
        var settings = mod.kernel().settings();
        String before = context.computeOnClient(client -> presets.global());
        context.runOnClient(client -> {
            presets.pick(Presets.EVERYTHING);
            settings.set(Looks.WELCOME_SEEN, false);
        });
        open();
        String stored = context.computeOnClient(client -> settings.toJson());
        click(tour(t -> t.hitRect("Use Overhaul")));
        check.accept("setup: a new player is asked how much to show", tour(t -> t.part().equals("preset")));
        shot("preset-everything");
        click(tour(t -> t.hitRect("Next")));
        check.accept("setup: past it is the last page", tour(t -> t.part().equals("done")));
        check.accept("setup: past it nothing of it is written", presetOf(stored).equals(presetOf(
                context.computeOnClient(client -> settings.toJson()))));
        click(tour(t -> t.hitRect("Back")));
        click(tour(t -> t.hitRect("Minimal")));
        check.accept("setup: a click picks Minimal", Presets.MINIMAL.equals(context.computeOnClient(client -> presets.global())));
        shot("preset-minimal");
        key(InputConstants.KEY_UP);
        check.accept("setup: an arrow key picks Balanced", Presets.BALANCED.equals(context.computeOnClient(client -> presets.global())));
        shot("preset-balanced");
        key(InputConstants.KEY_ESCAPE);
        context.runOnClient(client -> presets.pick(Presets.EVERYTHING));
        open();
        int again = tour(WelcomeScreen::steps);
        context.runOnClient(client -> ((WelcomeScreen) client.gui.screen()).go(again - 2));
        check.accept("setup: nobody is asked twice", !tour(t -> t.part().equals("preset")));
        key(InputConstants.KEY_ESCAPE);
        context.runOnClient(client -> presets.pick(before));
    }

    private static String presetOf(String json) {
        return com.google.gson.JsonParser.parseString(json).getAsJsonObject().entrySet().stream()
                .filter(e -> e.getKey().startsWith("preset")).toList().toString();
    }

    /** Looks are only tried on until a button is pressed. */
    private void looks() {
        open();
        shot("looks-overhaul");
        point(tour(t -> t.hitRect("Customize")));
        context.waitTicks(4);
        shot("looks-customize-hover");
        click(tour(t -> t.tabRect(1)));
        shot("looks-lite");
        check.accept("setup: a look is tried on, not stored", "lite".equals(get(Appearance.THEME))
                && "modern".equals(own(Appearance.THEME)));
        click(tour(t -> t.tabRect(2)));
        shot("looks-vanilla");
        click(tour(t -> t.tabRect(1)));
        key(InputConstants.KEY_ESCAPE);
        check.accept("setup: Escape on the looks keeps the player's own", "modern".equals(get(Appearance.THEME)));
        open();
        click(tour(t -> t.tabRect(1)));
        click(tour(t -> t.hitRect("Use Lite")));
        check.accept("setup: Use stores the look", "lite".equals(own(Appearance.THEME))
                && tour(t -> t.part().equals("done")));
        shot("done-lite");
        click(tour(t -> t.hitRect("Play")));
        check.accept("setup: Play closes it and the HUD is back",
                context.computeOnClient(client -> client.gui.screen() == null) && !HudHost.staged());
        context.runOnClient(client -> Looks.choose(mod.kernel().settings(), "overhaul"));
    }

    /** One option of every kind, by hand. */
    private void parts() {
        open();
        click(tour(t -> t.hitRect("Customize")));
        check.accept("setup: Customize opens the first part and hides the real HUD",
                tour(t -> t.part().equals("text")) && HudHost.staged());
        go("cards");
        point(tour(t -> t.optionRect("Style", "Ring")));
        context.waitTicks(3);
        check.accept("setup: pointing tries a card on", "ring".equals(get(Appearance.CARD_LOOK))
                && "badge".equals(own(Appearance.CARD_LOOK)));
        context.waitTicks(5);
        check.accept("setup: it stays on while pointed at", "ring".equals(get(Appearance.CARD_LOOK)));
        shot("cards-try-ring");
        point(new Rect(20, 200, 1, 1));
        context.waitTicks(3);
        check.accept("setup: moving away takes it off", "badge".equals(get(Appearance.CARD_LOOK)));
        pick("Style", "Tiles");
        check.accept("setup: a click keeps it", "tiles".equals(own(Appearance.CARD_LOOK)));
        hold(tour(t -> t.hitRect("Compare")));
        context.waitTicks(3);
        check.accept("setup: Compare holds up the start", "badge".equals(get(Appearance.CARD_LOOK))
                && "tiles".equals(own(Appearance.CARD_LOOK)));
        shot("cards-compare");
        release();
        check.accept("setup: letting go brings the pick back", "tiles".equals(get(Appearance.CARD_LOOK)));
        click(tour(t -> t.hitRect("Reset")));
        check.accept("setup: Reset puts the part back", "badge".equals(own(Appearance.CARD_LOOK)));

        Rect solid = reveal("Opacity", "");
        hold(new Rect(solid.x() + solid.width() / 2, solid.y() + solid.height() / 2, 1, 1));
        release();
        check.accept("setup: the opacity moves", own(Appearance.CARD_OPACITY) != 71L);
        hold(new Rect(solid.x() + 3 + (solid.width() - 6) * 0.71f, solid.y() + solid.height() / 2, 0, 0));
        release();
        check.accept("setup: the look's own opacity can be reached", own(Appearance.CARD_OPACITY) == 71L);
        check.accept("setup: holiday edges are on until switched off", own(Appearance.SEASON));
        point(new Rect(1, 1, 1, 1));
        shot("cards-holiday");
        pick("Holiday card edges", "");
        check.accept("setup: the holiday edges are off", !own(Appearance.SEASON));
        for (String style : List.of("One line", "Ring", "Big number", "Tiles", "No panel")) {
            pick("Style", style);
            point(new Rect(1, 1, 1, 1));
            shot("cards-docked-" + style.toLowerCase(java.util.Locale.ROOT).replace(' ', '-'));
        }
        check.accept("setup: without a panel the shadow stands where the opacity was", tour(t -> t.optionRect("Opacity", "")).width() == 0
                && tour(t -> t.optionRect("Drop shadow", "")).width() > 0);
        Rect dark = reveal("Drop shadow", "");
        hold(new Rect(dark.x() + 1, dark.y() + dark.height() / 2, 1, 1));
        release();
        check.accept("setup: the shadow goes away", own(Appearance.DROP_SHADOW) == 0L);
        point(new Rect(1, 1, 1, 1));
        shot("cards-no-shadow");
        click(tour(t -> t.hitRect("Reset")));
        check.accept("setup: the holiday edges are back after Reset", own(Appearance.SEASON));

        // A design switches on the area it needs, and the game's own switches it off.
        go("tab");
        pick("Style", "Vanilla");
        check.accept("setup: the game's own tab list", !own(VanillaStyle.TAB_LIST));
        shot("tab-game");
        pick("Style", "Three numbers");
        check.accept("setup: a design brings our tab list back", own(VanillaStyle.TAB_LIST)
                && "numbers".equals(own(VanillaStyle.TAB_DESIGN)));
        shot("tab-numbers");
        pick("Style", "Side strip");
        shot("tab-strip");
        click(tour(t -> t.hitRect("Reset")));
        go("text");
        pick("Color", "Tide");
        point(new Rect(1, 1, 1, 1));
        shot("color-tide");
        go("screens");
        shot("color-tide-title");
        go("scoreboard");
        shot("color-tide-scoreboard");
        go("text");
        click(tour(t -> t.hitRect("Reset")));
        go("notices");
        pick("Small notices", "Unroll");
        check.accept("setup: a design switches the notices on", own(AlertCenter.CARDS) && "unroll".equals(own(AlertCenter.DESIGN)));
        context.waitTicks(8);
        shot("notices-unroll");
        pick("Boss bars", "Inside");
        pick("Small notices", "Card");
        context.waitTicks(8);
        shot("notices-card-inside");
        for (String drop : List.of("Party", "Door")) {
            pick("New drop", drop);
            check.accept("setup: a new drop as " + drop, drop.toLowerCase(java.util.Locale.ROOT).equals(own(Looks.NEW_DROP)));
            context.waitTicks(40);
            shot("notices-drop-" + drop.toLowerCase(java.util.Locale.ROOT));
        }
        // The last row can be under the fold.
        point(tour(t -> t.optionRect("New drop", "Door")));
        context.getInput().scroll(-20);
        context.waitTicks(3);
        pick("Best hit", "Off");
        check.accept("setup: the last row is reached by scrolling", "off".equals(own(Looks.BEST_HIT)));
        pick("Best hit", "Heavy");
        context.waitTicks(16);
        shot("notices-best-hit");
        click(tour(t -> t.hitRect("Reset")));
        check.accept("setup: Reset takes the notices away", !own(AlertCenter.CARDS));
        go("screens");
        for (String design : List.of("Bottom row", "Only words", "Vanilla")) {
            pick("Title screen", design);
            shot("screens-" + design.toLowerCase(java.util.Locale.ROOT).replace(' ', '-'));
        }
        check.accept("setup: the game's own title screen", !own(Appearance.VANILLA_MENUS));
        pick("Settings list", "One block");
        shot("screens-block");
        click(tour(t -> t.hitRect("Reset")));
        go("way");
        for (String style : List.of("Role strip", "Arrow block", "Card")) {
            pick("Next step in a dungeon", style);
            shot("way-" + style.toLowerCase(java.util.Locale.ROOT).replace(' ', '-'));
        }
        pick("Guide line", "Line");
        shot("way-line");
        click(tour(t -> t.hitRect("Reset")));
        go("safe");
        pick("Colors", "Safe");
        check.accept("setup: the color-blind colors are on", own(Appearance.SAFE_COLORS));
        point(new Rect(1, 1, 1, 1));
        shot("safe-on");
        click(tour(t -> t.hitRect("Reset")));

        go("chat");
        Rect track = reveal("Width", "");
        hold(new Rect(track.x() + track.width() / 2, track.y() + track.height() / 2, 1, 1));
        point(new Rect(track.right() + 10, track.y() + track.height() / 2, 1, 1));
        release();
        check.accept("setup: a slider drags to its end", own(ChatStyle.WIDTH) == 400L);
        shot("chat-wide");
        click(tour(t -> t.hitRect("Reset")));
        pick("Show me", "Typing");
        shot("chat-typing");
        go("inventory");
        check.accept("setup: no inventory on screen until asked", !own(Looks.INVENTORY));
        pick("On my screen", "");
        check.accept("setup: the inventory is on screen", own(Looks.INVENTORY));
        point(new Rect(1, 1, 1, 1));
        shot("inventory-on");
        pick("Shape", "Tall");
        pick("Hotbar too", "");
        pick("Rarity colors", "");
        point(new Rect(1, 1, 1, 1));
        shot("inventory-tall");
        click(tour(t -> t.hitRect("Reset")));
        check.accept("setup: Reset takes the inventory away", !own(Looks.INVENTORY) && "wide".equals(own(Looks.INVENTORY_SHAPE)));
        go("scoreboard");
        pick("Pictures", "");
        check.accept("setup: a switch switches", !own(VanillaStyle.SCOREBOARD_ICONS));
        shot("scoreboard-no-pictures");
        pick("Our scoreboard", "");
        shot("scoreboard-game");
        click(tour(t -> t.hitRect("Reset")));
        sizes();
        go("sounds");
        context.waitTicks(5);
        for (MenuSounds.Sample sound : MenuSounds.Sample.values()) {
            check.accept("setup: a key to hear " + sound.label, !tour(t -> t.hitRect(sound.label)).equals(Rect.EMPTY));
        }
        check.accept("setup: typing is silent until switched on", !MenuSounds.Sample.TYPE.on());
        pick("Typing", "");
        check.accept("setup: the switch turns typing on", MenuSounds.Sample.TYPE.on());
        click(tour(t -> t.hitRect("Type")));
        click(tour(t -> t.hitRect("Reset")));
        click(tour(t -> t.hitRect("Finish")));
        shot("done-overhaul");
        check.accept("setup: Finish goes to the last page", tour(t -> t.part().equals("done")));
        click(tour(t -> t.hitRect("Outlines and names")));
        check.accept("setup: the last page opens the marks", context.computeOnClient(client ->
                client.gui.screen() instanceof io.github.maltenn.skyblockultimate.platform.ui.MarksScreen) && !HudHost.staged());
        key(InputConstants.KEY_ESCAPE);
        check.accept("setup: Escape there leads back to the last page", tour(t -> t.part().equals("done")) && HudHost.staged());
        click(tour(t -> t.hitRect("Play")));
        check.accept("setup: back to exactly Overhaul after the resets",
                "overhaul".equals(context.computeOnClient(client -> Looks.current(mod.kernel().settings()))));
    }

    /** The whole way without a mouse. */
    private void keys() {
        open();
        point(new Rect(1, 1, 1, 1));
        key(InputConstants.KEY_RIGHT);
        check.accept("setup: the arrow keys switch looks", tour(t -> t.look().equals("lite")));
        key(InputConstants.KEY_TAB);
        key(InputConstants.KEY_TAB);
        shot("keys-customize");
        key(InputConstants.KEY_RETURN);
        check.accept("setup: Enter on Customize starts from the look", tour(t -> t.part().equals("text"))
                && "lite".equals(own(Appearance.THEME)));
        key(InputConstants.KEY_DOWN);
        key(InputConstants.KEY_LEFT);
        check.accept("setup: left picks the option before", "smooth".equals(own(Appearance.FONT)));
        shot("keys-part");
        for (int i = 0; i < tour(WelcomeScreen::steps) - 2; i++) {
            key(InputConstants.KEY_RETURN);
        }
        check.accept("setup: Enter leads to the last page", tour(t -> t.part().equals("done")));
        key(InputConstants.KEY_RETURN);
        check.accept("setup: and out", context.computeOnClient(client -> client.gui.screen() == null));
        open();
        check.accept("setup: the player's own mix is offered again", !tour(t -> t.hitRect("Keep mine")).equals(Rect.EMPTY));
        shot("looks-mine");
        key(InputConstants.KEY_ESCAPE);
        context.runOnClient(client -> Looks.choose(mod.kernel().settings(), "overhaul"));
    }

    /** Saving, sharing and wearing whole styles, and the launcher's way in. */
    private void styles() {
        String shared = "SBU1-UgED4SKA4QS44t3OWmacmDw";
        // The same style as a version with more settings writes it.
        String grown = "SBU1-dAED4SKA4QS44t3OWmacAAABHgGAGYE";
        open();
        click(tour(t -> t.hitRect("Styles and codes")));
        context.waitTicks(8);
        check.accept("styles: a plain look stands there under its name", styles(StylesScreen::names).equals(List.of("Overhaul")));
        shot("styles-first");
        clipboard("no code here");
        click(styles(t -> t.hitRect("Paste a code")));
        check.accept("styles: text without a code is refused", styles(StylesScreen::said).equals("No style code there."));
        clipboard("mine: " + shared + " :)");
        click(styles(t -> t.hitRect("Paste a code")));
        context.waitTicks(4);
        check.accept("styles: a pasted code is a style, tried on and not stored",
                styles(StylesScreen::names).equals(List.of("Overhaul", "Shared style"))
                        && "tiles".equals(get(Appearance.CARD_LOOK)) && "badge".equals(own(Appearance.CARD_LOOK)));
        shot("styles-pasted");
        click(styles(t -> t.hitRect("Paste a code")));
        check.accept("styles: the same code is not added twice", styles(StylesScreen::names).size() == 2);
        click(styles(t -> t.hitRect("Rename")));
        type("farm");
        shot("styles-rename");
        key(InputConstants.KEY_RETURN);
        check.accept("styles: a new name", styles(StylesScreen::names).get(1).equals("farm"));
        click(styles(t -> t.hitRect("Use")));
        check.accept("styles: Use stores all of it", "tiles".equals(own(Appearance.CARD_LOOK))
                && own(ChatStyle.WIDTH) == 301L && "violet".equals(own(Appearance.ACCENT))
                && styles(StylesScreen::names).equals(List.of("farm")));
        point(new Rect(1, 1, 1, 1));
        shot("styles-worn");
        click(styles(t -> t.hitRect("Copy code")));
        check.accept("styles: its code is the one that came in",
                grown.equals(context.computeOnClient(client -> client.keyboardHandler.getClipboard())));
        key(InputConstants.KEY_ESCAPE);
        check.accept("styles: Escape goes back to the setup", context.computeOnClient(client ->
                client.gui.screen() instanceof WelcomeScreen));
        key(InputConstants.KEY_ESCAPE);

        context.runOnClient(client -> mod.kernel().settings().set(Appearance.CARD_LOOK, "ring"));
        openStyles();
        check.accept("styles: a style changed by hand is marked", styles(StylesScreen::names).equals(List.of("farm, edited", "farm")));
        shot("styles-edited");
        click(styles(t -> t.hitRect("Save as new")));
        type("ring farm");
        key(InputConstants.KEY_RETURN);
        check.accept("styles: saved beside it", styles(StylesScreen::names).equals(List.of("farm", "ring farm")));
        click(styles(t -> t.tileRect(0)));
        click(styles(t -> t.hitRect("Delete")));
        check.accept("styles: deleted", styles(StylesScreen::names).equals(List.of("ring farm")));
        shot("styles-deleted");
        click(styles(t -> t.hitRect("Undo")));
        check.accept("styles: and back", styles(StylesScreen::names).equals(List.of("farm", "ring farm")));
        click(styles(t -> t.hitRect("Rename")));
        type("wheat");
        click(styles(t -> t.hitRect("Back")));
        openStyles();
        check.accept("styles: Back keeps the name being typed", styles(StylesScreen::names).equals(List.of("wheat", "ring farm")));
        for (int i = 0; i < 6; i++) {
            context.runOnClient(client -> mod.kernel().settings().set(Appearance.CARD_OPACITY,
                    mod.kernel().settings().own(Appearance.CARD_OPACITY) + 5));
            openStyles();
            click(styles(t -> t.hitRect("Save as new").equals(Rect.EMPTY) ? t.hitRect("Save this look") : t.hitRect("Save as new")));
            key(InputConstants.KEY_RETURN);
        }
        shot("styles-many");
        check.accept("styles: eight of them", styles(StylesScreen::names).size() == 8);
        key(InputConstants.KEY_ESCAPE);

        // A mix no style holds is kept when a look replaces it, and the launcher's file is worn once.
        context.runOnClient(client -> mod.kernel().settings().set(Appearance.CARD_LOOK, "number"));
        open();
        click(tour(t -> t.tabRect(1)));
        click(tour(t -> t.hitRect("Use Lite")));
        openStyles();
        shot("styles-last-mix");
        check.accept("styles: the mix a look replaced is kept", styles(StylesScreen::names).subList(0, 2).equals(List.of("Lite", "Last mix")));
        key(InputConstants.KEY_ESCAPE);
        java.nio.file.Path request = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir()
                .resolve("skyblockultimate").resolve("style-request.json");
        for (int i = 0; i < 2; i++) {
            write(request, "{\"version\": 1, \"id\": \"game-test\", \"code\": \"" + shared + "\"}");
            context.runOnClient(client -> Styles.takeRequest(mod.kernel().settings()));
            check.accept("styles: the launcher's file is taken away", !java.nio.file.Files.exists(request));
            check.accept("styles: the launcher's style is worn " + (i == 0 ? "" : "only once"),
                    (i == 0 ? "tiles" : "badge").equals(own(Appearance.CARD_LOOK)));
            context.runOnClient(client -> Looks.choose(mod.kernel().settings(), "overhaul"));
        }
        context.runOnClient(client -> {
            mod.kernel().settings().set(Appearance.ACCENT, "indigo");
            Looks.choose(mod.kernel().settings(), "overhaul");
        });
    }

    private void openStyles() {
        context.setScreen(() -> new StylesScreen(mod.hud(), null));
        context.waitTicks(10);
    }

    private <T> T styles(Function<StylesScreen, T> read) {
        return context.computeOnClient(client -> read.apply((StylesScreen) client.gui.screen()));
    }

    private void clipboard(String text) {
        context.runOnClient(client -> client.keyboardHandler.setClipboard(text));
    }

    private void type(String text) {
        text.toUpperCase(java.util.Locale.ROOT).chars().forEach(c -> context.getInput().pressKey(
                c == ' ' ? InputConstants.KEY_SPACE : InputConstants.KEY_A + c - 'A'));
        context.waitTicks(3);
    }

    private static void write(java.nio.file.Path file, String text) {
        try {
            java.nio.file.Files.writeString(file, text);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Every page of one look at one GUI scale. */
    private void pages(String look, int scale) {
        scale(scale);
        context.runOnClient(client -> Looks.choose(mod.kernel().settings(), look));
        open();
        shot(look + "-" + scale + "-0-looks");
        int last = tour(WelcomeScreen::steps) - 1;
        for (int i = 1; i <= last; i++) {
            int page = i;
            context.runOnClient(client -> ((WelcomeScreen) client.gui.screen()).go(page));
            // What is off by default is shown on its page.
            Setting<Boolean> off = switch (tour(WelcomeScreen::part)) {
                case "inventory" -> Looks.INVENTORY;
                case "notices" -> AlertCenter.CARDS;
                default -> null;
            };
            if (off != null) context.runOnClient(client -> mod.kernel().settings().override(off, true));
            context.waitTicks(12);
            shot(look + "-" + scale + "-" + i + "-" + tour(WelcomeScreen::part));
            if (off != null) context.runOnClient(client -> mod.kernel().settings().clearOverride(off));
        }
        key(InputConstants.KEY_ESCAPE);
    }

    // ---- driving it ----

    private void open() {
        context.setScreen(() -> new WelcomeScreen(mod.hud(), null));
        context.waitTicks(10);
    }

    private void go(String part) {
        click(tour(t -> t.hitRect("part " + part)));
        check.accept("setup: the bar goes to " + part, tour(t -> t.part().equals(part)));
        context.waitTicks(8);
    }

    private <T> T tour(Function<WelcomeScreen, T> read) {
        return context.computeOnClient(client -> read.apply((WelcomeScreen) client.gui.screen()));
    }

    private <T> T get(Setting<T> setting) {
        return context.computeOnClient(client -> mod.kernel().settings().get(setting));
    }

    private <T> T own(Setting<T> setting) {
        return context.computeOnClient(client -> mod.kernel().settings().own(setting));
    }

    /** Clicks an option, scrolled to first where the panel has no room for all of them. */
    private void pick(String control, String option) {
        click(reveal(control, option));
    }

    private Rect reveal(String control, String option) {
        for (int i = 0; i < 60; i++) {
            Rect at = tour(t -> t.optionRect(control, option));
            Rect area = tour(WelcomeScreen::controls);
            if (at.y() >= area.y() - 1 && at.bottom() <= area.bottom() + 1) {
                break;
            }
            point(new Rect(area.x() - 2, area.y(), 1, area.height()));
            context.getInput().scroll(at.y() < area.y() ? 1 : -1);
            context.waitTicks(1);
        }
        return tour(t -> t.optionRect(control, option));
    }

    /** Every size slider: dragged to its end the sample shows it, the HUD layout has it, and Reset takes it back. */
    private void sizes() {
        Map<String, List<String>> sliders = new java.util.LinkedHashMap<>();
        sliders.put("scoreboard", List.of("Size"));
        sliders.put("tab", List.of("Size"));
        sliders.put("cards", List.of("Size"));
        sliders.put("bars", List.of("Number size", "Bar size", "XP bar size", "Hotbar size"));
        sliders.put("notices", List.of("Boss bar size", "Notice size", "Level size", "Drop size", "Hit size"));
        sliders.put("tooltips", List.of("Size"));
        sliders.put("menus", List.of("Size", "NPC box size"));
        sliders.put("way", List.of("Size"));
        sliders.forEach((part, names) -> {
            go(part);
            shot("sizes-" + part);
            if (part.equals("notices")) {
                pick("Small notices", "Card");
            }
            for (String name : names) {
                Rect track = reveal(name, "");
                hold(new Rect(track.x() + 3 + (track.width() - 6) * 0.4f, track.y() + track.height() / 2, 0, 0));
                release();
                point(new Rect(1, 1, 1, 1));
                shot("sizes-" + part + "-" + name.toLowerCase(java.util.Locale.ROOT).replace(' ', '-'));
            }
        });
        check.accept("setup: a size set in the tour is the HUD editor's", own(Sizes.HOTBAR) == 110L
                && Math.abs(context.computeOnClient(c -> PartSizes.of(mod.hud().layout(), VanillaMoves.id(VanillaElement.HOTBAR))) - 1.1f) < 0.001f);
        check.accept("setup: the tooltip size is kept as a factor", Math.abs(own(Sizes.TOOLTIPS) - 1.1) < 0.001);
        context.runOnClient(c -> PartSizes.set(mod.hud().layout(), VanillaMoves.id(VanillaElement.SIDEBAR), 0.8f));
        context.waitTicks(2);
        check.accept("setup: and the other way round", own(Sizes.SCOREBOARD) == 80L);
        for (String part : sliders.keySet()) {
            go(part);
            click(tour(t -> t.hitRect("Reset")));
        }
        check.accept("setup: Reset puts every size back", own(Sizes.HOTBAR) == 100L && own(Sizes.SCOREBOARD) == 100L
                && own(Appearance.CARD_SIZE) == 100L && own(Sizes.TOOLTIPS) == 1.0
                && context.computeOnClient(c -> mod.hud().layout().at(null, VanillaMoves.id(VanillaElement.HOTBAR)).isEmpty()));
    }

    /** What the sample shows is as large as in play, at every GUI scale and size (Marc, 2027-01-01). */
    private void realSizes() {
        Id bag = Id.of("everyday.inventory_hud");
        Id bar = VanillaMoves.id(VanillaElement.HOTBAR);
        for (int gui : new int[] {2, 3, 4}) {
            for (float size : new float[] {0.5f, 1, 1.5f}) {
                scale(gui);
                context.runOnClient(c -> {
                    mod.kernel().settings().set(Looks.INVENTORY, true);
                    mod.kernel().features().refresh();
                    mod.kernel().events().post(new InventorySnapshot(Map.of()));
                    PartSizes.set(mod.hud().layout(), bag, size);
                    PartSizes.set(mod.hud().layout(), bar, size);
                });
                context.setScreen(() -> null);
                context.waitTicks(12);
                Rect[] game = context.computeOnClient(c -> new Rect[] {mod.hud().card(bag), mod.hud().vanilla().at(
                        c.getWindow().getGuiScaledWidth(), c.getWindow().getGuiScaledHeight()).get(VanillaElement.HOTBAR)});
                open();
                click(tour(t -> t.hitRect("Customize")));
                go("inventory");
                Rect[] shown = tour(t -> new Rect[] {t.drawn("inventory"), t.drawn("hotbar")});
                if (size == 1.5f) {
                    shot("real-size-" + gui);
                }
                check.accept("setup: at GUI scale " + gui + " and " + size + " the sample is as large as in play, "
                        + java.util.Arrays.toString(game) + " and " + java.util.Arrays.toString(shown), alike(game[0], shown[0])
                        && alike(game[1], shown[1]));
                key(InputConstants.KEY_ESCAPE);
            }
        }
        context.runOnClient(c -> {
            mod.kernel().settings().set(Looks.INVENTORY, false);
            PartSizes.set(mod.hud().layout(), bag, 1);
            PartSizes.set(mod.hud().layout(), bar, 1);
        });
        scale(4);
    }

    private static boolean alike(Rect game, Rect shown) {
        return game != null && Math.abs(game.width() - shown.width()) < 1.5f && Math.abs(game.height() - shown.height()) < 1.5f;
    }

    private void point(Rect at) {
        double scale = context.computeOnClient(client -> (double) client.getWindow().getGuiScale());
        context.getInput().setCursorPos((at.x() + at.width() / 2) * scale, (at.y() + at.height() / 2) * scale);
        context.waitTicks(1);
    }

    private void click(Rect at) {
        hold(at);
        release();
    }

    private void hold(Rect at) {
        point(at);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
    }

    private void release() {
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
    }

    private void key(int key) {
        context.getInput().pressKey(key);
        context.waitTicks(3);
    }

    private void shot(String name) {
        context.takeScreenshot("setup-" + name);
    }

    private void scale(int scale) {
        context.runOnClient(client -> {
            client.options.guiScale().set(scale);
            client.resizeGui();
            if (scale > 0 && client.getWindow().getGuiScale() != scale) {
                client.getWindow().setGuiScale(scale);
            }
        });
        context.waitTicks(5);
    }
}
