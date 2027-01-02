package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CrimsonQuests.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class CrimsonQuestsTest {
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private static final String[] FIVE = {" ✖ Digested Mushrooms x20", " ✖ Force Rank A", " ✖ Rescue Mission",
            " ✖ Kill Kuudra Basic Tier", " ✖ Slugfish x1"};
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> ready = new ArrayList<>(), claimed = new ArrayList<>(),
            titles = new ArrayList<>(), days = new ArrayList<>();

    @BeforeEach void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("combat.crimson_quests"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, only).showNotices();
        values = game.kernel().services().get(Values.class);
        var triggers = game.services().triggers();
        triggers.listen(Id.of("combat.crimson_quest_ready"), ready::add);
        triggers.listen(Id.of("combat.crimson_quest_claimed"), claimed::add);
        triggers.listen(Id.of("combat.crimson_title"), titles::add);
        triggers.listen(Id.of("combat.crimson_quests_new_day"), days::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("crimson_isle");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void visit(String mode) { game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null)); }

    private void tab(String side, String rep, String... lines) {
        var entries = new ArrayList<GameText>();
        for (String text : List.of("Info", side + " Reputation:", " " + rep, "Faction Quests:"))
            entries.add(GameText.of(text));
        for (String line : lines) entries.add(GameText.of(line));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
    }

    private void page(String area, String title, int slot) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + area))));
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(slot, "minecraft:paper", null, 1,
                GameText.of(title), List.of(GameText.of("COMPLETE"))))));
        game.accept(new Facts.MenuClosed(1));
    }

    private void stock(int amount) {
        var item = new SkyblockItem("DIGESTED_MUSHROOMS", Optional.empty(), "Digested Mushrooms", List.of(), amount,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of());
        game.kernel().events().post(new InventorySnapshot(amount == 0 ? Map.of() : Map.of(1, item)));
    }

    private <T> T get(ValueKey<T> key) { return values.get(key).orElseThrow(() -> new AssertionError(key)); }

    @Test void quietArrivalAndBothFactions() {
        tab("Mage", "9,600", FIVE);
        stock(0);
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(5, get(QUESTS_OPEN));
        assertEquals("mage", get(FACTION));
        assertEquals("Honored", get(TITLE));
        tab("Barbarian", "635", FIVE);
        assertEquals("barbarian", get(FACTION));
        assertEquals(635, get(REPUTATION));
        assertEquals(365, get(REP_TO_NEXT));
        assertEquals("Infernal", get(NEXT_KUUDRA_TIER));
        assertEquals(2400, get(REP_TO_KUUDRA));
        assertEquals(0, get(REP_TODAY));
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test void pomtairOnceADayForBarbarians() {
        var feet = new io.github.maltenn.skyblockultimate.api.world.Vec3[] {new io.github.maltenn.skyblockultimate.api.world.Vec3(-582, 100, -688)};
        game.services().setPlayerPosition(new io.github.maltenn.skyblockultimate.api.world.PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<io.github.maltenn.skyblockultimate.api.world.Vec3> feet() { return Optional.of(feet[0]); }
        });
        game.warp("mini1A", "crimson_isle", "Apple", "00000000-0000-0000-0000-000000000001");
        String row = "Pomtair · Enchanted Bone Meal";
        tab("Barbarian", "1,200", FIVE);
        tab("Barbarian", "1,250", FIVE);
        assertTrue(get(CARD).toString().contains(row), "a quest at the board gives reputation too");
        feet[0] = new io.github.maltenn.skyblockultimate.api.world.Vec3(-567, 120, -777);
        tab("Barbarian", "1,280", FIVE);
        assertTrue(get(CARD).toString().contains(row));
        tab("Barbarian", "1,330", FIVE);
        assertFalse(get(CARD).toString().contains(row));
        game.warp("mini2B", "crimson_isle", "Apple", "00000000-0000-0000-0000-000000000001");
        tab("Barbarian", "1,330", FIVE);
        tab("Barbarian", "1,340", FIVE);
        assertFalse(get(CARD).toString().contains(row), "the day goes on after a warp");
        // Names of a new day.
        tab("Barbarian", "1,340", " ✖ Rescue Mission", " ✖ Kill Kuudra Hot Tier");
        tab("Barbarian", "1,400", " ✖ Rescue Mission", " ✖ Kill Kuudra Hot Tier");
        assertTrue(get(CARD).toString().contains(row), "a new day");
        tab("Mage", "1,400", " ✖ Rescue Mission", " ✖ Kill Kuudra Hot Tier");
        tab("Mage", "1,410", " ✖ Rescue Mission", " ✖ Kill Kuudra Hot Tier");
        assertFalse(get(CARD).toString().contains("Pomtair"), "Mages have others");
    }

    /** The tab list tells of the reputation some seconds after the hand-in. Whoever walked on by then is still ticked off. */
    @Test void pomtairAfterWalkingOn() {
        var board = new io.github.maltenn.skyblockultimate.api.world.Vec3(-582, 100, -688);
        var feet = new io.github.maltenn.skyblockultimate.api.world.Vec3[] {new io.github.maltenn.skyblockultimate.api.world.Vec3(-567, 120, -777)};
        game.services().setPlayerPosition(new io.github.maltenn.skyblockultimate.api.world.PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<io.github.maltenn.skyblockultimate.api.world.Vec3> feet() { return Optional.of(feet[0]); }
        });
        game.warp("mini1A", "crimson_isle", "Apple", "00000000-0000-0000-0000-000000000001");
        String row = "Pomtair · Enchanted Bone Meal";
        tab("Barbarian", "1,200", FIVE);
        game.ticks(40);
        // Passed him without the Bone Meal, and claimed a quest at the board much later.
        feet[0] = board;
        game.ticks(20 * 15);
        tab("Barbarian", "1,250", FIVE);
        assertTrue(get(CARD).toString().contains(row), "too long ago to be his");
        feet[0] = new io.github.maltenn.skyblockultimate.api.world.Vec3(-567, 120, -777);
        game.ticks(40);
        feet[0] = new io.github.maltenn.skyblockultimate.api.world.Vec3(-540, 118, -760);
        game.ticks(20 * 4);
        tab("Barbarian", "1,300", FIVE);
        assertFalse(get(CARD).toString().contains(row), "four seconds and 30 blocks later");
    }

    @Test void fetchDojoAndBoard() {
        tab("Mage", "9620", FIVE);
        stock(0);
        stock(12);
        String card = get(CARD).toString();
        for (String text : List.of("Mage · Honored", "12/20", "Force rank A", "Basic tier", "To Hero", "2,380"))
            assertTrue(card.contains(text), text);
        stock(20);
        assertEquals("Fetch quest ready · Town Board", get(LINE));
        assertEquals(Map.of("category", "fetch", "name", "Digested Mushrooms", "faction", "mage"), ready.getFirst());
        assertTrue(get(CARD).toString().contains("Claim at the Town Board"));
        game.accept(new Facts.Chat(GameText.of(RescuePatterns.DONE.examples().getLast()), false));
        assertEquals(2, get(QUESTS_READY));
        page("Stronghold", "Rescue", 22);
        page("Community Center", "Fetch", 21);
        assertTrue(claimed.isEmpty());
        page("Community Center", "Fetch", 22);
        assertEquals(1, get(QUESTS_CLAIMED));
        assertEquals("fetch", claimed.getFirst().get("category"));
        assertFalse(get(CARD).toString().contains("Digested Mushrooms"));
        game.kernel().settings().set(HIDE_CLAIMED, false);
        assertTrue(get(CARD).toString().contains("Claimed"));
    }

    @Test void islandBaseline() {
        tab("Mage", "2900", " ✖ Rescue Mission");
        tab("Mage", "3000", " ✔ Rescue Mission");
        assertEquals("Trusted", titles.getFirst().get("title"));
        assertEquals(1, ready.size());
        assertEquals(100, get(REP_TODAY));
        // The new title and the finished quest, one after the other.
        game.ticks(200);
        assertTrue(values.get(LINE).isEmpty());
        visit("hub");
        assertTrue(values.get(FACTION).isEmpty());
        visit("crimson_isle");
        tab("Mage", "3000", " ✔ Rescue Mission");
        assertEquals(1, titles.size());
        assertEquals(1, ready.size());
        assertEquals(100, get(REP_TODAY));
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(LINE).isEmpty());
        tab("Mage", "3010", " ✔ Rescue Mission");
        assertEquals(110, get(REP_TODAY));
        assertTrue(get(RECENT));
    }

    @Test void dailyAndHollow() {
        tab("Mage", "635", FIVE);
        game.accept(new Facts.Chat(GameText.of("BLADESOUL DOWN!"), false));
        assertEquals(4, get(DAILY_MINIBOSSES_LEFT));
        visit("kuudra");
        values.publish(KuudraHealth.TIER).set(1L);
        values.publish(KuudraSupplies.PHASE).set("done");
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(FACTION).isEmpty());
        visit("crimson_isle");
        tab("Mage", "635", " ✔ Kill Kuudra Basic Tier");
        assertEquals(0, get(DAILY_KUUDRA_LEFT));
        assertEquals(1, get(QUESTS_READY));
        assertEquals("kuudra", ready.getFirst().get("category"));
        tab("Mage", "635", " ✖ Bladesoul");
        assertEquals(1, days.size());
        assertEquals(1, get(DAILY_KUUDRA_LEFT));
        assertEquals(5, get(DAILY_MINIBOSSES_LEFT));
    }

    @Test void quietFirstChecksAndExpiry() {
        tab("Barbarian", "11999", " ✔ Rescue Mission");
        assertTrue(ready.isEmpty());
        tab("Barbarian", "12000", " ✔ Rescue Mission");
        assertEquals("Now Hero with the Barbarians", get(LINE));
        assertTrue(get(CARD).toString().contains("Max"));
        assertTrue(values.get(NEXT_KUUDRA_TIER).isEmpty());
        game.ticks(401);
        assertTrue(values.get(RECENT).isEmpty());
        assertTrue(values.get(CARD).isPresent());
        page("Dragontail", "Rescue", 22);
        game.ticks(401);
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test void sacksAndLateTabUpdatesDoNotRepeatReady() {
        tab("Mage", "3000", FIVE);
        stock(12);
        values.publish(SackStock.STOCK).set(new SackStock(List.of(
                new SackStock.Entry("Digested Mushrooms", Optional.empty(), 8, true, 1))));
        assertEquals(1, ready.size());
        tab("Mage", "3000", " ✔ Digested Mushrooms x20", " ✖ Rescue Mission");
        assertEquals(1, ready.size());
        tab("Mage", "2900", " ✔ Digested Mushrooms x20", " ✖ Rescue Mission");
        assertEquals(0, get(REP_TODAY));
        assertTrue(titles.isEmpty());
    }

    @Test void allClaimedAndQuietWithoutFaction() {
        var entries = new ArrayList<GameText>();
        entries.add(GameText.of("Info"));
        entries.add(GameText.of("Faction Quests:"));
        for (String line : FIVE) entries.add(GameText.of(line));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
        stock(0);
        stock(10);
        assertTrue(values.get(CARD).isEmpty());
        tab("Mage", "3000", FIVE);
        for (String category : List.of("Fetch", "Dojo", "Rescue", "Kuudra", "Fishing"))
            page("Community Center", category, 22);
        assertEquals(5, get(QUESTS_CLAIMED));
        assertTrue(get(CARD).toString().contains("All quests claimed"));
        assertFalse(get(CARD).toString().contains("Claim at the Town Board"));
    }

    @Test void trophyAndProfileBaseline() {
        var profile = values.publish(SkyblockValues.PROFILE_ID);
        profile.set("first");
        tab("Mage", "900", FIVE);
        game.accept(new Facts.Chat(GameText.of("\uE02A TROPHY FISH! You caught Blobfish BRONZE!"), false));
        assertEquals(0, get(QUESTS_READY));
        game.accept(new Facts.Chat(GameText.of("\uE02A TROPHY FISH! You caught Slugfish BRONZE!"), false));
        assertEquals(1, get(QUESTS_READY));
        profile.set("second");
        tab("Mage", "7100", " ✔ Rescue Mission");
        assertEquals(0, get(REP_TODAY));
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(titles.isEmpty() && days.isEmpty());
        assertEquals(1, ready.size());
        profile.set("first");
        assertEquals(900, get(REPUTATION));
    }

    @Test void itemsHeldBeforeTheQuestCountAndOthersDoNot() {
        tab("Mage", "9,600", " ✖ Rescue Mission");
        stock(3);
        stock(12);
        tab("Mage", "9,600", " ✖ Rescue Mission", " ✖ Digested Mushrooms x20");
        tab("Mage", "9,610", " ✖ Rescue Mission", " ✖ Digested Mushrooms x20");
        assertTrue(get(CARD).toString().contains("12/20"), get(CARD).toString());
        assertTrue(ready.isEmpty());
        stock(0);
        assertFalse(get(CARD).toString().contains("12/20"), get(CARD).toString());
        stock(20);
        assertEquals(1, ready.size());
    }

    @Test void fetchTakesOnlyWhatIsMissingOutOfTheSacks() {
        var sent = new ArrayList<String>();
        var help = game.services().helpOffers();
        tab("Mage", "3000", FIVE);
        stock(12);
        assertTrue(help.next().isEmpty());
        var sacks = values.publish(SackStock.STOCK);
        sacks.set(new SackStock(List.of(new SackStock.Entry("Digested Mushrooms",
                Optional.of("DIGESTED_MUSHROOMS"), 40, true, 1))));
        assertEquals("Fetch 8", help.next().orElseThrow().button());
        assertTrue(game.alerts().contains("button [SBU] Digested Mushrooms · 40 in sacks [Fetch 8]"), game.alerts().toString());
        stock(15);
        assertEquals("Fetch 5", help.next().orElseThrow().button());
        stock(20);
        assertTrue(help.next().isEmpty(), "All in the inventory");
        stock(0);
        tab("Mage", "3000", " ✔ Digested Mushrooms x20", " ✖ Rescue Mission");
        assertTrue(help.next().isEmpty(), "Handed in");
        assertTrue(sent.isEmpty());
    }

    /** Only this feature runs here, so nobody publishes the tier. */
    @Test void kuudraRunCountsWithoutKuudraHealth() {
        tab("Mage", "9,620", FIVE);
        visit("kuudra");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(" ⏣ Kuudra's Hollow (T1)"))));
        values.publish(KuudraSupplies.PHASE).set("done");
        visit("crimson_isle");
        assertEquals(1, get(QUESTS_READY));
    }

    /** Every Kuudra feature off: nobody tells the phase either. */
    @Test void kuudraRunCountsFromItsLastLine() {
        tab("Mage", "9,620", FIVE);
        visit("kuudra");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(" ⏣ Kuudra's Hollow (T1)"))));
        game.accept(new Facts.Chat(GameText.of("KUUDRA DOWN!"), false));
        visit("crimson_isle");
        assertEquals(1, get(QUESTS_READY));
    }

    /** Hypixel names the profile seconds after a warp, when the inventory has been read already. */
    @Test void theItemsStayKnownWhenTheProfileIsNamedLate() {
        tab("Mage", "9,600", FIVE);
        stock(12);
        values.publish(SkyblockValues.PROFILE_ID).set("first");
        tab("Mage", "9,610", FIVE);
        assertTrue(get(CARD).toString().contains("12/20"), get(CARD).toString());
        assertTrue(ready.isEmpty());
        stock(20);
        assertEquals(1, ready.size());
    }
}
