package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.PauseCommand;
import io.github.maltenn.skyblockultimate.core.PauseGate;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.custom.RuleSpec;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.data.GameData;
import io.github.maltenn.skyblockultimate.core.data.KillSwitchApplier;
import io.github.maltenn.skyblockultimate.core.data.KillSwitchEntry;
import io.github.maltenn.skyblockultimate.core.data.RemoteDirectives;
import io.github.maltenn.skyblockultimate.core.data.VersionRange;
import io.github.maltenn.skyblockultimate.core.setting.SettingsFeatureToggles;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.update.UpdateNotifier;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PauseTest {
    private static final Id MAIN = Id.of("test.main");
    private static final Id EXTRA = Id.of("test.extra");
    private static final Id GARDEN = Id.of("test.garden");
    private static final Setting<Boolean> ON = Setting.toggle("test.main.enabled", true);
    private static final Setting<Boolean> OFF = Setting.toggle("test.extra.enabled", false);
    private static final Setting<Boolean> SIGNAL = Setting.toggle("test.main.signal", false);
    private static final Facts.Chat CHAT = new Facts.Chat(GameText.of("sample"), false);
    private static final String LEFT = "sbu.pause_minutes_left";
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private SettingsStore settings;
    private int messages;
    private int changes;
    private int runs;
    private int initialTasks;

    private ReplayHarness open() {
        var env = new UpdateNotifier.Environment("0.2.1", "26.4", false);
        var features = List.of(
                new FeatureDescriptor(MAIN, Scope.always(), RulesRating.SAFE, true, () -> this::activate),
                new FeatureDescriptor(EXTRA, Scope.always(), RulesRating.SAFE, false, () -> ctx -> {}),
                new FeatureDescriptor(GARDEN, Scope.islands("garden"), RulesRating.SAFE, true, () -> ctx -> {}));
        return ReplayHarness.withServices(folder, () -> now, UpdateNotifier.module(() -> GameData.EMPTY, env),
                new ModuleDescriptor(Id.of("test"), Set.of(), features));
    }

    private void activate(FeatureContext ctx) {
        ctx.own(ctx.service(Hud.class).add(HudWidget.builder("test.main").content(v -> Element.EMPTY).build()));
        ctx.own(ctx.service(WorldShapes.class).add(List.of(new Shape.Beam(new Vec3(1, 2, 3), -1))));
        ctx.own(ctx.service(RenderLimits.class).apply(
                new RenderLimits.Limits(true, 0, 0, List.of(), 0, 0, false, Set.of(), 100)));
        ctx.own(ctx.service(ChatFilter.class).add(MAIN, line -> ChatFilter.Decision.HIDE));
        ctx.own(ctx.service(Tooltips.class).add(MAIN, item -> List.of()));
        ctx.own(ctx.service(Values.class).publish(ValueKey.of("test.live", Boolean.class))).set(true);
        ctx.own(ctx.service(Settings.class).onChange(SIGNAL, value -> changes++));
        ctx.on(ChatReceived.class, event -> messages++);
        ctx.scheduler().every(5, () -> runs++);
    }

    @BeforeEach
    void start() {
        game = open();
        settings = game.kernel().settings();
        game.accept(new Facts.HypixelHello("PRODUCTION"))
                .accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", "Hub"));
        // Includes the update checker's poll and delayed announcement.
        initialTasks = game.kernel().scheduler().pending();
    }

    @AfterEach
    void quiet() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
        assertEquals(Optional.empty(), value("sbu.alert.toast_0"));
    }

    @Test
    void typingTheSameMinutesAgainStartsTheCountdownOver() {
        assertEquals("Paused for 30 min", PauseCommand.run(settings, "30"));
        now = now.plusSeconds(20 * 60);
        game.ticks(20);
        assertEquals(Optional.of(10L), value(LEFT));
        assertEquals("Paused for 30 min", PauseCommand.run(settings, "30"));
        assertEquals(Optional.of(30L), value(LEFT));
        now = now.plusSeconds(20 * 60);
        game.ticks(20);
        assertTrue(game.kernel().pause().paused());
        game.warp("mini2", "garden", "Mango", "11111111-2222-3333-4444-555555555555");
        game.ticks(20);
        assertEquals(Optional.of(10L), value(LEFT), "a warp leaves the countdown alone");
        assertEquals("Resumed", PauseCommand.run(settings, ""));
    }

    private Optional<Object> value(String key) {
        return game.session().values().get(Id.of(key));
    }

    private void pause(boolean on) {
        settings.set(PauseGate.SWITCH, on);
        assertEquals(on, game.kernel().pause().paused());
        assertEquals(on, game.hud().widgets().contains(PauseGate.FEATURE));
        assertEquals(on ? Optional.of(true) : Optional.empty(), value("sbu.paused"));
        state(PauseGate.FEATURE, on ? FeatureState.ACTIVE : FeatureState.DISABLED);
        if (!on) assertTrue(value(LEFT).isEmpty());
    }

    private void state(Id id, FeatureState expected) {
        assertEquals(expected, game.kernel().features().state(id), id.value());
    }

    private void resources(boolean live) {
        state(MAIN, live ? FeatureState.ACTIVE : FeatureState.DISABLED);
        assertEquals(live, game.hud().widgets().contains(MAIN));
        assertEquals(live ? 1 : 0, game.services().worldShapes().shapes().size());
        assertEquals(!live, game.services().renderLimits().current().none());
        assertEquals(!live, game.services().tooltips().isEmpty());
        assertEquals(live ? Optional.of(true) : Optional.empty(), value("test.live"));
        assertEquals(live ? ChatFilter.Decision.HIDE : ChatFilter.Decision.KEEP,
                game.services().chatFilter().decide("sample"));
        assertEquals(live ? initialTasks : 0, game.kernel().scheduler().pending());
    }

    @Test
    void releasesAndRestoresWithoutWritingSettings() {
        settings.set(ON, true);
        String before = settings.toJson();
        resources(true);
        pause(true);
        state(EXTRA, FeatureState.DISABLED);
        state(GARDEN, FeatureState.DISABLED);
        resources(false);
        assertTrue(game.services().chatFilter().isEmpty());
        assertTrue(value(LEFT).isEmpty());
        assertEquals(before, settings.toJson());
        pause(false);
        resources(true);
        state(EXTRA, FeatureState.DISABLED);
        state(GARDEN, FeatureState.ENABLED);
        assertEquals(before, settings.toJson());
        assertFalse(before.contains("sbu.pause.enabled"));
    }

    @Test
    void readersFollowServerChangesWhileCallbacksAreDetached() {
        pause(true);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", "Garden")).accept(CHAT).ticks(10);
        settings.set(SIGNAL, true);
        state(GARDEN, FeatureState.DISABLED);
        assertEquals(0, messages + changes + runs);
        pause(false);
        state(GARDEN, FeatureState.ACTIVE);
        game.accept(CHAT).ticks(5);
        settings.set(SIGNAL, false);
        assertEquals(1, messages);
        assertEquals(1, changes);
        assertEquals(1, runs);
    }

    @Test
    void editsAreStoredImmediatelyAndApplyOnResume() {
        pause(true);
        settings.set(ON, false);
        settings.set(OFF, true);
        game.kernel().features().refresh();
        state(EXTRA, FeatureState.DISABLED);
        String saved = settings.toJson();
        assertTrue(saved.contains("\"test.main.enabled\":false"));
        assertTrue(saved.contains("\"test.extra.enabled\":true"));
        pause(false);
        state(MAIN, FeatureState.DISABLED);
        state(EXTRA, FeatureState.ACTIVE);
        assertEquals(saved, settings.toJson());
    }

    private void kill(Id target) {
        var directives = target == null ? RemoteDirectives.NONE : new RemoteDirectives(List.of(
                new KillSwitchEntry(Id.of("k1"), KillSwitchEntry.Kind.FEATURE, target.value(),
                        VersionRange.ALL, "Test", LocalDate.of(2026, 12, 21))), List.of(), Map.of(), List.of());
        var all = game.kernel().modules().stream().flatMap(module -> module.features().stream()).toList();
        KillSwitchApplier.apply(directives, all, new SettingsFeatureToggles(settings));
        game.kernel().features().refresh();
    }

    @Test
    void killsBeforeAndDuringPauseWinUntilWithdrawn() {
        for (boolean first : List.of(true, false)) {
            if (first) kill(MAIN);
            pause(true);
            kill(MAIN);
            resources(false);
            pause(false);
            state(MAIN, FeatureState.DISABLED);
            kill(null);
            resources(true);
        }
        kill(MAIN);
        pause(true);
        kill(null);
        resources(false);
        pause(false);
        resources(true);
    }

    @Test
    void killingPauseReleasesItUntilTheSessionSwitchTakesOverAgain() {
        kill(PauseGate.FEATURE);
        assertFalse(game.kernel().pause().paused());
        kill(null);
        resources(true);
        pause(true);
        kill(PauseGate.FEATURE);
        assertFalse(game.kernel().pause().paused());
        assertFalse(game.hud().widgets().contains(PauseGate.FEATURE));
        resources(true);
        kill(null);
        assertTrue(game.kernel().pause().paused());
        state(PauseGate.FEATURE, FeatureState.ACTIVE);
        resources(false);
        pause(false);
    }

    @Test
    void playtestOverrideSurvivesPauseInEitherOrder() {
        for (boolean first : List.of(false, true)) {
            if (first) pause(true);
            settings.override(OFF, true);
            game.kernel().features().refresh();
            if (!first) {
                state(EXTRA, FeatureState.ACTIVE);
                pause(true);
            }
            state(EXTRA, FeatureState.DISABLED);
            assertTrue(settings.get(OFF));
            pause(false);
            assertTrue(settings.isOverridden(OFF));
            state(EXTRA, FeatureState.ACTIVE);
            settings.clearOverride(OFF);
            game.kernel().features().refresh();
            state(EXTRA, FeatureState.DISABLED);
        }
    }

    @Test
    void customWidgetAndFilterReturn() {
        settings.set(ON, false);
        game.kernel().features().refresh();
        var custom = game.services().custom();
        var widget = new CustomContent.CustomWidget("demo", List.of(Template.parse("Demo")), Optional.empty());
        custom.putWidget(widget);
        custom.putRule(RuleSpec.parse("filter", "chat sample do hide"));
        String before = custom.toJson();
        for (boolean paused : List.of(false, true, false)) {
            pause(paused);
            assertEquals(!paused, game.hud().widgets().contains(widget.hudId()));
            assertEquals(paused ? ChatFilter.Decision.KEEP : ChatFilter.Decision.HIDE,
                    game.services().chatFilter().decide("sample"));
            assertEquals(before, custom.toJson());
        }
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    @Test
    void roundsUpAndResumesFromInsideTheTask() {
        settings.set(PauseGate.MINUTES, 2L);
        String before = settings.toJson();
        pause(true);
        assertEquals(1, game.kernel().scheduler().pending());
        advance(59);
        assertEquals(Optional.of(2L), value(LEFT));
        advance(1);
        assertEquals(Optional.of(1L), value(LEFT));
        advance(60);
        assertFalse(settings.get(PauseGate.SWITCH));
        assertTrue(value(LEFT).isEmpty());
        assertTrue(value("sbu.paused").isEmpty());
        assertFalse(game.hud().widgets().contains(PauseGate.FEATURE));
        resources(true);
        assertEquals(before, settings.toJson());
    }

    @Test
    void changingDurationRestartsFromNowAndZeroCancels() {
        pause(true);
        settings.set(PauseGate.MINUTES, 1L);
        advance(50);
        settings.set(PauseGate.MINUTES, 2L);
        advance(20);
        assertEquals(Optional.of(2L), value(LEFT));
        settings.set(PauseGate.MINUTES, 0L);
        advance(300);
        assertTrue(value(LEFT).isEmpty());
        resources(false);
        settings.set(PauseGate.MINUTES, 1L);
        pause(false);
        advance(120);
        resources(true);
    }

    @Test
    void restartIgnoresEvenAHandEditedPause() {
        settings.set(PauseGate.MINUTES, 4L);
        pause(true);
        var next = open();
        var store = next.kernel().settings();
        store.loadJson(settings.toJson());
        assertEquals(4L, store.get(PauseGate.MINUTES));
        assertFalse(next.kernel().pause().paused());
        store.loadJson("{\"_version\":1,\"sbu.pause.enabled\":true}");
        next.kernel().features().refresh();
        assertFalse(next.kernel().pause().paused());
        assertEquals(FeatureState.ACTIVE, next.kernel().features().state(MAIN));
        assertEquals(List.of(), next.errors());
        assertEquals(List.of(), next.alerts());
    }

    /** The render hook reads these several times a tick and trusts them after every kind of change. */
    @Test
    void renderLimitsFollowFeaturesThatStopFailOrChangeWithinATick() {
        var tags = new RenderLimits.Limits(false, 20, 0, List.of(), 0, 0, false, Set.of(), 100);
        var stricter = new RenderLimits.Limits(false, 8, 0, List.of(), 0, 0, false, Set.of(), 100);
        var rule = new java.util.concurrent.atomic.AtomicReference<RenderLimits.Handle>();
        var world = ReplayHarness.withServices(folder.resolve("limits"), () -> now, new ModuleDescriptor(Id.of("test"), Set.of(),
                List.of(new FeatureDescriptor(MAIN, Scope.always(), RulesRating.SAFE, true, () -> ctx ->
                                rule.set(ctx.own(ctx.service(RenderLimits.class).apply(tags)))),
                        new FeatureDescriptor(EXTRA, Scope.always(), RulesRating.SAFE, true, () -> ctx -> {
                            ctx.own(ctx.service(RenderLimits.class).apply(
                                    new RenderLimits.Limits(true, 0, 0, List.of(), 0, 0, true, Set.of(), 100)));
                            throw new IllegalStateException("fails after its rule");
                        }))));
        world.accept(new Facts.HypixelHello("PRODUCTION")).accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", "Hub"));
        var limits = world.kernel().services().get(RenderLimits.class);
        assertFalse(world.errors().isEmpty(), "the second feature failed to start");
        assertEquals(tags, limits.current(), "and left nothing behind");
        rule.get().set(stricter);
        assertEquals(stricter, limits.current(), "without a tick in between");
        world.kernel().settings().set(ON, false);
        world.kernel().features().refresh();
        assertTrue(limits.current().none());
        world.kernel().settings().set(ON, true);
        world.kernel().features().refresh();
        assertEquals(tags, limits.current());
        world.warp("mini2", "garden", "Mango", "11111111-2222-3333-4444-555555555555");
        assertEquals(tags, limits.current());
    }
}
