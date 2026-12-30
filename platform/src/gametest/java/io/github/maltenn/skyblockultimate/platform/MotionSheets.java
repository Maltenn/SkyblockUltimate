package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Kind;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Moment;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.features.everyday.CollectionView;
import io.github.maltenn.skyblockultimate.platform.radial.RadialScreen;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.CollectionLogScreen;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen;
import io.github.maltenn.skyblockultimate.platform.ui.WarpWipe;
import io.github.maltenn.skyblockultimate.platform.ui.WelcomeScreen;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Function;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * How the menus move (round 8): each motion is stepped frame by frame on a held UI clock, so every
 * run shoots the same moments, and the frames are laid out on one contact sheet
 * ({@code sbu-r8-motion-<name>.png}) to judge the movement from.
 */
final class MotionSheets {
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    MotionSheets(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        this.context = context;
        this.mod = mod;
        this.check = check;
    }

    /** Every sheet in one go; {@code openChest} opens a SkyBlock menu. Leaves Overhaul on, as each of the pieces does. */
    void run(Runnable openChest, Runnable closeChest) {
        for (String look : List.of("overhaul", "lite", "classic")) {
            moments(look);
        }
        menus(openChest, closeChest);
        styles(openChest, closeChest);
    }

    /** New levels and drops, in one look. */
    void moments(String look) {
        context.computeOnClient(client -> {
            Looks.choose(mod.kernel().settings(), look);
            mod.kernel().settings().set(Looks.LEVEL_MOMENT, "lift");
            return null;
        });
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(5);
        levels(look);
        drops(look);
        overhaul();
    }

    /** What opens and closes, in Overhaul and Lite. */
    void menus(Runnable openChest, Runnable closeChest) {
        for (String look : List.of("overhaul", "lite")) {
            context.computeOnClient(client -> {
                Looks.choose(mod.kernel().settings(), look);
                return null;
            });
            context.getInput().setCursorPos(0, 0);
            context.waitTicks(5);
            settings(look);
            tour(look);
            chest(look, openChest, closeChest);
            cards(look);
            tabList(look);
            log(look);
            wheel(look);
            drop(look);
            wipe(look);
        }
        overhaul();
        pause();
    }

    /** Every style of motion, and the part of the setup tour that picks one. */
    void styles(Runnable openChest, Runnable closeChest) {
        overhaul();
        for (MotionStyle style : MotionStyle.values()) {
            style(style, openChest, closeChest);
        }
        tourOfStyles();
        context.runOnClient(client -> mod.kernel().settings().reset(Appearance.MOTION));
    }

    private void overhaul() {
        context.computeOnClient(client -> {
            Looks.choose(mod.kernel().settings(), "overhaul");
            return null;
        });
        context.waitTicks(3);
    }

    // ---- the styles of motion (round 18) ----------------------------------------------------------

    /** One style: a page opening and closing, a chest, a card at the side, and the tour's whole show. */
    private void style(MotionStyle style, Runnable openChest, Runnable closeChest) {
        String name = "style-" + style.id();
        context.runOnClient(client -> mod.kernel().settings().set(Appearance.MOTION, style.id()));
        hold(true);
        context.setScreen(() -> {
            SettingsScreen screen = new SettingsScreen(mod.hud().kernel(), mod.hud(), "");
            screen.root().context().clock().hold(true);
            return screen;
        });
        Function<Minecraft, AnimationClock> page = client -> settingsOf(client).root().context().clock();
        compose(name + "-menu-open", film(page, null, 0, 40, 40, 40, 40, 40, 50, 100), 4);
        Function<Minecraft, AnimationClock> clock = client -> mod.hud().clock();
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(1);
        check.accept(name + ": Escape closes the page at once", context.computeOnClient(client -> client.gui.screen() == null));
        compose(name + "-menu-close", film(clock, null, 0, 35, 35, 60), 4);
        hold(false);
        chest(name, openChest, closeChest);
        cards(name);
        hold(true);
        context.setScreen(() -> new WelcomeScreen(mod.hud(), null));
        context.waitTicks(2);
        goToMotion();
        List<BufferedImage> frames = new ArrayList<>();
        var seen = new java.util.LinkedHashSet<String>();
        // The moments worth seeing of each scene of the show, in ms after it began, and how long it lasts.
        double[][] scenes = {{25, 60, 100, 500}, {60, 130, 200, 700}, {60, 200, 330, 1000}, {60, 130, 240, 900},
            {540, 590, 640, 900}, {375, 420, 480, 1340}};
        double[] lengths = {2600, 2500, 2700, 2500, 2900, 2900};
        for (int s = 0; s < scenes.length; s++) {
            double at = s == 0 ? 0 : 5;
            for (double moment : scenes[s]) {
                pass(clock, moment - at);
                at = moment;
                frames.add(shot(stageArea()));
            }
            seen.add(context.computeOnClient(client -> ((WelcomeScreen) client.gui.screen()).motionScene()));
            pass(clock, lengths[s] - at + 5);
        }
        compose(name + "-stage", frames, 4);
        check.accept(name + ": the stage shows six different things " + seen, seen.size() == 6);
        hold(false);
        close();
    }

