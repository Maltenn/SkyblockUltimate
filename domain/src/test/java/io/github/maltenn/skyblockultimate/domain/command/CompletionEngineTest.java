package io.github.maltenn.skyblockultimate.domain.command;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.command.CommandCompletions;
import io.github.maltenn.skyblockultimate.api.command.Completion;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.domain.chat.ChatPatterns;
import io.github.maltenn.skyblockultimate.domain.command.SkyblockCompletions.Options;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CompletionEngineTest {
    private final Options on = new Options(true, true, true, true, true, true, true, 200);
    private CompletionEngine engine;
    private CompletionLearner learner;
    private SkyblockCompletions sources;
    private CompletionMemory memory;

    @BeforeEach
    void setup(@TempDir Path path) {
        PatternCatalog patterns = new PatternCatalog();
        CompletionLearner.register(patterns);
        ChatPatterns.register(patterns);
        patterns.add(SackPatterns.SUMMARY, Confidence.UNVERIFIED, "test");
        patterns.add(SackPatterns.ROW, Confidence.UNVERIFIED, "test");
        learner = new CompletionLearner(patterns);
        memory = new CompletionMemory(path.resolve("memory.json"), _ -> {}, Clock.systemUTC(), e -> fail(e));
        sources = new SkyblockCompletions(memory, learner);
        sources.context("profile", "", "Self", learner);
        sources.items(Map.of("GEM", "Enchanted Diamond", "BLOCK", "Enchanted Diamond Block"),
                Set.of("GEM", "BLOCK", "DIAMOND"), _ -> OptionalDouble.of(1200), _ -> OptionalDouble.of(1100));
        engine = new CompletionEngine(sources, memory);
    }

    private List<Completion> rows(String text) {
        return engine.complete(text, text.length(), on).map(CompletionResult::suggestions).orElse(List.of());
    }

    private List<String> names(String text) {
        return rows(text).stream().map(Completion::text).toList();
    }

    private void menu(String type, String name, String... lore) {
        learner.menu(new Menu(type, type, Optional.empty(), 54,
                List.of(new MenuItem(1, "paper", Optional.empty(), 1, name, List.of(lore)))));
    }

    @Test
    void warps() {
        sources.context("profile", "garden", "Self", learner);
        assertEquals("garden", names("/travel ").getLast());
        menu("fast_travel", "Moonglade Marsh - Spawn", "/warp moonglade", "Right-Click to warp!");
        // Both words of the one unlocked place come first.
        assertEquals(List.of("galatea", "moonglade"), names("/warp ").subList(0, 2));
        assertTrue(rows("/warp moonglade").getFirst().tooltip().orElseThrow().contains("Unlocked"));
        var epic = rows("/warp da").getFirst();
        assertTrue(epic.dim());
        assertTrue(epic.tooltip().orElseThrow().contains("Epic scroll (MVP+)"));
        menu("fast_travel", "Auction", "/warp da", "Unlocked");
        assertFalse(rows("/warp da").getFirst().dim());
        menu("fast_travel", "Garden", "/warp garden", "Locked!");
        assertTrue(rows("/warp garden").getFirst().tooltip().orElseThrow().contains("SkyBlock Level 5"));
    }

    @Test
    void personalRankAndAlias() {
        assertEquals("galatea", names("/warp ga").getFirst());
        engine.sent("travel galatea", on);
        assertEquals("galatea", names("/warp ga").getFirst());
        engine.sent("warp garden", on);
        engine.sent("warp garden", on);
        assertEquals("garden", names("/travel ga").getFirst());
        sources.context("profile", "garden", "Self", learner);
        assertEquals("garden", names("/warp ").getLast());
    }

    @Test
    void currentIslandComesFromTheModApiMode() {
        sources.context("profile", "mining_3", "Self", learner);
        assertTrue(rows("/warp ").getLast().tooltip().orElseThrow().startsWith("Dwarven Mines"));
        sources.context("profile", "rift", "Self", learner);
        assertTrue(rows("/warp ").getLast().tooltip().orElseThrow().startsWith("The Rift"));
        assertTrue(names("/warp ").containsAll(List.of("springs", "nuc", "the_rift", "workshop")));
    }

    @Test
    void sackCountsFromSkyHanniExamples() {
        menu("sack", "Coal", "Stored: 28,183/60.5k");
        menu("sack", "Ruby Gemstones", " Amount: 5,968");
        assertTrue(names("/gfs ").containsAll(List.of("Coal", "Ruby Gemstones")));
        menu("sack", "Coal", "Stored: 0/60.5k");
        assertFalse(names("/gfs ").contains("Coal"));
    }

    @Test
    void itemsAndSacks() {
        assertEquals(List.of("Enchanted Diamond", "Enchanted Diamond Block"), names("/bz ench dia"));
        assertEquals("Buy 1.2k · Sell 1.1k", rows("/bazaar ench").getFirst().tooltip().orElseThrow());
        assertEquals("GEM", names("/recipe ench dia").getFirst());
        assertTrue(rows("/gfs ").getFirst().dim());
        learner.chat(new ChatReceived("[Sacks] +1 item. (Last 20s.)", List.of("+1 Enchanted Diamond (Mining Sack)")));
        assertEquals("Enchanted Diamond", names("/gfs ").getFirst());
        assertEquals(3, names("/gfs ").size());
        menu("sack", "Coal", "Stored: 1,000");
        assertEquals("Coal", names("/getfromsacks ").getFirst());
        assertEquals(List.of("64", "640"), names("/gfs Coal 6"));
        assertEquals("<amount>", rows("/gfs Coal ").getFirst().tooltip().orElseThrow());
    }

    @Test
    void contactsAndNames() {
        assertEquals("ahone", names("/call aho").getFirst());
        assertEquals(Optional.of("Captain Ahone"), rows("/call aho").getFirst().tooltip());
        menu("contacts", "Captain Ahone", "Right-click to manage!", "Left-click to call!");
        assertEquals("ahone", names("/call ").getFirst(), "the player's own contacts first, by the name that works");
        assertFalse(names("/call ").contains("captain ahone"));
        for (String button : List.of("Abiphone Minigames", "Contacts Directory", "Search")) {
            menu("contacts", button, "Click to open!");
            assertFalse(names("/call ").contains(button.toLowerCase(java.util.Locale.ROOT)));
        }
        menu("contacts", "Newcomer", "Right-click to manage!", "Left-click to call!");
        engine.sent("call Jacob", on);
        assertEquals(List.of("jacob", "ahone", "newcomer"), names("/call ").subList(0, 3));
        learner.tab(new TabList(List.of("[23] [MVP+] Steve", "[VIP] Self"), List.of(), List.of()));
        learner.chat(new ChatReceived("From [VIP] Alice: hi"));
        learner.chat(new ChatReceived("Party > Bob: hi"));
        learner.chat(new ChatReceived("Guild > Fox: hi"));
        assertEquals(List.of("Alice", "Bob", "Fox", "Steve"), names("/msg "));
        assertEquals(List.of("Steve"), names("/party invite St"));
        assertTrue(names("/g ").contains("demote"));
        assertTrue(names("/msg Alice ").isEmpty());
        engine.sent("w NewFriend secret words", on);
        assertEquals(List.of("NewFriend"), memory.names("profile", "msg"));
        assertTrue(names("/friend add ").contains("NewFriend"));
    }

    private SocialBook social(PatternCatalog patterns, String... lines) {
        ChatPatterns.register(patterns);
        SocialBook.register(patterns);
        var book = new SocialBook();
        for (String line : lines) book.chat(new ChatReceived(line), patterns, memory);
        sources.social(book);
        return book;
    }

    @Test
    void partyNames() {
        learner.tab(new TabList(List.of("[23] [MVP+] Steve", "[VIP] Self"), List.of(), List.of()));
        var book = social(new PatternCatalog());
        assertEquals(List.of("Steve"), names("/p kick "), "without a known party every name helps");
        book.party(List.of("Bob", "Alice"), List.of("Zed", "Carl"));
        for (String text : List.of("/p kick ", "/party transfer ", "/p promote ", "/pk ", "/pt ", "/pp ")) {
            assertEquals(List.of("Bob", "Alice"), names(text), text);
        }
        assertEquals(List.of("Steve"), names("/p invite "));
        engine.sent("p invite Carl", on);
        assertEquals("Invited you", rows("/p accept ").getFirst().tooltip().orElseThrow());
        assertEquals(Set.of("Zed", "Carl"), Set.copyOf(names("/p accept ")));
        assertTrue(names("/pk Bob ").isEmpty());
        assertFalse(names("/p ").contains("Steve"));
        assertEquals("Steve", names("/p Stev").getFirst());
        assertTrue(names("/p ").containsAll(List.of("kickoffline", "poll", "warp")));
        assertFalse(names("/f ").contains("warp"));
        assertFalse(names("/p ").contains("setrank"));
    }

    @Test
    void friendsAndRequests() {
        var patterns = new PatternCatalog();
        var book = social(patterns, "You are now friends with [MVP+] Throwpo", "Friend request from [VIP] Alex",
                "Friends > Bob joined.", "Party > Eve: You are now friends with Mallory");
        assertEquals(List.of("Throwpo"), names("/f remove "));
        assertEquals("Alex", names("/f accept ").getFirst());
        assertFalse(names("/f add ").contains("Throwpo"));
        assertTrue(names("/f add ").isEmpty());
        assertEquals(List.of("best"), names("/f list "));
        book.chat(new ChatReceived("-----------------------------\n Friends (Page 1 of 3)\nName is in SkyBlock",
                List.of("\nClick here to view Zoe's profile", "Click to remove")), patterns, memory);
        book.chat(new ChatReceived("Bob: Friends?", List.of("Click here to view Bob's profile")), patterns, memory);
        assertEquals(List.of("Zoe", "Throwpo"), names("/f best "));
        // Another session still knows them.
        sources.social(new SocialBook());
        assertEquals(List.of("Zoe", "Throwpo"), names("/f remove "));
        book.chat(new ChatReceived("---------\nYou removed [MVP+] Throwpo from your friends list!\n---------"), patterns, memory);
        sources.social(book);
        assertEquals(List.of("Zoe"), names("/f remove "));
        book.chat(new ChatReceived("You are now friends with Alex"), patterns, memory);
        assertTrue(book.requests().isEmpty());
    }

    @Test
    void guildNames() {
        social(new PatternCatalog(), "Bob ●", "Guild Name: Sky Players", "", "                -- Officer --",
                "[MVP+] Throwpo ●  Alex ●", "-----------------------------------------------------", "Mallory ●");
        assertEquals(List.of("Alex", "Throwpo"), names("/g kick "));
        assertEquals(List.of("Alex", "Throwpo"), names("/guild setrank "));
        assertEquals(Set.of("Alex", "Throwpo", "everyone"), Set.copyOf(names("/g mute ")));
        assertTrue(names("/g invite ").isEmpty());
        assertTrue(names("/g info ").isEmpty());
    }

    @Test
    void instancesAndItems() {
        assertEquals("master_catacombs_floor_seven", names("/joininstance m7").getFirst());
        assertEquals("catacombs_floor_seven", names("/joindungeon f7").getFirst());
        assertEquals("kuudra_infernal", names("/joinkuudra t5").getFirst());
        assertEquals("kuudra_infernal", names("/joininstance infernal").getFirst());
        assertEquals("T1 \u00b7 Kuudra", rows("/joinkuudra normal").getFirst().tooltip().orElseThrow());
        assertEquals(19, names("/joininstance ").size());
        assertEquals(14, names("/joindungeon ").size());
        assertEquals(5, names("/joinkuudra ").size());
        assertEquals("helmet", names("/show hel").getFirst());
        assertEquals("pet", names("/showitem pe").getFirst());
        engine.sent("boop NewFriend", on);
        assertEquals(List.of("NewFriend"), names("/boop "));
        assertEquals(List.of("NewFriend"), names("/ah "));
    }

    private StashWaiting stash(String... lines) {
        PatternCatalog patterns = new PatternCatalog();
        ChatPatterns.register(patterns);
        var stash = new StashWaiting();
        for (String line : lines) stash.chat(new ChatReceived(line), patterns);
        sources.stash(stash);
        return stash;
    }

    private List<String> hints() {
        return rows("/viewstash ").stream().map(row -> row.tooltip().orElseThrow()).toList();
    }

    @Test
    void stashTypes() {
        assertEquals(List.of("item", "material"), names("/viewstash "));
        assertEquals(List.of("Item stash", "Material stash"), hints());
        assertEquals("material", names("/viewstash mat").getFirst());
        assertEquals("material", names("/viewstash m").getFirst());
        assertEquals("item", names("/ViewStash i").getFirst());
        assertEquals(List.of("material"), names("/viewstash material"));
        assertEquals(List.of("item"), names("/viewstash item"));
        assertTrue(rows("/viewstash chest").isEmpty());
        assertTrue(rows("/viewstash materials").isEmpty());
        assertTrue(rows("/viewstash item ").isEmpty());
        assertTrue(rows("/pickupstash ").isEmpty());
        var noItems = new Options(true, true, true, true, false, true, true, 200);
        assertTrue(engine.complete("/viewstash ", 11, noItems).isEmpty());
    }

    @Test
    void filledStashComesFirst() {
        stash("                 You have 226 materials stashed away!",
                "               (This totals 3 types of materials stashed!)");
        assertEquals(List.of("material", "item"), names("/viewstash "));
        assertEquals(List.of("Material stash · 226 at last reminder", "Item stash"), hints());
        assertEquals("item", names("/viewstash ite").getFirst());
        stash("                 You have 1,000 items stashed away!");
        assertEquals(List.of("Item stash · 1,000 at last reminder", "Material stash"), hints());
        stash("You have 226 materials stashed away!", "You have 2 items stashed away!");
        assertEquals(List.of("Item stash · 2 at last reminder", "Material stash · 226 at last reminder"), hints());
        stash("You have 22 materials stashed away!", "One or more materials didn't fit in your inventory"
                + " and were added to your material stash! Click here to pick them up!");
        assertEquals("Material stash · something waiting", hints().getFirst());
        stash("Party > Bob: You have 226 materials stashed away!", "From stash: Wheat");
        assertEquals(List.of("Item stash", "Material stash"), hints());
    }

    @Test
    void openedOrEmptiedStashIsUnknownAgain() {
        var stash = stash("You have 226 materials stashed away!");
        stash.menu(new Menu("sack", "Large Mining Sack", Optional.empty(), 54, List.of()));
        stash.sent("viewrecipe GEM");
        assertEquals("material", names("/viewstash ").getFirst());
        stash.menu(new Menu("stash", "View Stash", Optional.empty(), 54, List.of()));
        assertEquals(List.of("Item stash", "Material stash"), hints());
        stash = stash("You have 226 materials stashed away!");
        stash.sent("pickupstash");
        assertEquals(List.of("Item stash", "Material stash"), hints());
    }

    @Test
    void switchesAndLimit() {
        var off = new Options(true, false, false, false, false, false, false, 10);
        menu("contacts", "Maddox", "Right-click to manage!", "Left-click to call!");
        for (String text : List.of("/warp ", "/bz ", "/call ", "/party ")) {
            assertTrue(engine.complete(text, text.length(), off).isEmpty());
        }
        var limited = new Options(true, false, false, true, true, true, true, 10);
        var results = engine.complete("/warp ", 6, limited).orElseThrow().suggestions();
        assertEquals(10, results.size());
        assertTrue(results.getFirst().tooltip().isEmpty());
    }

    @Test
    void extensions() {
        assertTrue(rows("/sbu ").isEmpty());
        assertTrue(rows("/other ").isEmpty());
        CommandCompletions api = engine;
        var registration = api.register("other", q -> List.of(
                new Completion("One", Optional.empty(), 0, false),
                new Completion("one", Optional.empty(), 0, false)));
        assertEquals(List.of("One"), names("/other "));
        registration.close();
        assertTrue(rows("/other ").isEmpty());
    }
}
