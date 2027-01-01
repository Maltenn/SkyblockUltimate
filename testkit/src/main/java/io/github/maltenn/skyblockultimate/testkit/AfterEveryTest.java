package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Eight checks after every passing test that used a {@link ReplayHarness}, so a new feature gets them
 * from its own tests (docs/testing.md):
 *
 * <ol>
 * <li>A warp to the same kind of place, which restarts every feature: nothing may be announced again,
 * and nothing may fail.
 * <li>The same with the profile lines last, as the live server sends them: {@link LateProfile}.
 * <li>The warp with every saved label damaged: nothing may fail.
 * <li>With every feature stopped, nothing that is kept may still hold one: {@link KeptStates}.
 * <li>{@code /sbu tracker reset} for every tracker in use: a second later nothing may still show an amount of the
 * old session, which is what a warp would take away.
 * <li>A change to a profile never seen before: nothing may still show what was read from the old one's saves.
 * <li>Every running feature switched off and on again: nothing may fail. It may say again what still
 * holds, because switching off starts it over ({@code Told}).
 * <li>Every setting of the running features at its ends ({@link SettingEnds}): nothing may fail.
 * </ol>
 */
public final class AfterEveryTest implements BeforeEachCallback, AfterEachCallback {
    /** Long enough for checks that run every few seconds. */
    private static final int SETTLE_TICKS = 100;
    private static final int RESET_TICKS = 20;
    private static final ThreadLocal<List<ReplayHarness>> BUILT = new ThreadLocal<>();

    static void built(ReplayHarness harness) {
        List<ReplayHarness> list = BUILT.get();
        if (list != null) {
            list.add(harness);
        }
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        BUILT.set(new ArrayList<>());
    }

    @Override
    public void afterEach(ExtensionContext context) {
        List<ReplayHarness> harnesses = BUILT.get();
        BUILT.remove();
        if (harnesses == null || harnesses.isEmpty()) {
            return;
        }
        try {
            if (context.getExecutionException().isEmpty()
                    && !context.getRequiredTestMethod().isAnnotationPresent(NoWarpAfter.class)) {
                check(harnesses.getLast());
            }
        } finally {
            // A stored tracker can reach its own weak key through the harness.
            for (ReplayHarness game : harnesses) {
                AcrossWarps.accountChanged(game.session().values());
            }
        }
    }

    static void check(ReplayHarness game) {
        if (!game.hasServices() || !game.scene().onSkyblock() || !game.errors().isEmpty()) {
            return;
        }
        // What was already on its way when the test ended.
        game.ticks(SETTLE_TICKS);
        // Another profile may be told the same: compare within the current one.
        int known = game.said().size();
        List<String> before = game.said().subList(game.profileFrom(), known);
        warp(game);
        List<String> all = game.said();
        List<String> again = all.subList(known, all.size()).stream().filter(before::contains).distinct().toList();
        if (!again.isEmpty()) {
            throw new AssertionError("Announced again after a warp: " + again);
        }
        fail(game, "after a warp");
        LateProfile.check(game);
        fail(game, "with the profile id after the rest");
        Runnable repair = game.services().trackers().damageLabels();
        warp(game);
        fail(game, "with damaged saved labels");
        repair.run();
        // As the first moment of a warp, which then starts them again.
        game.kernel().features().shutdown();
        fail(game, "while stopping");
        KeptStates.check(game);
        warp(game);
        // On the real clock countdowns move between two looks, so what differs proves nothing.
        if (!clockRuns(game)) {
            resetTrackers(game);
            changeProfile(game);
        }
        switchOffAndOn(game);
        fail(game, "after switching off and on");
        for (int round = 0, rounds = SettingEnds.rounds(game); round < rounds; round++) {
            SettingEnds.turn(game, round);
            fail(game, "with every setting at an end, round " + round);
        }
    }

