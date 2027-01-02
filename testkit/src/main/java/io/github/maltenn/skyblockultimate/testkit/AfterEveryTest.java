package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.Collectors;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Nine checks after every passing test that used a {@link ReplayHarness}, so a new feature gets them
 * from its own tests (docs/testing.md):
 *
 * <ol>
 * <li>No card on screen, the ones a player has to add included, may show its name and nothing else.
 * <li>A warp to the same kind of place, which restarts every feature: nothing may be announced again,
 * nothing may fail, and no count named "this session" in names.tsv may be less than before.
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
    private static final Set<String> SESSION_COUNTS = sessionCounts();
    /** Of the skill trained last, which nobody knows before the first XP. */
    private static final String LAST_SKILL = "skill.session_xp";
    /** Counted for a profile only, so a test that never names one loses them. On Hypixel the id always comes. */
    private static final Set<String> NEED_PROFILE = Set.of("diana.rare_kills_session", "diana.rare_own_session",
            "diana.crown_session", "world.rift_lost_session", "world.rift_gained_session", "world.vermin_session",
            "trade.session_count", "great_spook.fears", "foraging.sweep_style_misses", "foraging.sweep_swings_session",
            "foraging.sweep_throws", "combat.trevor_session_pelts", "skyblock_xp.session");
    /** Its name is the whole news. */
    private static final String IN_WATER = "everyday.in_water";
    /** Of a screen 960 wide. Cards of the player's own text come close to it. */
    private static final float WIDEST_CARD = 400;
    private static final Painter NO_PAINT = (Painter) Proxy.newProxyInstance(AfterEveryTest.class.getClassLoader(),
            new Class<?>[] {Painter.class}, (self, method, args) -> method.getReturnType() == float.class ? 0f : null);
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
        namesAlone(game);
        // Another profile may be told the same: compare within the current one.
        int known = game.said().size();
        List<String> before = game.said().subList(game.profileFrom(), known);
        Map<String, Object> counted = values(game);
        String profile = game.services().trackers().profile();
        warp(game);
        if (profile.equals(game.services().trackers().profile())) {
            keepsSessions(counted, values(game), game.scene().profileKnown());
        }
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

    /** The values whose name in names.tsv says that they count "this session". */
    private static Set<String> sessionCounts() {
        try (var in = AfterEveryTest.class.getResourceAsStream("/skyblockultimate/studio/names.tsv")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(line -> line.contains("this session"))
                    .map(line -> line.substring(0, line.indexOf('\t'))).collect(Collectors.toUnmodifiableSet());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A session runs until the game closes: what a value named so has counted may not be less after a warp. */
    private static void keepsSessions(Map<String, Object> before, Map<String, Object> after, boolean profileKnown) {
        List<String> lost = before.entrySet().stream()
                .filter(e -> SESSION_COUNTS.contains(e.getKey()) && e.getValue() instanceof Long old && old > 0
                        && !(after.get(e.getKey()) instanceof Long now && now >= old)
                        && !e.getKey().equals(LAST_SKILL) && (profileKnown || !NEED_PROFILE.contains(e.getKey())))
                .map(e -> e.getKey() + " = " + e.getValue() + " before, now " + after.get(e.getKey())).toList();
        if (!lost.isEmpty()) {
            throw new AssertionError("Session counts lost by a warp (Tracker or AcrossWarps, and the test names its profile): " + lost);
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

    /** A card with nothing to say returns {@code Element.EMPTY}, or it stands there as a title over nothing. */
    private static void namesAlone(ReplayHarness game) {
        game.showEveryCard();
        game.hud().frame(NO_PAINT, HudSpace.of(960, 540, 2, game.hud().layout()), Map.of(), null);
        List<String> empty = game.hud().drawnRects().keySet().stream().filter(id -> {
            String text = game.hud().text(id).strip().toLowerCase(Locale.ROOT);
            return !text.isEmpty() && !id.value().equals(IN_WATER)
                    && !id.value().startsWith("custom.") && game.hud().name(id).toLowerCase(Locale.ROOT).endsWith(text);
        }).map(Id::value).toList();
        // Nothing else keeps a card on the screen: one long row makes the whole card that wide.
        List<String> wide = game.hud().drawnRects().entrySet().stream().filter(card -> card.getValue().width() > WIDEST_CARD)
                .map(card -> card.getKey().value() + " " + card.getValue().width()).toList();
        game.hud().setEveryCard(false);
        if (!wide.isEmpty()) {
            throw new AssertionError("Cards wider than " + WIDEST_CARD + " (split a long list with Ui.rowLines): " + wide);
        }
        if (!empty.isEmpty()) {
            throw new AssertionError("Cards with a title and nothing under it (return Element.EMPTY): " + empty);
        }
    }

    private static void fail(ReplayHarness game, String when) {
        if (!game.errors().isEmpty()) {
            throw new AssertionError("Failed " + when + ": " + game.errors());
        }
    }
}
