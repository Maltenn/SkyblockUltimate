package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EffectPatternsTest {
    private MenuItem item(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:potion", Optional.empty(), 1, name, List.of(lore));
    }

    private Menu menu(MenuItem... items) {
        return new Menu("effects", "Active Effects", Optional.empty(), 54, List.of(items));
    }

    private MenuItem head(int active) {
        return item(4, "Active Effects", "View and manage all of your active", "potion effects and buffs.", "",
                "Currently Active: " + active, "", "Also accessible via /effects.");
    }

    @Test
    void onlyFullMenuEndsMissingEffects() {
        var pest = item(10, "Pest Repellent", "Remaining: 1h 23m 45s");
        var potion = item(11, "§aGod Potion", "Remaining: 2d");
        var filter = item(51, "Filter", "", "▶ None", "  God Potion Effects");
        var reading = EffectPatterns.read(menu(head(2), pest, potion, filter));
        assertTrue(reading.full());
        assertEquals(Map.of("God Potion", 172800L, "Pest Repellent", 5025L), reading.times());
        EffectBook book = new EffectBook();
        book.read(reading, "menu", 0);
        // Another page or filter, half a menu, a clicked icon: the number above still says two.
        for (var page : List.of(menu(head(2), pest, filter), menu(head(2)), menu(pest))) {
            assertFalse(EffectPatterns.read(page).full());
            book.read(EffectPatterns.read(page), "menu", 0);
            assertEquals(2, book.active(0).size());
            assertTrue(book.tick(0).isEmpty());
        }
        book.read(EffectPatterns.read(menu(head(1), pest, filter)), "menu", 0);
        assertEquals(EffectBook.GOD, book.tick(0).getFirst().effect().name());
    }

    /** Live recording 2026-12-14: 35 active, 27 of the 28 on the first page with a time, the jar its own. */
    @Test
    void theGodPotionIsOneRow() {
        String paused = "This timer is currently paused, but";
        List<MenuItem> page = new ArrayList<>(List.of(head(35)));
        for (String name : List.of("Absorption VIII", "Adrenaline VIII", "Agility IV", "Alchemy XP Boost III",
                "Burning IV", "Dodge IV", "Jerry Candy I", "Mana VIII")) {
            page.add(item(10 + page.size(), name, "", "Grants something.", "", "Remaining: 100:11:57", "", paused));
        }
        page.add(item(39, "Night Vision II", "", "Grants greater visibility at night.", "", "Infinite", "", "COMMON"));
        page.add(item(16, "Celestial Mason Jar I", "", "Grants the following:", "", "Remaining: 8:12:47", "", paused));
        page.add(item(53, "Next Page", "Page 2"));
        var first = EffectPatterns.read(new Menu("effects", "(1/2) Active Effects", Optional.of("1/2"), 54, page));
        assertEquals(Map.of("God Potion", 360717L, "Celestial Mason Jar", 29567L), first.times());
        assertFalse(first.full());
        EffectBook book = new EffectBook();
        // Rows saved before the potion was read as one go without a word.
        book.set("Absorption", 360000, "menu", 0);
        book.read(first, "menu", 0);
        book.read(EffectPatterns.read(new Menu("effects", "(2/2) Active Effects", Optional.of("2/2"), 54,
                List.of(head(35), item(10, "Spelunker V", "Remaining: 100:11:57"), item(11, "Stun IV", "Remaining: 100:11:50"),
                        item(12, "Wisp's Ice-Flavored Water I", "Remaining: 0:12:00")))), "menu", 8000);
        assertEquals(List.of("Wisp's Ice-Flavored Water", "Celestial Mason Jar", "God Potion"),
                book.active(8000).stream().map(EffectBook.Effect::name).toList());
        assertTrue(book.tick(8000).isEmpty());
    }

    @Test
    void tabAndFooter() {
        assertEquals(Map.of("God Potion", 345600L, "Agility", 754L, "New Effect", 3720L),
                EffectPatterns.readTab(List.of("God Potion: 4d", "Other", "Agility III 12:34", "New Effect 1h 2m")).times());
        var footer = EffectPatterns.readFooter(List.of("You have 10 non-god effects.", "Active Effects:",
                "Spelunker V 01:23", "Cookie Buff:", "3d"));
        assertEquals(10, footer.count());
        assertEquals(Map.of("Spelunker", 83L), footer.times());
        // Live recording 2026-12-14, the whole footer without its blank lines.
        var live = EffectPatterns.readFooter(List.of("Active Effects", "You have a God Potion active! 4 days",
                "You have 1 non-god effects.", "Use \"/effects\" to see them!", "Celestial Mason Jar I 8h",
                "Cookie Buff", "12 days, 10 hours", "Upgrades", "Ender Chest Pages IV 5 Days",
                "Ranks, Boosters & MORE! STORE.HYPIXEL.NET"));
        assertEquals(1, live.count());
        assertEquals(Map.of("God Potion", 345600L, "Celestial Mason Jar", 28800L), live.times());
        assertEquals(Map.of("God Potion", 97200L), EffectPatterns.readFooter(List.of("Active Effects",
                "You have a God Potion active! 1 Day, 3 Hours")).times());
    }

    /** The footer of the live recordings (2026-12-14 and -17), without its blank lines as the tab list hands it on. */
    @Test
    void liveFooterNamesTheGodPotionInWords() {
        var footer = EffectPatterns.readFooter(List.of("Active Effects", "You have a God Potion active! 4 days",
                "You have 1 non-god effects.", "Use \"/effects\" to see them!", "Celestial Mason Jar I 7h", "Cookie Buff",
                "9 days, 4 hours", "Upgrades", "Ender Chest Pages IV 2 Days", "Ranks, Boosters & MORE! STORE.HYPIXEL.NET"));
        assertEquals(1, footer.count());
        assertEquals(Map.of("God Potion", 345600L, "Celestial Mason Jar", 25200L), footer.times());
        assertEquals(Map.of("God Potion", 97200L), EffectPatterns.readFooter(List.of("Active Effects",
                "You have a God Potion active! 1 Day, 3 Hours", "Use \"/effects\" to see the effects!")).times());
        assertEquals(Map.of(), EffectPatterns.readFooter(List.of("Active Effects",
                "No effects active. Drink Potions or splash them on the", "ground to buff yourself!")).times());
    }

    /** Live recording 2026-12-29: without a God Potion one line stands between header and effects. */
    @Test
    void liveFooterWithoutAGodPotion() {
        var footer = EffectPatterns.readFooter(List.of("Active Effects",
                "You have 7 active effects. Use \"/effects\" to see them!", "Critical I 28m", "Cookie Buff",
                "6 days, 17 hours", "Upgrades", "Ender Chest Pages V 2 Days"));
        assertEquals(Map.of("Critical", 1680L), footer.times());
        assertEquals(-1, footer.count(), "seven effects, of which the God Potion's kinds are never listed by us");
    }

    @Test
    void keyedChatAndHint() {
        for (var pattern : EffectPatterns.ALL) {
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches());
        }
        var match = EffectPatterns.GAINED.compiled().matcher(
                "BUFF! You have gained Agility III for 5m! Press TAB or type /effects to view your active effects!");
        assertTrue(match.matches());
        assertEquals("Agility", EffectPatterns.name(match.group("name")));
        assertEquals("5m", match.group("time"));
        assertTrue(EffectPatterns.GOD.compiled().matcher("Glug! God Potion grants you powers for 28h 48m!").matches());
        assertTrue(EffectPatterns.CLEARED.compiled().matcher("You cleared all of your active effects!").matches());
    }

    @Test
    void fishingConsumables() {
        String line = "You consumed a Moby-Duck: Collector's Edition and gained +30☯ Fishing Wisdom for 60m!";
        var consumed = EffectPatterns.MOBY_DUCK_CONSUMED.compiled();
        var match = consumed.matcher(line);
        assertTrue(match.matches());
        assertEquals("30", match.group("amount"));
        assertEquals("60m", match.group("time"));
        assertEquals(3600, EffectPatterns.seconds(match.group("time")));
        assertTrue(consumed.matcher(line.replace("a Moby", "an Moby").replace("+30☯", "30")).matches());
        assertFalse(consumed.matcher(line.replace(": Collector's Edition", "")).matches());
        assertFalse(consumed.matcher(line.replace("Moby-Duck: Collector's Edition", "Fish")).matches());
        for (String seconds : List.of("60", "10", "5")) {
            var warning = EffectPatterns.MOBY_DUCK_EXPIRING.compiled().matcher("Moby-Duck expires in " + seconds + "s");
            assertTrue(warning.matches());
            assertEquals(seconds, warning.group("seconds"));
        }
        String end = "Moby-Duck has expired!";
        String salt = "SALT: Your Lushlilac has expired!";
        assertTrue(EffectPatterns.MOBY_DUCK_EXPIRED.compiled().matcher(end).matches());
        assertFalse(EffectPatterns.EXPIRED.compiled().matcher(end).matches());
        assertFalse(EffectPatterns.EXPIRED.compiled().matcher(salt).matches());
        var expired = EffectPatterns.SALT_EXPIRED.compiled();
        assertFalse(expired.matcher("Your Pest Repellent effect has expired!").matches());
        var named = expired.matcher(salt);
        assertTrue(named.matches());
        assertEquals("Lushlilac", named.group("name"));
        assertEquals(Map.of("Exalted Lushlilac Bonbon", 10920L, "Oceandy", 2700L, "Brine Tonic", 3540L),
                EffectPatterns.readTab(List.of("Exalted Lushlilac Bonbon: 3h 2m", "Oceandy: 45m",
                        "Brine Tonic: 59m")).times());
    }
}