    /** The options of the motion part as they move, side by side, and that a click on one is kept. */
    private void tourOfStyles() {
        Function<Minecraft, AnimationClock> clock = client -> mod.hud().clock();
        hold(true);
        context.setScreen(() -> new WelcomeScreen(mod.hud(), null));
        context.waitTicks(2);
        goToMotion();
        pass(clock, 600);
        pass(clock, 1900 - context.computeOnClient(client -> mod.hud().clock().now()) % 1900);
        Rect stage = stageArea();
        Rect side = context.computeOnClient(client -> new Rect(stage.right(), 0,
                client.getWindow().getGuiScaledWidth() - stage.right(), client.getWindow().getGuiScaledHeight() * 0.72f));
        compose("styles-options", film(clock, side, 40, 60, 80, 90, 110, 200, 1020, 60), 4);
        for (MotionStyle style : MotionStyle.values()) {
            Rect tile = context.computeOnClient(client -> ((WelcomeScreen) client.gui.screen()).optionRect("Movement",
                    style.name().charAt(0) + style.id().substring(1)));
            click(tile.centerX(), tile.centerY());
            check.accept("the tour keeps " + style.id(), context.computeOnClient(client ->
                    style.id().equals(mod.kernel().settings().own(Appearance.MOTION)) && mod.hud().clock().style() == style));
        }
        Rect none = context.computeOnClient(client -> ((WelcomeScreen) client.gui.screen()).optionRect("Movement", "None"));
        click(none.centerX(), none.centerY());
        check.accept("None turns all motion off", context.computeOnClient(client -> mod.hud().clock().reducedMotion()));
        compose("styles-none", film(clock, null, 0, 100), 2);
        context.runOnClient(client -> mod.kernel().settings().reset(Appearance.REDUCE_MOTION));
        hold(false);
        close();
    }

    private void goToMotion() {
        context.runOnClient(client -> {
            WelcomeScreen tour = (WelcomeScreen) client.gui.screen();
            for (int i = 1; i < tour.steps() && !tour.part().equals("motion"); i++) {
                tour.go(i);
            }
        });
        context.waitTicks(1);
        check.accept("the tour has its motion part", context.computeOnClient(client ->
                ((WelcomeScreen) client.gui.screen()).part().equals("motion")));
    }

    /** What is left of the tour's panel. */
    private Rect stageArea() {
        return context.computeOnClient(client -> {
            int w = client.getWindow().getGuiScaledWidth();
            return new Rect(0, 0, w - Math.clamp(Math.round(w * 0.36f), 150, 210) - 8, client.getWindow().getGuiScaledHeight());
        });
    }

    /** Lets this much time pass, however long. */
    private void pass(Function<Minecraft, AnimationClock> clock, double ms) {
        if (ms <= 0) {
            step(clock, 0);
        }
        for (double left = ms; left > 0; left -= 100) {
            step(clock, Math.min(100, left));
        }
    }

    private List<BufferedImage> film(Function<Minecraft, AnimationClock> clock, Rect area, double... steps) {
        List<BufferedImage> frames = new ArrayList<>();
        for (double ms : steps) {
            pass(clock, ms);
            frames.add(shot(area));
        }
        return frames;
    }

