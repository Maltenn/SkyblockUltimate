package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What a new player sees while Hypixel's scoreboard counts something: no card of ours that says the same numbers
 * again a few lines further down. The lines are the examples of our patterns.
 */
class SaidTwiceTest {
    private record Moment(String name, String island, List<String> lines) {
    }

    private static final List<Moment> MOMENTS = List.of(
            of("jerry", "winter", "Jerry's Workshop", "Wave 3", "Next Wave: 0:32", "Your Total Damage: 13,804 (#12)", "Your Cube Damage: 303", "Magma Cubes Left: 41"),
            of("jerry soon", "winter", "Jerry's Workshop", "Event Start: 2:38"),
            of("dragon", "combat_3", "Dragon's Nest", "Dragon HP: 8,612,684", "Your Damage: 439,753.6"),
            of("protector", "combat_3", "Dragon's Nest", "Protector HP: 4,600,000", "Your Damage: 439,753.6"),
            of("broodmother", "combat_1", "Spider Mound", "Broodmother: Imminent"),
            of("rain", "combat_1", "Spider Mound", "Rain: 12m 34s"),
            of("trevor", "farming_1", "Mushroom Desert", "Pelts: 160", "Tracker Mob Location:", "Oasis"),
            of("kuudra", "kuudra", "Kuudra's Hollow (T5)", "Instance Shutdown In: 1m 58s"),
            of("carnival shootout", "hub", "Carnival", "Zombie Shootout", "Score: 600 (+300)", "Accuracy: 81.82%", "Kills: 8", "Time Left: 45s"),
            of("carnival digging", "hub", "Carnival", "Fruit Digging", "Score: 600 (+300)", "Fruits: 2/10", "Time Left: 45s"),
            of("carnival fish", "hub", "Carnival", "Catch a Fish", "Score: 600 (+300)", "Catch Streak: 5", "Time Left: 45s"),
            of("carnival tokens", "hub", "Carnival", "Carnival Tokens: 1,031"),
            of("contest", "garden", "Plot - 4", "Copper: 3,416", "Jacob's Contest", "○ Carrot 18m17s", " Collected 8,264"),
            of("contest bracket", "garden", "Plot - 4", "Copper: 3,416", "Jacob's Contest", "○ Carrot 18m17s", "GOLD with 1,240,000"),
            of("pests", "garden", "Plot - 4  x1", "Copper: 3,416"),
            of("medals", "farming_1", "The Barn", "SILVER medals: 1,154"),
            of("effigies", "rift", "Stillgore Château", "Motes: 137,242", "Effigies: ⧯⧯⧯⧯⧯⧯"),
            of("bacte", "rift", "Mirrorverse", "Motes: 137,242", "Big damage in: 59s"),
            of("gourmand", "mining_3", "Royal Mines", "Event: MITHRIL GOURMAND", "Remaining: 80 Tasty Mithril", "Your Tasty Mithril: 70 (+70)"),
            of("raffle", "mining_3", "Royal Mines", "Event: RAFFLE", "Zone: Goblin Burrows", "Tickets: 8 (17.4%)"),
            of("raid", "mining_3", "Royal Mines", "Event: GOBLIN RAID", "Zone: Goblin Burrows", "Remaining: 12 goblins", "Your kills: 85 ☠ (+1)", "Kill goblins!"),
            of("cold", "mineshaft", "Glacite Mineshafts", "Cold: -15", "JASP_1"),
            of("cold tunnels", "mining_3", "Glacite Tunnels", "Cold: -15"),
            of("heat", "crystal_hollows", "Magma Fields", "Heat: 90"),
            of("magma boss", "crimson_isle", "Magma Chamber", "Boss: 45%", "Damage Soaked:", "389.6k/10M"),
            of("dojo", "crimson_isle", "Dojo Arena", "Challenge: Mastery", "Difficulty: Easy", "Points: 1,040", "Time: 20s"),
            of("starlyn", "foraging_2", "Murkwater Loch", "Agatha's Contest 5m28s", "BRONZE with 8,264"),
            of("festival", "hub", "Fishing Outpost", "Fishing Festival 50:54"),
            of("spooky", "hub", "Graveyard", "Spooky Festival 50:54", "Your Candy:", "1,234 Green, 1,000 Purple (6,234 pts.)"),
            of("dark auction", "dark_auction", "Dark Auction", "Time Left: 11", "Current Item:", "Midas' Sword"),
            of("slayer", "combat_1", "Spider Mound", "Slayer Quest", "Tarantula Broodfather IV", "(1,000/2,000) Combat XP"),
            of("safari", "safari", "Icy Biome", "Captured Mobs: 14"),
            of("dungeon", "dungeon", "The Catacombs (F7)", "Keys: ■ ✗ ■ 1x", "Time Elapsed: 05m 33s", "Cleared: 40% (170)"));

    private static Moment of(String name, String island, String area, String... lines) {
        return new Moment(name, island, Stream.concat(Stream.of("12/14/26 m1A", "Late Winter 14th", "10:40pm", "⏣ " + area), Stream.of(lines)).toList());
    }

    private static final Pattern NUMBER = Pattern.compile("[0-9][0-9.:]*(?:[a-zA-Z]+|%)?");

    @Test
    void noCardSaysTheScoreboardAgain(@TempDir Path folder) {
        long[] millis = {Bench.START};
        ReplayHarness game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(millis[0]),
                Bench.modules().toArray(ModuleDescriptor[]::new));
        Bench.preset(game, Presets.EVERYTHING);
        Map<String, List<String>> twice = new TreeMap<>();
        int server = 0;
        for (Moment moment : MOMENTS) {
            game.warp("mini" + ++server + "Q", moment.island(), "Apple", "00000000-0000-0000-0000-000000000001");
            game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), moment.lines().stream().map(GameText::of).toList()));
            for (int i = 0; i < 12; i++) {
                millis[0] += 500;
                game.ticks(10);
                game.hud().frame(Bench.nothing(), HudSpace.of(960, 540, 2, game.hud().layout()), Map.of(), null);
            }
            Set<String> board = numbers(String.join(" ", moment.lines()));
            for (Id card : game.hud().drawnRects().keySet()) {
                for (String row : game.hud().text(card).split(" \\| ")) {
                    Set<String> numbers = numbers(row);
                    if (numbers.isEmpty() ? moment.lines().contains(row.strip()) : board.containsAll(numbers)) {
                        twice.computeIfAbsent(moment.name(), k -> new ArrayList<>()).add(card.value() + ": " + row);
                    }
                }
            }
        }
        assertEquals(Map.of(), twice);
    }

    private static Set<String> numbers(String text) {
        var out = new HashSet<String>();
        var match = NUMBER.matcher(text.replace(",", ""));
        while (match.find()) out.add(match.group());
        return out;
    }
}