    /** Whether the test plays on the real clock. */
    private static boolean clockRuns(ReplayHarness game) {
        InstantSource clock = game.kernel().services().get(InstantSource.class);
        Instant before = clock.instant();
        game.ticks(RESET_TICKS);
        if (clock.instant().equals(before) && Duration.between(before, Instant.now()).abs().toMinutes() < 1) {
            // The system's clock may stand still for some milliseconds, longer than a few ticks take here.
            LockSupport.parkNanos(Duration.ofMillis(30).toNanos());
        }
        return !clock.instant().equals(before);
    }

    /** The warp before and the one after differ only by the reset, so what they show differently came from a session. */
    private static void resetTrackers(ReplayHarness game) {
        var trackers = game.services().trackers();
        List<Id> counting = trackers.counting();
        if (counting.isEmpty()) {
            return;
        }
        Map<String, Object> before = values(game);
        counting.forEach(id -> trackers.tracker(id).resetSession());
        game.ticks(RESET_TICKS);
        Map<String, Object> shown = values(game);
        warp(game);
        Map<String, Object> fresh = values(game);
        List<String> stale = before.entrySet().stream()
                .filter(e -> e.getValue().equals(shown.get(e.getKey())) && !e.getValue().equals(fresh.get(e.getKey())))
                .map(Map.Entry::getKey).toList();
        if (!stale.isEmpty()) {
            // What every warp changes, such as a count of visits, says nothing about the reset.
            warp(game);
            Map<String, Object> later = values(game);
            stale = stale.stream().filter(key -> Objects.equals(fresh.get(key), later.get(key)))
                    .map(key -> key + " = " + before.get(key)).toList();
        }
        if (!stale.isEmpty()) {
            throw new AssertionError("Still shown after resetting " + counting + " (Tracker.onReset): " + stale);
        }
        fail(game, "after a tracker reset");
    }

    /**
     * The profile's id comes after the tab list, so every feature first reads the old profile's saves. A second warp on
     * the new profile reads its own from the start: what differs is what nobody read again when the id came.
     */
    private static void changeProfile(ReplayHarness game) {
        if (!game.scene().profileKnown()) {
            return;
        }
        Map<String, Object> old = values(game);
        otherProfile(game);
        Map<String, Object> first = values(game);
        otherProfile(game);
        Map<String, Object> second = values(game);
        List<String> mixed = old.entrySet().stream()
                .filter(e -> e.getValue().equals(first.get(e.getKey())) && !e.getValue().equals(second.get(e.getKey())))
                .map(e -> e.getKey() + " = " + e.getValue()).toList();
        if (!mixed.isEmpty()) {
            throw new AssertionError("Still shown from the profile before: " + mixed);
        }
        fail(game, "after a change of profile");
    }

    private static void otherProfile(ReplayHarness game) {
        game.forgetProfiles(true);
        game.scene().again().stream().filter(fact -> !Scene.namesProfile(fact)).forEach(game::accept);
        game.ticks(RESET_TICKS);
        game.forgetProfiles(false);
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Tomato"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 0f0f0f0f-1111-4222-8333-444455556666"), false));
        game.ticks(SETTLE_TICKS);
    }

    private static Map<String, Object> values(ReplayHarness game) {
        var values = game.session().values();
        Map<String, Object> all = new TreeMap<>();
        for (Id id : values.published()) {
            values.get(id).ifPresent(value -> all.put(id.value(), value));
        }
        return all;
    }

    private static void warp(ReplayHarness game) {
        game.scene().again().forEach(game::accept);
        game.ticks(SETTLE_TICKS);
    }

    private static void switchOffAndOn(ReplayHarness game) {
        List<Setting<Boolean>> running = game.kernel().features().health().stream()
                .filter(f -> f.state() == FeatureState.ACTIVE)
                .map(f -> Setting.toggle(f.id().value() + ".enabled", true)).toList();
        running.forEach(on -> game.kernel().settings().set(on, false));
        game.kernel().features().refresh();
        game.ticks(1);
        running.forEach(on -> game.kernel().settings().set(on, true));
        game.kernel().features().refresh();
        game.ticks(SETTLE_TICKS);
    }

    private static void fail(ReplayHarness game, String when) {
        if (!game.errors().isEmpty()) {
            throw new AssertionError("Failed " + when + ": " + game.errors());
        }
    }
}