    private void settings(String look) {
        context.setScreen(() -> {
            SettingsScreen screen = new SettingsScreen(mod.hud().kernel(), mod.hud(), "Garden");
            screen.page().toggleArea("garden");
            screen.page().list().scrollTo(0);
            screen.root().context().clock().hold(true);
            return screen;
        });
        Function<Minecraft, AnimationClock> clock = client -> settingsOf(client).root().context().clock();
        sheet(look + "-menu-open", clock, null, 0, 40, 40, 40, 40, 40, 60);

        Rect garden = context.computeOnClient(client -> settingsOf(client).page().areaRow("garden").bounds());
        click(garden.x() + 60, garden.centerY());
        check.accept(look + ": the area is open in the first frame", context.computeOnClient(client ->
                "garden".equals(settingsOf(client).page().area())));
        Rect list = context.computeOnClient(client -> settingsOf(client).page().sheetBounds());
        sheet(look + "-list-expand", clock, list, 0, 30, 30, 30, 30, 50, 80);

        // One switch, close up: it must have flipped before its knob has moved.
        Toggle toggle = context.computeOnClient(client -> {
            for (Component c : settingsOf(client).root().focusOrder()) {
                if (c instanceof Toggle t && t.bounds().y() > garden.bottom() && t.bounds().width() > 0) {
                    return t;
                }
            }
            return null;
        });
        check.accept(look + ": a switch to film", toggle != null);
        if (toggle != null) {
            boolean before = context.computeOnClient(client -> toggle.isOn());
            Rect b = context.computeOnClient(client -> toggle.bounds());
            click(b.centerX(), b.centerY());
            check.accept(look + ": the switch flips at once", context.computeOnClient(client -> toggle.isOn()) != before);
            sheet(look + "-switch", clock, new Rect(b.x() - 12, b.y() - 4, b.width() + 24, b.height() + 8),
                    0, 20, 20, 20, 30, 40, 60, 60);
            click(b.centerX(), b.centerY());
        }
        context.computeOnClient(client -> {
            clock.apply(client).hold(false);
            return null;
        });
        close();
    }

    /** The tour's Next button: hovered, pressed, sprung back, while the page slides. */
    private void tour(String look) {
        Function<Minecraft, AnimationClock> clock = client -> mod.hud().clock();
        hold(true);
        context.setScreen(() -> new WelcomeScreen(mod.hud(), null));
        context.waitTicks(2);
        step(clock, 100);
        step(clock, 100);
        step(clock, 100);
        Rect next = context.computeOnClient(client -> ((WelcomeScreen) client.gui.screen()).hitRect("Customize"));
        check.accept(look + ": the tour has its Customize button", next != Rect.EMPTY);
        Rect near = new Rect(next.x() - 14, next.y() - 10, next.width() + 28, next.height() + 20);
        double scale = scale();
        List<BufferedImage> frames = new ArrayList<>();
        frames.add(shot(near));
        point(next.centerX(), next.centerY());
        step(clock, 0);
        step(clock, 60);
        frames.add(shot(near));
        step(clock, 80);
        frames.add(shot(near));
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        check.accept(look + ": a press turns the page at once", context.computeOnClient(client ->
                ((WelcomeScreen) client.gui.screen()).step() == 1));
        frames.add(shot(near));
        step(clock, 50);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        for (int i = 0; i < 6; i++) {
            frames.add(shot(near));
            step(clock, 30);
        }
        compose(look + "-button-press", frames);
        // The page slide, from a fresh turn.
        context.computeOnClient(client -> {
            ((WelcomeScreen) client.gui.screen()).go(2);
            return null;
        });
        sheet(look + "-page-slide", clock, null, 0, 30, 30, 40, 50, 60);
        check.accept("gui scale known", scale > 0);
        hold(false);
        close();
    }

    private void chest(String look, Runnable open, Runnable close) {
        hold(true);
        open.run();
        sheet(look + "-chest-open", client -> mod.hud().clock(), null, 0, 30, 30, 30, 60);
        hold(false);
        close.run();
        context.waitTicks(3);
    }

