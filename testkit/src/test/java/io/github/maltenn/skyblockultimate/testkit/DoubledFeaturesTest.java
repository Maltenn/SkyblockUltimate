package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.overlap.DoubledFeatures;
import io.github.maltenn.skyblockultimate.core.overlap.DoubledPage;
import io.github.maltenn.skyblockultimate.core.overlap.OtherMod;
import io.github.maltenn.skyblockultimate.core.overlap.Overlaps;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DoubledFeaturesTest {
    private static final Facts.Location HUB = new Facts.Location("mini1", "SKYBLOCK", null, "hub", "Hub");
    @TempDir Path folder;
    private final Set<String> cards = new HashSet<>();
    private final List<String> said = new ArrayList<>();
    private final Map<OtherMod, Map<String, Boolean>> theirs = new HashMap<>();
    private ReplayHarness game;
    private DoubledFeatures doubled;

    private static FeatureDescriptor ours(String id, boolean on) {
        return new FeatureDescriptor(Id.of(id), Scope.always(), RulesRating.SAFE, on, () -> context -> { }, List::of);
    }

    @BeforeEach
    void start() {
        doubled = new DoubledFeatures(() -> game.kernel(),
                () -> new Overlaps.Found(List.copyOf(theirs.keySet().stream().sorted().toList()), Map.copyOf(theirs)), Runnable::run,
                (text, button, command) -> said.add(text + " [" + button + "] " + command), card -> cards.contains(card.value()));
        game = ReplayHarness.withServices(folder, InstantSource.system(),
                new ModuleDescriptor(Id.of("sbu"), Set.of(), List.of(doubled.feature())),
                new ModuleDescriptor(Id.of("items"), Set.of(), List.of(ours("items.anvil", true), ours("items.value", true),
                        ours("items.quick_craft", false))),
                new ModuleDescriptor(Id.of("fishing"), Set.of(), List.of(ours("fishing.tracker", true))),
                new ModuleDescriptor(Id.of("garden"), Set.of(), List.of(ours("garden.visitor_guard", true))));
    }

    private void join() {
        said.clear();
        // As after a restart of the game: the feature starts anew.
        game.accept(new Facts.Location("lobby", "LOBBY", "lobby", null, null));
        var toggle = io.github.maltenn.skyblockultimate.api.setting.Setting.toggle(DoubledFeatures.FEATURE + ".enabled", true);
        game.kernel().settings().set(toggle, false);
        game.kernel().features().refresh();
        game.kernel().settings().set(toggle, true);
        game.kernel().features().refresh();
        game.accept(HUB).ticks(520);
        assertEquals(List.of(), game.errors());
    }

    @Test
    void quietWithoutAnotherMod() {
        join();
        assertEquals(List.of(), said);
        assertEquals(List.of(), doubled.now());
    }

    @Test
    void saysItOncePerModAndNeverSwitchesAnything() {
        theirs.put(OtherMod.SKYHANNI, Map.of("items.anvil", true, "items.value", true, "items.quick_craft", true));
        join();
        assertEquals(List.of("SkyHanni does 2 things we do too [Choose] /sbu doubles"), said, "ours that are off count for nothing");
        assertTrue(doubled.isOn("items.anvil"));
        join();
        assertEquals(List.of(), said);
        theirs.put(OtherMod.SKYBLOCKER, Map.of("items.anvil", true, "items.value", false));
        join();
        assertEquals(List.of("Skyblocker does 1 thing we do too [Choose] /sbu doubles"), said);
    }

    @Test
    void offersBackWhatNobodyDoesAnyMore() {
        theirs.put(OtherMod.SKYHANNI, Map.of("items.anvil", true, "items.value", true));
        join();
        doubled.set(doubled.now(), false, doubled.found());
        assertFalse(doubled.isOn("items.anvil"));
        assertEquals(2, doubled.now().size(), "still listed, to be turned on again");
        join();
        assertEquals(List.of(), said);
        // Their settings changed shape: not known is not off.
        theirs.put(OtherMod.SKYHANNI, Map.of("items.value", true));
        join();
        assertEquals(List.of(), said);
        assertEquals(1, doubled.now().size());
        theirs.clear();
        join();
        assertEquals(List.of("You turned off 2 things because another mod did it. It no longer does [Choose] /sbu doubles"), said);
        join();
        assertEquals(List.of(), said, "once");
        var back = doubled.now();
        assertEquals(List.of("SkyHanni is gone"), back.getFirst().theirs());
        doubled.set(back, true, doubled.found());
        assertTrue(doubled.isOn("items.anvil") && doubled.isOn("items.value"));
        assertEquals(List.of(), doubled.now());
    }

    @Test
    void aCardOffTheScreenIsNotDoubled() {
        theirs.put(OtherMod.SKYHANNI, Map.of("fishing.tracker", true));
        join();
        assertEquals(List.of(), said);
        assertEquals(List.of(), doubled.now());
        cards.add("fishing.tracker");
        assertEquals(List.of("fishing.tracker"), doubled.now().stream().map(DoubledFeatures.Doubled::feature).toList());
    }

    @Test
    void allOffLeavesWhatDoesMoreThanTheirs() {
        theirs.put(OtherMod.SKYHANNI, Map.of("items.anvil", true, "garden.visitor_guard", true));
        var page = new DoubledPage(doubled, id -> id);
        var root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), new AnimationClock(),
                new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 480, 270));
        assertTrue(drawn(root).contains("In part · SkyHanni: Visitor Reward Warning"));
        click(root, page.children().get(1));
        assertFalse(doubled.isOn("items.anvil"));
        assertTrue(doubled.isOn("garden.visitor_guard"));
    }

    @Test
    void whyItIsOffIsForgottenOnceItIsOnAgain() {
        theirs.put(OtherMod.SKYHANNI, Map.of("items.anvil", true));
        join();
        doubled.set(doubled.now(), false, doubled.found());
        var toggle = io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("items.anvil.enabled", true);
        game.kernel().settings().set(toggle, true);
        join();
        game.kernel().settings().set(toggle, false);
        theirs.clear();
        join();
        assertEquals(List.of(), said, "the player turned it off for another reason");
    }

    @Test
    void thePageHasASwitchForEachAndForAll() {
        theirs.put(OtherMod.SKYHANNI, Map.of("items.anvil", true, "items.value", true));
        theirs.put(OtherMod.SKYBLOCKER, Map.of("items.anvil", true));
        var page = new DoubledPage(doubled, id -> id.equals("items.anvil") ? "Anvil helper" : "Estimated value");
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        var root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 480, 270));
        String drawn = drawn(root);
        assertTrue(drawn.contains("Anvil helper") && drawn.contains("SkyHanni: Anvil Combine Helper"), drawn);
        assertTrue(drawn.contains("/sh, /skyblocker config"), drawn);
        click(root, page.children().get(1));
        assertFalse(doubled.isOn("items.anvil") || doubled.isOn("items.value"));
        click(root, page.children().get(2));
        assertTrue(doubled.isOn("items.anvil") && doubled.isOn("items.value"));
        drawn(root);
        click(root, page.children().getFirst().children().getFirst());
        assertTrue(!doubled.isOn("items.anvil") && doubled.isOn("items.value"), "the row is the switch");
    }

    /** Every text and shape the page draws, one call per line. */
    private static String drawn(UiRoot root) {
        var calls = new StringBuilder();
        root.render((Painter) Proxy.newProxyInstance(Painter.class.getClassLoader(), new Class<?>[] {Painter.class},
                (self, method, args) -> {
                    calls.append(Arrays.toString(args)).append('\n');
                    return method.isDefault() ? InvocationHandler.invokeDefault(self, method, args) : null;
                }));
        return calls.toString();
    }

    private static void click(UiRoot root, Component target) {
        Rect b = target.bounds();
        root.pointerDown(new PointerEvent(b.x() + 5, b.y() + 5, PointerEvent.LEFT, 0));
        root.pointerUp(new PointerEvent(b.x() + 5, b.y() + 5, PointerEvent.LEFT, 0));
    }

    @Test
    void emptyPageSaysWhy() {
        var page = new DoubledPage(doubled, id -> id);
        assertTrue(page.label().contains("are not installed"));
        theirs.put(OtherMod.SBO, Map.of());
        assertTrue(new DoubledPage(doubled, id -> id).label().contains("Nothing is doubled with SBO"));
    }
}
