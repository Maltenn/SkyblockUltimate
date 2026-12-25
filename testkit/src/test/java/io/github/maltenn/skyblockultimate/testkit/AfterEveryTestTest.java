package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.feature.Told;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileSwitch;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The check behind every feature test must catch the mistakes it is there for, and only those. */
class AfterEveryTestTest {
    private static final Id FEATURE = Id.of("test.boss");
    private static final Told TOLD = new Told(Duration.ofMinutes(5));
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;

    private ReplayHarness game(Feature feature) {
        return game(new FeatureDescriptor(FEATURE, Scope.islands("hub"), RulesRating.SAFE, true, () -> feature));
    }

    private ReplayHarness game(FeatureDescriptor descriptor) {
        return ReplayHarness.withServices(folder, () -> now,
                        new ModuleDescriptor(Id.of("test"), Set.of(), List.of(descriptor)))
                .accept(new Facts.HypixelHello("PRODUCTION"))
                .warp("mini1A", "hub", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
    }

    private static void announce(FeatureContext context) {
        context.service(Alerts.class).title("Boss!", 2);
    }

    @Test
    @NoWarpAfter("repeats itself on purpose")
    void newsToldTwiceFails() {
        var game = game(AfterEveryTestTest::announce);
        var error = assertThrows(AssertionError.class, () -> AfterEveryTest.check(game));
        assertTrue(error.getMessage().contains("Boss!"), error.getMessage());
    }

    @Test
    void newsRememberedAcrossTheWarpPasses() {
        var game = game(context -> {
            if (!TOLD.open(context).again("boss")) announce(context);
        });
        assertDoesNotThrow(() -> AfterEveryTest.check(game));
    }

    @Test
    @NoWarpAfter("breaks on purpose")
    void aFeatureThatCannotBeSwitchedOnAgainFails() {
        var warps = new AcrossWarps<>(AtomicBoolean::new);
        var game = game(context -> {
            var values = context.service(Values.class);
            var settings = context.service(Settings.class);
            if (warps.of(values).get()) throw new IllegalStateException("still off");
            context.own(() -> {
                if (!settings.get(Setting.toggle(FEATURE.value() + ".enabled", true))) warps.of(values).set(true);
            });
        });
        var error = assertThrows(AssertionError.class, () -> AfterEveryTest.check(game));
        assertTrue(error.getMessage().contains("switching off and on"), error.getMessage());
    }

    @Test
    void oldOrFinishedNewsIsNewsAgain() {
        var game = game(context -> {
            var news = TOLD.open(context);
            if (!news.again("boss")) announce(context);
        });
        game.ticks(60);
        now = now.plus(Duration.ofMinutes(6));
        game.warp("mini1A", "hub", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        assertTrue(game.alerts().stream().filter(a -> a.contains("Boss!")).count() == 2, game.alerts().toString());
    }

    @Test
    @NoWarpAfter("breaks on purpose")
    void aSaveThatBreaksTheFeatureFails() {
        var game = game(context -> {
            Tracker tracker = context.service(Trackers.class).tracker(FEATURE);
            context.on(ProfileChanged.class, change -> tracker.label("runs").ifPresentOrElse(
                    Integer::parseInt, () -> tracker.setLabel("runs", "12")));
        });
        var error = assertThrows(AssertionError.class, () -> AfterEveryTest.check(game));
        assertTrue(error.getMessage().contains("damaged"), error.getMessage());
    }

    private static final ValueKey<String> PLACE = ValueKey.of("test.place", String.class);

    /** Reads the place off the tab list, and forgets it when {@code forget} says so. */
    private ReplayHarness place(BiConsumer<FeatureContext, Runnable> forget) {
        var game = game(context -> {
            var place = context.own(context.service(Values.class).publish(PLACE));
            context.on(TabWidgetChanged.class, change -> change.widget().ifPresent(w -> place.set(w.header())));
            forget.accept(context, place::clear);
        });
        return game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Area: Hub"))));
    }

    @Test
    @NoWarpAfter("forgets on purpose")
    void forgettingTheTabListWhenTheIdComesFails() {
        var game = place((context, clear) -> context.own(context.service(Values.class)
                .observe(SkyblockValues.PROFILE_ID, id -> clear.run())));
        var error = assertThrows(AssertionError.class, () -> AfterEveryTest.check(game));
        assertTrue(error.getMessage().contains("test.place is null instead of"), error.getMessage());
    }

    @Test
    void forgettingItOnARealSwitchPasses() {
        var game = place(ProfileSwitch::on);
        assertTrue(game.session().values().get(PLACE).isPresent());
        assertDoesNotThrow(() -> AfterEveryTest.check(game));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Pear"), false));
        assertTrue(game.session().values().get(PLACE).isEmpty());
    }

    private static final AcrossWarps<AtomicReference<Object>> KEPT = new AcrossWarps<>(AtomicReference::new);
    private static final AcrossWarps<AtomicReference<Object>> SOUND = new AcrossWarps<>(AtomicReference::new);
    private static final AtomicReference<Object> LAST = new AtomicReference<>();

    /** The path to what the feature left behind. */
    private String held(Feature feature) {
        var game = game(feature);
        return assertThrows(AssertionError.class, () -> AfterEveryTest.check(game)).getMessage();
    }

    @Test
    @NoWarpAfter("keeps its feature on purpose")
    void keepingALambdaOfTheFeatureFails() {
        class Boss implements Feature {
            private long health = 5;

            @Override
            public void activate(FeatureContext context) {
                LongSupplier left = () -> health;
                KEPT.of(context.service(Values.class)).set(Map.of("boss", List.of(left)));
            }
        }
        String message = held(new Boss());
        assertTrue(message.contains("AfterEveryTestTest.KEPT > kept > value > [boss] > [] > "), message);
        assertTrue(message.contains(" is AfterEveryTestTest$1Boss"), message);
    }

    @Test
    @NoWarpAfter("keeps its context on purpose")
    void keepingTheContextFails() {
        String message = held(context -> KEPT.of(context.service(Values.class)).set((Runnable) context::scheduler));
        assertTrue(message.contains("ActiveContext"), message);
    }

    @Test
    @NoWarpAfter("keeps the settings on purpose")
    void keepingAServiceFails() {
        String message = held(context -> {
            Settings settings = context.service(Settings.class);
            BooleanSupplier on = () -> settings.get(Setting.toggle("test.boss.on", true));
            KEPT.of(context.service(Values.class)).set(on);
        });
        assertTrue(message.contains("SettingsStore"), message);
    }

    @Test
    @NoWarpAfter("keeps its context on purpose")
    void aStaticFieldThatHoldsTheContextFails() {
        try {
            String message = held(context -> LAST.set(new Object[] {context}));
            assertTrue(message.contains("AfterEveryTestTest.LAST > value > [] is "), message);
        } finally {
            LAST.set(null); // seen from every other test here
        }
    }

    @Test
    void keepingPlainDataAndABareSubscriptionPasses() {
        assertDoesNotThrow(() -> AfterEveryTest.check(game(context -> {
            var values = context.service(Values.class);
            var runs = new AtomicLong();
            var data = new HashMap<String, Object>(Map.of("runs", runs, "names", List.of("Boss")));
            data.put("itself", data);
            // Waits for the next island while the feature is off, as Thunder Sparks does.
            context.own(() -> data.put("leaving",
                    values.observe(SkyblockValues.ISLAND, island -> runs.incrementAndGet())));
            SOUND.of(values).set(data);
        })));
    }

    @Test
    @NoWarpAfter("keeps a subscription of the feature on purpose")
    void keepingASubscriptionMadeWhileTheFeatureRunsFails() {
        String message = held(context -> {
            var values = context.service(Values.class);
            KEPT.of(values).set(context.own(values.observe(SkyblockValues.ISLAND, island -> { })));
        });
        assertTrue(message.contains("ActiveContext"), message);
    }

    @Test
    void keptStatesAreLookedForInEveryModule() {
        var looked = KeptStates.looked(game(context -> { })).stream().map(Class::getName).toList();
        for (String area : List.of("everyday", "items", "combat", "fishing", "world", "garden", "dungeons",
                "performance", "mining", "foraging", "social")) {
            assertTrue(looked.stream().anyMatch(name -> name.contains(".features." + area + ".")), area);
        }
    }

    private static final ValueKey<Long> RUNS = ValueKey.of("test.runs", Long.class);

    @Test
    @NoWarpAfter("ignores the reset on purpose")
    void anAmountLeftAfterATrackerResetFails() {
        var game = game(context -> {
            Tracker tracker = context.service(Trackers.class).tracker(FEATURE);
            context.own(context.service(Values.class).publish(RUNS)).set((long) tracker.session("runs"));
        });
        game.services().trackers().tracker(FEATURE).add("runs", 3);
        var error = assertThrows(AssertionError.class, () -> AfterEveryTest.check(game));
        assertTrue(error.getMessage().contains("test.runs = 3"), error.getMessage());
    }

    @Test
    void anAmountThatFollowsTheResetPasses() {
        var game = game(context -> {
            Tracker tracker = context.service(Trackers.class).tracker(FEATURE);
            var runs = context.own(context.service(Values.class).publish(RUNS));
            Runnable show = () -> runs.set((long) tracker.session("runs"));
            show.run();
            context.own(tracker.onReset(show));
            context.own(context.service(Values.class).observe(SkyblockValues.PROFILE_ID, id -> show.run()));
        });
        game.services().trackers().tracker(FEATURE).add("runs", 3);
        assertDoesNotThrow(() -> AfterEveryTest.check(game));
    }

    @Test
    void whatEveryWarpChangesIsNotBlamedOnTheReset() {
        var game = game(context -> {
            Tracker tracker = context.service(Trackers.class).tracker(FEATURE);
            tracker.add("visits", 1);
            context.own(context.service(Values.class).publish(RUNS)).set((long) tracker.total("visits"));
        });
        assertDoesNotThrow(() -> AfterEveryTest.check(game));
    }

    @Test
    @NoWarpAfter("keeps the other profile's total on purpose")
    void aTotalOfTheProfileBeforeFails() {
        var game = game(context -> {
            Tracker tracker = context.service(Trackers.class).tracker(FEATURE);
            context.own(context.service(Values.class).publish(RUNS)).set((long) tracker.total("runs"));
        });
        game.services().trackers().tracker(FEATURE).replace("runs", 3);
        var error = assertThrows(AssertionError.class, () -> AfterEveryTest.check(game));
        assertTrue(error.getMessage().contains("profile before") && error.getMessage().contains("test.runs = 3"),
                error.getMessage());
    }

    @Test
    @NoWarpAfter("breaks on purpose")
    void aSettingWhoseEndBreaksTheFeatureFails() {
        Setting<Long> size = Setting.wholeNumber("test.boss.size", 4, 0, 8);
        Setting<String> names = Setting.text("test.boss.names", "Boss");
        for (Setting<?> broken : List.of(size, names)) {
            Feature feature = context -> {
                Settings settings = context.service(Settings.class);
                context.own(settings.onChange(broken, value -> {
                    if (value instanceof Long number) assertTrue(100 / number > 0);
                    else Pattern.compile((String) value);
                }));
            };
            var descriptor = new FeatureDescriptor(FEATURE, Scope.islands("hub"), RulesRating.SAFE, true, () -> feature,
                    () -> List.of(broken));
            var error = assertThrows(AssertionError.class, () -> AfterEveryTest.check(game(descriptor)));
            assertTrue(error.getMessage().contains("setting"), error.getMessage());
        }
    }
}