    /** A HUD card on the right: it comes in, gains a line, changes a value and its bar, and goes. */
    private void cards(String look) {
        Id id = Id.of("test.motion_card");
        AtomicReference<Element> content = new AtomicReference<>(card(412, 0.3f, false));
        hold(true);
        Function<Minecraft, AnimationClock> clock = client -> mod.hud().clock();
        AtomicReference<Subscription> shown = new AtomicReference<>();
        context.runOnClient(client -> shown.set(hud().add(HudWidget.builder(id.value()).show(Show.ALWAYS).rows(2)
                .placement(Placement.screen(Anchor.TOP_RIGHT, 8, 40)).content(v -> content.get()).build())));
        Rect area = context.computeOnClient(client -> new Rect(client.getWindow().getGuiScaledWidth() - 170, 30, 170, 90));
        sheet(look + "-card-in", clock, area, 0, 20, 30, 30, 40, 40, 60, 60);
        for (int i = 0; i < 40; i++) {
            step(clock, 100);
        }
        say(id, content, card(412, 0.3f, true));
        sheet(look + "-card-grow", clock, area, 0, 20, 30, 30, 40, 40, 60, 60);
        for (int i = 0; i < 40; i++) {
            step(clock, 100);
        }
        say(id, content, card(438, 0.8f, true));
        sheet(look + "-card-value", clock, area, 0, 20, 30, 30, 40, 40, 60, 60);
        context.runOnClient(client -> shown.get().close());
        context.waitTicks(2);
        check.accept(look + ": the card is gone", context.computeOnClient(client ->
                !mod.hud().runtime().drawnRects().containsKey(id)));
        hold(false);
    }

    private static Element card(int kills, float progress, boolean more) {
        List<Element> rows = new ArrayList<>(List.of(Ui.line("Kills " + kills)));
        if (more) {
            rows.add(Ui.meter(progress, Tone.ACCENT));
        }
        return Ui.card("Slayer", rows.toArray(Element[]::new));
    }

    private Hud hud() {
        return mod.kernel().services().get(Hud.class);
    }

    private void say(Id id, AtomicReference<Element> content, Element next) {
        context.runOnClient(client -> {
            content.set(next);
            hud().invalidate(id);
        });
    }

    private void tabList(String look) {
        var fakes = context.computeOnClient(SbuClientGameTest::addTabEntries);
        hold(true);
        context.getInput().holdKey(options -> options.keyPlayerList);
        context.waitTicks(1);
        sheet(look + "-tab-list", client -> mod.hud().clock(), null, 0, 30, 30, 40, 60);
        context.getInput().releaseKey(options -> options.keyPlayerList);
        hold(false);
        context.runOnClient(client -> SbuClientGameTest.removeTabEntries(client, fakes));
        context.waitTicks(3);
    }

    private void log(String look) {
        context.setScreen(() -> {
            var screen = new CollectionLogScreen(mod.hud(), logValues(), "");
            screen.clock().hold(true);
            return screen;
        });
        Function<Minecraft, AnimationClock> clock = client -> ((CollectionLogScreen) client.gui.screen()).clock();
        sheet(look + "-log-open", clock, null, 0, 40, 40, 60, 100);
        for (int i = 0; i < 5; i++) {
            step(clock, 100);
        }
        context.runOnClient(client -> ((CollectionLogScreen) client.gui.screen()).page().selectTab(1));
        sheet(look + "-log-tab", clock, null, 0, 30, 40, 50, 60, 100);
        close();
    }

    /** A filled log, so there are tabs and slots to watch. */
    private static Values logValues() {
        List<CollectionView.Tab> tabs = new ArrayList<>();
        for (String tab : List.of("Slayers", "Dungeons", "Fishing")) {
            List<CollectionView.Source> sources = new ArrayList<>();
            for (int s = 0; s < 6; s++) {
                List<CollectionView.Item> items = new ArrayList<>();
                for (int i = 0; i < 14 + s; i++) {
                    items.add(new CollectionView.Item(i % 2 == 0 ? "ENCHANTED_BREAD" : "SUMMONING_EYE", "Drop " + i,
                            OptionalDouble.empty(), i % 3, 1_700_000_000_000L, 5, 1_700_000_000_000L, 9));
                }
                sources.add(new CollectionView.Source(tab + s, tab + " " + (s + 1), "Kills", 120, true, items));
            }
            tabs.add(new CollectionView.Tab(tab, sources));
        }
        var view = new CollectionView(tabs, 40, 120, java.util.Set.of());
        return (Values) java.lang.reflect.Proxy.newProxyInstance(MotionSheets.class.getClassLoader(), new Class<?>[] {Values.class},
                (self, method, args) -> method.getReturnType() == Optional.class ? Optional.of(view) : null);
    }

    private static final int[] LEVELS = {1, 5, 9, 10, 12, 20, 25, 30, 40, 45, 50, 55, 59, 60};

