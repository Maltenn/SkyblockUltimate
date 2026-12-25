package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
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
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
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
