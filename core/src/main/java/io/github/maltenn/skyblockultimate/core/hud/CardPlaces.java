package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import java.util.Map;

/**
 * The one card under the scoreboard (docs/quiet-screen.md): whatever the player is doing, the cards about it take turns
 * at one place instead of standing beside each other (Marc, 2026-12-29). Listed in one table, so that the order can be
 * read and compared. Only cards that show by default join: one the player added stands where it always did, and so does a
 * group whose card the player moved.
 */
public final class CardPlaces {
    /** The place itself. No card has this id: whoever has the turn stands there. */
    public static final Id ACTIVITY = Id.of("hud.activity");
    static final Placement ACTIVITY_START = new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
            Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 8, 1f);

    /** A step from one group to the next, further than any turn within one. */
    private static final int STEP = 1000;

    /** The cards that others take turns with, by what matters more right now. */
    private static final Map<String, Integer> RANKS = Map.ofEntries(
            // A fight.
            Map.entry("combat.kuudra_overview", 90),
            Map.entry("dungeons.score", 90),
            Map.entry("combat.slayer", 80),
            Map.entry("combat.area_bosses", 75),
            // Twenty seconds after logging in.
            Map.entry("everyday.waiting", 60),
            // What ends in a moment.
            Map.entry("everyday.jerry_marker", 55),
            Map.entry("world.coord_share", 54),
            // What you are doing.
            Map.entry("world.diana_burrows", 50),
            Map.entry("world.races", 48),
            // Before the fishing card: what a fish needs matters while the line is out.
            Map.entry("combat.quest_plan", 47),
            Map.entry("everyday.carnival", 46),
            Map.entry("fishing.tracker", 45),
            Map.entry("world.rift_snake", 45),
            Map.entry("everyday.winter", 44),
            Map.entry("foraging.lasso", 40),
            Map.entry("mining.ability", 40),
            Map.entry("garden.hud", 40),
            Map.entry("garden.phantomleaf", 38),
            // Somewhere to go: a guide draws its way on the ground as well.
            Map.entry("world.ordered_route", 32),
            Map.entry("world.quests", 31),
            Map.entry("world.guides", 30),
            Map.entry("world.lobby_hunt", 28),
            Map.entry("world.barn_clues", 28),
            // What it earns: a small line behind every card that says more.
            Map.entry("everyday.activity", 25),
            // The season.
            Map.entry("everyday.mayor", 20));

    private CardPlaces() {
    }

    /** Whether the cards at this card's place belong under the scoreboard. */
    static boolean active(Id group) {
        return RANKS.containsKey(group.value());
    }

    /** Which goes first there: the group, then the turn within it. */
    static int order(Id group, int turn) {
        return RANKS.get(group.value()) * STEP + turn;
    }

    /** Every listed card, for the tests. */
    public static java.util.Set<String> all() {
        return RANKS.keySet();
    }
}