    private void level(String skill, int level, int top) {
        context.runOnClient(client -> mod.services().moments().show(new Moment(Kind.LEVEL_UP, skill,
                Integer.toString(level - 1), Integer.toString(level), level, top)));
    }

    /** The end of what is on, so that the next one starts at 0. */
    private void rest(Function<Minecraft, AnimationClock> clock) {
        jump(clock, 7000);
        step(clock, 400);
    }

    /** The way up side by side at one moment, then a low, a round, a high and the highest level as films. */
    private void levels(String look) {
        for (String design : List.of("lift", "band", "crest")) {
            context.runOnClient(client -> mod.kernel().settings().set(Looks.LEVEL_MOMENT, design));
            levels(look, design);
        }
        context.runOnClient(client -> mod.kernel().settings().set(Looks.LEVEL_MOMENT, Looks.LEVEL_MOMENT.defaultValue()));
    }

    private void levels(String look, String design) {
        hold(true);
        Function<Minecraft, AnimationClock> clock = client -> mod.hud().clock();
        for (int scale : look.equals("overhaul") ? new int[] {2, 4} : new int[] {2}) {
            scale(scale);
            Rect area = context.computeOnClient(client -> {
                float w = client.getWindow().getGuiScaledWidth();
                float h = client.getWindow().getGuiScaledHeight();
                float wide = Math.min(w, 420);
                return new Rect((w - wide) / 2, h / 2 - 20, wide, h / 2 + 20);
            });
            String name = look + "-" + design + (scale == 2 ? "" : "-gui" + scale);
            List<BufferedImage> frames = new ArrayList<>();
            for (int each : LEVELS) {
                level("Farming", each, 60);
                step(clock, 0);
                step(clock, each == 60 ? 2500 : 1100);
                frames.add(shot(area));
                rest(clock);
            }
            level("SkyBlock level", 300, 0);
            step(clock, 0);
            step(clock, 760);
            frames.add(shot(area));
            rest(clock);
            compose(name + "-levels", frames);
            if (scale != 2 || !look.equals("overhaul")) {
                continue; // the films show the same in each look
            }
            level("Farming", 60, 60);
            film(name + "-level-60", clock, area, 0, 120, 240, 360, 480, 600, 720, 840, 960, 1080, 1200, 1320, 1440, 1560, 1680, 1800, 1920, 2040,
                    2160, 2280, 2400, 2520, 2640, 2760, 2880, 3000, 3300, 4700);
            rest(clock);
            for (int each : new int[] {12, 40}) {
                level("Farming", each, 60);
                film(name + "-level-" + each, clock, area, 0, 80, 160, 240, 320, 400, 480, 560, 640, 720, 800, 880, 960, 1040, 1120, 1200, 1280,
                        1360, 1500, 2300);
                rest(clock);
            }
        }
        scale(2);
        reduced(true);
        List<BufferedImage> still = new ArrayList<>();
        Rect all = context.computeOnClient(client -> new Rect(client.getWindow().getGuiScaledWidth() / 2f - 210,
                client.getWindow().getGuiScaledHeight() / 2f - 20, 420, client.getWindow().getGuiScaledHeight() / 2f + 20));
        for (int each : new int[] {12, 40, 60}) {
            level("Farming", each, 60);
            step(clock, 0);
            step(clock, 40);
            still.add(shot(all));
            rest(clock);
        }
        compose(look + "-" + design + "-levels-still", still);
        reduced(false);
        hold(false);
    }

