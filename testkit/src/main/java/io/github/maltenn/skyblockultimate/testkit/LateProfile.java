package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * On the live server the profile id comes seconds after the tab list, sidebar and items, which do not
 * repeat themselves. This warps to the same place three times: twice with the profile lines first and once
 * with them last. Every published value and every saved number or text must end up the same. What already
 * differs between the first two, such as a count of visits, is not compared.
 */
final class LateProfile {
    /** The gap in the live recording of 2026-12-14 was 48 ticks. */
    private static final int GAP_TICKS = 48;
    private static final int SETTLE_TICKS = 100;

    private static final Pattern SEEN = Pattern.compile("(\\bseen(?:At)?\\W+)\\d+");
    private final ReplayHarness game;
    private final List<Fact> landing;
    private final List<Fact> profile;
    private final List<Fact> screen;
    private final List<Event> items;
    private boolean identified;

    private LateProfile(ReplayHarness game) {
        this.game = game;
        var scene = game.scene();
        landing = scene.landing();
        profile = scene.profileLines(game.session().values().get(SkyblockValues.PROFILE).orElse("Banana"));
        screen = scene.screen();
        items = scene.items();
    }

    static void check(ReplayHarness game) {
        var values = game.session().values();
        // A test that publishes the id by hand has no late one.
        if (!game.scene().identified() && values.published().contains(SkyblockValues.PROFILE_ID.id())) {
            return;
        }
        // The sidebar names the alpha network after the id, which then changes: only the order with the id last is real.
        if (values.get(SkyblockValues.ALPHA).orElse(false)) {
            return;
        }
        var again = game.scene().again();
        // The latest there is: a profile whose name was never seen with an id.
        game.forgetProfiles(true);
        new LateProfile(game).compare();
        game.forgetProfiles(false);
        again.forEach(game::accept);
    }

    private void compare() {
        var clock = game.kernel().services().get(InstantSource.class);
        var before = clock.instant();
        int start = game.said().size();
        Map<String, Object> first = warp(false);
        if (!identified) {
            return; // The tab list and chat of this test name different profiles.
        }
        int second = game.said().size();
        Map<String, Object> again = warp(false);
        int last = game.said().size();
        Map<String, Object> late = warp(true);

        if (!before.equals(clock.instant())) {
            return; // On the computer's own clock two warps are never at the same time.
        }
        List<String> wrong = new ArrayList<>();
        var keys = new TreeSet<>(again.keySet());
        keys.addAll(late.keySet());
        for (String key : keys) {
            Object expected = again.get(key);
            if (Objects.equals(first.get(key), expected) && !Objects.equals(expected, late.get(key))) {
                wrong.add(key + " is " + late.get(key) + " instead of " + expected);
            }
        }
        List<String> news = new ArrayList<>(game.said().subList(last, game.said().size()));
        news.removeAll(game.said().subList(start, last));
        news.forEach(text -> wrong.add("only now said " + text));
        if (!wrong.isEmpty()) {
            throw new AssertionError("Another result when the profile id comes after the tab list, sidebar and items: "
                    + wrong);
        }
    }

    /** Plays the warp and returns every published value, then leaves the server and adds what is saved. */
    private Map<String, Object> warp(boolean late) {
        landing.forEach(game::accept);
        if (!late) {
            profile.forEach(game::accept);
        }
        screen.forEach(game::accept);
        items.forEach(game.kernel().events()::post);
        game.ticks(GAP_TICKS);
        if (late) {
            profile.forEach(game::accept);
        }
        // The client sends the items again when the id arrives.
        items.forEach(game.kernel().events()::post);
        game.ticks(SETTLE_TICKS);

        Map<String, Object> all = new HashMap<>();
        var values = game.session().values();
        identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        for (var id : values.published()) {
            values.get(id).ifPresent(value -> all.put(id.value(), value));
        }
        // Features save when they stop.
        game.accept(new Facts.Connection(false));
        // When something was last read may differ: it is read again with the id.
        game.services().trackers().dump().forEach((key, text) ->
                all.put(key, SEEN.matcher(text).replaceAll("$1")));
        return all;
    }
}
