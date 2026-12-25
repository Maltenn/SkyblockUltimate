package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Three checks after every passing test that used a {@link ReplayHarness}, so a new feature gets them
 * from its own tests (docs/testing.md):
 *
 * <ol>
 * <li>A warp to the same kind of place, which restarts every feature: nothing may be announced again,
 * and nothing may fail.
 * <li>Every running feature switched off and on again: nothing may fail. It may say again what still
 * holds, because switching off starts it over ({@code Told}).
 * <li>The warp again with every saved label damaged: nothing may fail.
 * </ol>
 */
public final class AfterEveryTest implements BeforeEachCallback, AfterEachCallback {
    /** Long enough for checks that run every few seconds. */
    private static final int SETTLE_TICKS = 100;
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
        if (harnesses == null || harnesses.isEmpty() || context.getExecutionException().isPresent()) {
            return;
        }
        if (context.getRequiredTestMethod().isAnnotationPresent(NoWarpAfter.class)) {
            return;
        }
        check(harnesses.getLast());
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
        switchOffAndOn(game);
        fail(game, "after switching off and on");
        game.services().trackers().damageLabels();
        warp(game);
        fail(game, "with damaged saved labels");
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