    /** Both ways to show off a new drop, from the first frame to the last, with a second one waiting behind the first. */
    private void drops(String look) {
        Id id = Id.of("test.motion_drop");
        var content = new AtomicReference<Element>(Element.EMPTY);
        var shown = new AtomicReference<Subscription>();
        hold(true);
        Function<Minecraft, AnimationClock> clock = client -> mod.hud().clock();
        context.runOnClient(client -> shown.set(hud().add(HudWidget.builder(id.value()).show(Show.ALWAYS).rows(2)
                .placement(Placement.screen(Anchor.TOP_CENTER, 0, 24)).content(v -> content.get()).build())));
        for (var scene : Element.Reveal.Scene.values()) {
            String name = look + "-" + scene.name().toLowerCase(java.util.Locale.ROOT);
            say(id, content, drop(scene, "WARDEN_HEART|minecraft:heart_of_the_sea", "Warden Heart", 0xFFAA00));
            film(name, clock, dropArea(), 0, 130, 280, 430, 520, 640, 760, 900, 1050, 1250, 1400, 1800, 2210, 2290, 2370, 2450, 2530, 2610,
                    2690, 2770, 2850, 2930, 3050, 3200, 3500, 3900, 4050, 4200, 4340, 4450, 4590);
            // The next one takes its place without a pause.
            say(id, content, drop(scene, "minecraft:totem_of_undying", "Totem", 0xAA00AA));
            film(name + "-next", clock, dropArea(), 0, 280, 640, 900, 1250, 1600, 2300, 3900);
            context.runOnClient(client -> say2(id, content));
            rest(clock);
            List<BufferedImage> others = new ArrayList<>();
            for (int scale : new int[] {2, 3, 4}) {
                scale(scale);
                for (String title : List.of("Bow", "Hyperion of the Extremely Withered Fragged Wise Dragon ×12")) {
                    say(id, content, drop(scene, "minecraft:bow", title, 0x5555FF));
                    step(clock, 0);
                    step(clock, 1500);
                    others.add(shot(dropArea()));
                    context.runOnClient(client -> say2(id, content));
                    rest(clock);
                }
                compose(name + "-gui" + scale, others);
                others.clear();
            }
            scale(2);
            reduced(true);
            say(id, content, drop(scene, "minecraft:diamond_chestplate", "Shining Chestplate", 0x55FFFF));
            for (int i = 0; i < 8; i++) {
                step(clock, 100);
            }
            others.add(shot(dropArea()));
            step(clock, 5000);
            others.add(shot(dropArea()));
            compose(name + "-still", others);
            reduced(false);
            context.runOnClient(client -> say2(id, content));
            rest(clock);
        }
        if (look.equals("overhaul")) {
            List<BufferedImage> colors = new ArrayList<>();
            for (String item : List.of("minecraft:totem_of_undying", "minecraft:diamond_sword", "minecraft:emerald", "minecraft:redstone_block",
                    "minecraft:amethyst_shard", "minecraft:golden_apple", "WARDEN_HEART", "SCYTHE_BLADE", "minecraft:glow_berries",
                    "minecraft:trident", "NECRON_HANDLE", "minecraft:music_disc_pigstep")) {
                say(id, content, drop(Element.Reveal.Scene.PARTY, item, item.substring(item.indexOf(':') + 1), 0xFF55FF));
                step(clock, 0);
                step(clock, 280);
                context.waitTicks(20);
                step(clock, 420);
                colors.add(shot(dropArea()));
            }
            compose("party-colors", colors);
        }
        context.runOnClient(client -> shown.get().close());
        context.waitTicks(2);
        hold(false);
        // And the log's own banner with each of them.
        for (String drop : List.of("slot", "card", "party", "door")) {
            context.runOnClient(client -> mod.kernel().settings().set(Looks.NEW_DROP, drop));
            drop(look + "-" + drop);
        }
        context.runOnClient(client -> mod.kernel().settings().set(Looks.NEW_DROP, Looks.NEW_DROP.defaultValue()));
    }

    private static Element drop(Element.Reveal.Scene scene, String item, String title, int rgb) {
        return new Element.Reveal(scene, item, title, "Revenant Horror 7/12 · 1,532 kills", rgb, 4600,
                java.util.stream.Stream.of("minecraft:rotten_flesh", "minecraft:golden_sword", "minecraft:diamond", "minecraft:enchanted_book",
                        "minecraft:emerald", item, "minecraft:iron_chestplate", "minecraft:skeleton_skull", "minecraft:bone")
                        .map(id -> new Element.Reveal.Slot(id, !id.contains("iron") && !id.endsWith("e") || id.equals(item))).toList(), 5);
    }

    private void say2(Id id, AtomicReference<Element> content) {
        content.set(Element.EMPTY);
        hud().invalidate(id);
    }

    private Rect dropArea() {
        return context.computeOnClient(client -> new Rect(client.getWindow().getGuiScaledWidth() / 2f - 130, 10, 260, 110));
    }

    private void reduced(boolean on) {
        context.runOnClient(client -> mod.kernel().settings().set(Appearance.REDUCE_MOTION, on));
        context.waitTicks(2);
    }

    private void scale(int scale) {
        context.runOnClient(client -> {
            client.options.guiScale().set(scale);
            client.resizeGui();
        });
        context.waitTicks(3);
    }

    /** Shoots at each of {@code times}, milliseconds from now. */
    private void film(String name, Function<Minecraft, AnimationClock> clock, Rect area, double... times) {
        double[] steps = times.clone();
        for (int i = times.length - 1; i > 0; i--) {
            steps[i] -= times[i - 1];
        }
        sheet(name, clock, area, steps);
    }

    /** A new drop of the collection log falls into its slot. */
    private void drop(String look) {
        Id id = Id.of("everyday.collection_banner");
        hold(true);
        Function<Minecraft, AnimationClock> clock = client -> mod.hud().clock();
        context.runOnClient(client -> {
            mod.hud().runtime().preview(java.util.Set.of(id));
            mod.hud().runtime().wake(java.util.Set.of(id));
        });
        Rect area = context.computeOnClient(client -> new Rect(client.getWindow().getGuiScaledWidth() / 2f - 115, 0, 230, 96));
        sheet(look + "-drop-slot", clock, area, 0, 90, 90, 90, 90, 90, 90, 90, 60, 60, 90, 90, 90, 90, 90, 90);
        context.runOnClient(client -> mod.hud().runtime().preview(java.util.Set.of()));
        for (int i = 0; i < 80; i++) {
            step(clock, 100);
        }
        hold(false);
    }

    /** The way to another island: over the game's loading screen, then off the running game. */
    private void wipe(String look) {
        context.runOnClient(client -> WarpWipe.anywhere = true);
        context.waitTicks(3);
        hold(true);
        Function<Minecraft, AnimationClock> clock = client -> mod.hud().clock();
        context.runOnClient(client -> WarpWipe.sent("warp " + (look.equals("lite") ? "ch" : "garden")));
        context.setScreen(GameScreenSheet::loadingScreen);
        sheet(look + "-warp-in", clock, null, 0, 80, 80, 80, 100, 100, 100, 100);
        context.setScreen(() -> null);
        sheet(look + "-warp-out", clock, null, 0, 90, 90, 90, 90, 90, 90);
        hold(false);
        context.runOnClient(client -> WarpWipe.anywhere = false);
        context.waitTicks(3);
    }

    /** The command wheel opening, then one tile leaning out. */
    private void wheel(String look) {
        KeyMapping key = context.computeOnClient(client -> KeyMapping.get("key.skyblockultimate.radial"));
        var bound = context.computeOnClient(client -> KeyMappingHelper.getBoundKeyOf(key));
        bind(key, InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_R));
        double x = context.computeOnClient(client -> client.getWindow().getScreenWidth() / 2.0);
        double y = context.computeOnClient(client -> client.getWindow().getScreenHeight() / 2.0);
        context.getInput().setCursorPos(x, y);
        context.getInput().holdKey(InputConstants.KEY_R);
        hold(true);
        List<MenuButton> slices = new ArrayList<>();
        for (String word : List.of("Hub", "Garden", "Storage", "Pets", "Wardrobe", "Dungeon Hub")) {
            slices.add(new MenuButton(word.toLowerCase(java.util.Locale.ROOT).replace(" ", "_"), word, "COMPASS", "hub", MenuButtons.State.NORMAL, false));
        }
        context.setScreen(() -> new RadialScreen(mod.hud(), key, slices, new boolean[] {true, true, true, true, true, true},
                true, false, () -> true, slice -> {}));
        Rect area = context.computeOnClient(client -> new Rect(client.getWindow().getGuiScaledWidth() / 2f - 110,
                client.getWindow().getGuiScaledHeight() / 2f - 100, 220, 200));
        Function<Minecraft, AnimationClock> clock = client -> mod.hud().clock();
        sheet(look + "-wheel-open", clock, area, 0, 30, 30, 40, 60, 80);
        context.getInput().setCursorPos(x + 160, y);
        context.waitTicks(1);
        sheet(look + "-wheel-lean", clock, area, 0, 40, 40, 80);
        hold(false);
        close();
        context.getInput().releaseKey(InputConstants.KEY_R);
        bind(key, bound);
    }

    private void bind(KeyMapping key, InputConstants.Key to) {
        context.runOnClient(client -> {
            key.setKey(to);
            KeyMapping.resetMapping();
        });
    }

    private void pause() {
        hold(true);
        context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
        context.waitTicks(2);
        sheet("overhaul-pause-open", client -> mod.hud().clock(), null, 0, 40, 40, 40, 40, 80);
        hold(false);
        close();
    }

    // ---- frames ---------------------------------------------------------------------------------

    private static SettingsScreen settingsOf(Minecraft client) {
        return (SettingsScreen) client.gui.screen();
    }

    private void hold(boolean on) {
        context.computeOnClient(client -> {
            mod.hud().clock().hold(on);
            return null;
        });
    }

    private void close() {
        context.setScreen(() -> null);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(3);
    }

    private double scale() {
        return context.computeOnClient(client -> (double) client.getWindow().getGuiScale());
    }

    private void point(float x, float y) {
        double scale = scale();
        // Two moves: the game ignores the first pointer move after a screen opens.
        context.getInput().setCursorPos((x - 2) * scale, y * scale);
        context.waitTicks(1);
        context.getInput().setCursorPos(x * scale, y * scale);
        context.waitTicks(1);
    }

    private void click(float x, float y) {
        point(x, y);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
    }

    private void step(Function<Minecraft, AnimationClock> clock, double ms) {
        // A frame for each 100 ms, as in play: after a longer gap the HUD fades in again (Arrival).
        for (double left = ms; left > 100; left -= 100) {
            jump(clock, 100);
        }
        double last = ms - 100 * Math.max(0, Math.ceil(ms / 100) - 1);
        jump(clock, last);
    }

    private void jump(Function<Minecraft, AnimationClock> clock, double ms) {
        context.computeOnClient(client -> {
            for (double left = ms; left > 0; left -= 100) {
                clock.apply(client).advanceMillis(Math.min(100, left));
            }
            return null;
        });
        context.waitTicks(1);
    }

    /** Shoots a frame after each of {@code steps} (milliseconds since the one before). */
    private void sheet(String name, Function<Minecraft, AnimationClock> clock, Rect area, double... steps) {
        List<BufferedImage> frames = new ArrayList<>();
        for (double ms : steps) {
            step(clock, ms);
            frames.add(shot(area));
        }
        compose(name, frames);
    }

    /** One frame, cropped to {@code area} in GUI pixels (all of it when null). */
    private BufferedImage shot(Rect area) {
        Path file = context.takeScreenshot("sbu-r8-frame");
        try {
            BufferedImage image = ImageIO.read(file.toFile());
            Files.deleteIfExists(file);
            if (area == null) {
                return image;
            }
            double s = scale();
            int x = (int) Math.max(0, area.x() * s);
            int y = (int) Math.max(0, area.y() * s);
            int w = (int) Math.min(image.getWidth() - x, area.width() * s);
            int h = (int) Math.min(image.getHeight() - y, area.height() * s);
            // A copy: a sub-image would keep the whole screen in memory for every frame of a film.
            BufferedImage part = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = part.createGraphics();
            g.drawImage(image, -x, -y, null);
            g.dispose();
            return part;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void compose(String name, List<BufferedImage> frames) {
        int w = frames.getFirst().getWidth();
        int h = frames.getFirst().getHeight();
        compose(name, frames, w > h * 3 / 2 && w > 600 ? 2 : Math.min(4, frames.size()));
    }

    private void compose(String name, List<BufferedImage> frames, int columns) {
        int w = frames.getFirst().getWidth();
        int h = frames.getFirst().getHeight();
        double zoom = Math.max(1, Math.min(4, Math.floor(1800.0 / columns / w)));
        if (w * columns > 1920) {
            zoom = 1920.0 / columns / w;
        }
        int cw = (int) (w * zoom);
        int ch = (int) (h * zoom);
        int rows = (frames.size() + columns - 1) / columns;
        BufferedImage out = new BufferedImage(columns * (cw + 6) + 6, rows * (ch + 6) + 6, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(0x202020));
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, zoom >= 1
                ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (int i = 0; i < frames.size(); i++) {
            g.drawImage(frames.get(i), 6 + i % columns * (cw + 6), 6 + i / columns * (ch + 6), cw, ch, null);
        }
        g.dispose();
        try {
            Path folder = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("screenshots");
            Files.createDirectories(folder);
            ImageIO.write(out, "png", folder.resolve("sbu-r8-motion-" + name + ".png").toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
