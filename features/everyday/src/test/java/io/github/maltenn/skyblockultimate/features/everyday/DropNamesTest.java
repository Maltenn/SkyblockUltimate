package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.ChatAlerts.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatDisplay;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** Pet rarity, book names, the High Class Archfiend Helmet and dyes on the drop lines. */
class DropNamesTest {
    @TempDir Path folder;
    private Instant now = Instant.ofEpochSecond(1000);
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> drops = new ArrayList<>(), deleted = new ArrayList<>(), logged = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("drop.rare"), drops::add);
        game.services().triggers().listen(Id.of("drop.deleted"), deleted::add);
        game.services().triggers().listen(Id.of("collection.logged"), logged::add);
        chat("You are playing on profile: Apple");
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        game.kernel().settings().set(CollectionLog.SOUND, "none");
        // Its banner would stand for the notice that is tested here.
        game.kernel().settings().set(CollectionLog.BANNER, "off");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String formatted) {
        game.accept(new Facts.Chat(new GameText(formatted.replaceAll("§.", ""), formatted), false));
    }

    private void wear() {
        SkyblockItem helmet = ItemReader.read(ItemReader.parseJson("{\"id\":\"" + HelmetDrops.HELMET + "\"}"),
                "High Class Archfiend Helmet", List.of(), 1).orElseThrow();
        values.publish(SkyblockValues.ARMOR_HELMET).set(helmet);
    }

    private void book(String key) {
        game.kernel().events().post(new ItemGained("ENCHANTED_BOOK", key, "Enchanted Book", 1));
    }

    private String shown(String text) {
        var decision = game.services().chatDisplay().decorate(
                new ChatDisplay.Line(text, 0, now.toEpochMilli(), text));
        var line = new StringBuilder(text);
        decision.inserts().stream().sorted((a, b) -> b.at() - a.at())
                .forEach(i -> line.insert(i.at(), i.spans().getFirst().text()));
        return line.toString();
    }

    @Test
    void aPetIsNamedAndPricedByItsColour() {
        game.prices().lowestBin("SLUG;3", 700).lowestBin("SLUG;4", 9000);
        chat("§6§lPET DROP! §r§5Slug §6(+1300☘)");
        assertEquals("Slug", drops.getLast().get("item"));
        assertEquals("EPIC Slug", drops.getLast().get("name"));
        assertEquals(700.0, drops.getLast().get("value"));
        assertTrue(game.alerts().contains("title EPIC Slug"), game.alerts().toString());
        assertEquals("PET DROP! EPIC Slug (+1300☘)", shown("PET DROP! Slug (+1300☘)"));
        chat("§6§lRARE DROP! §r§6Baby Yeti Pet §r§b(+193 Magic Find)");
        assertEquals("LEGENDARY Baby Yeti Pet", drops.getLast().get("name"));
        assertTrue(game.alerts().contains("title LEGENDARY Baby Yeti Pet"), "a pet, whatever the label");
    }

    @Test
    void theOtherPetLinesGetTheWordToo() {
        chat("§6§lGREAT CATCH! §r§bYou caught a §r§7[Lvl 1] §r§9Squid§r§b!");
        assertEquals("GREAT CATCH! You caught a [Lvl 1] RARE Squid!", shown("GREAT CATCH! You caught a [Lvl 1] Squid!"));
        String claimed = "You claimed a Tarantula Pet! You can manage your Pets in the Pets Menu in your SkyBlock Menu.";
        chat("§aYou claimed a §r§5Tarantula Pet§r§a! §r§aYou can manage your Pets in the §r§fPets Menu§r§a in your §r§fSkyBlock Menu§r§a.");
        assertEquals(claimed.replace("a Tarantula", "an EPIC Tarantula"), shown(claimed));
        chat("§b[MVP§c+§b] Finch §r§ehas obtained §r§7[Lvl 1] §r§6Bal§r§e!");
        assertEquals("[MVP+] Finch has obtained [Lvl 1] LEGENDARY Bal!", shown("[MVP+] Finch has obtained [Lvl 1] Bal!"));
        chat("§e[NPC] Oringo§f: §b✆ §f§r§8• §6Blue Whale Pet");
        assertEquals("[NPC] Oringo: ✆ • LEGENDARY Blue Whale Pet", shown("[NPC] Oringo: ✆ • Blue Whale Pet"));
        assertTrue(drops.isEmpty());
    }

    @Test
    void noColourOrSwitchedOffLeavesTheLineAlone() {
        chat("PET DROP! Rat");
        assertEquals("PET DROP! Rat", shown("PET DROP! Rat"));
        chat("§6§lPET DROP! §r§5Slug");
        now = now.plusSeconds(30);
        assertEquals("PET DROP! Slug", shown("PET DROP! Slug"), "another line much later");
        now = now.minusSeconds(30);
        game.kernel().settings().set(FULL_NAMES, false);
        assertEquals("PET DROP! Slug", shown("PET DROP! Slug"));
    }

    @Test
    void anUnnamedBookTakesTheNameOfTheBookThatArrives() {
        game.prices().lowestBin("ENCHANTMENT_SMITE_6", 5000);
        chat("§6§lRARE DROP! §r§9Enchanted Book §r§b(+208 Magic Find)");
        assertTrue(drops.isEmpty(), "waits for the book");
        now = now.plusMillis(300);
        book("ENCHANTMENT_SMITE_6");
        assertEquals("Enchanted Book (Smite VI)", drops.getLast().get("item"));
        assertEquals("Smite VI", drops.getLast().get("name"));
        assertEquals(5000.0, drops.getLast().get("value"));
        assertEquals(1, drops.size());
        assertEquals("RARE DROP! Enchanted Book (Smite VI) (+208 Magic Find)", shown("RARE DROP! Enchanted Book (+208 Magic Find)"));
        assertEquals(1, logged.size(), logged.toString());
        assertEquals("SMITE;6", logged.getFirst().get("item_id"));
    }

    @Test
    void aBookJustBeforeItsLineCountsAndALateOneDoesNot() {
        book("ENCHANTMENT_ULTIMATE_CHIMERA_1");
        chat("RARE DROP! Enchanted Book");
        assertEquals("Chimera I", drops.getLast().get("name"));
        chat("RARE DROP! Enchanted Book");
        game.ticks(20);
        assertEquals("Enchanted Book", drops.getLast().get("name"));
        assertEquals(2, drops.size());
        book("ENCHANTMENT_SMITE_6");
        assertEquals(2, drops.size());
    }

    @Test
    void twoBooksAtOnceAreBothLoggedButChatStaysPlain() {
        chat("RARE DROP! Enchanted Book");
        chat("RARE DROP! Enchanted Book");
        book("ENCHANTMENT_SMITE_6");
        book("ENCHANTMENT_CRITICAL_6");
        assertEquals(List.of("Smite VI", "Critical VI"), drops.stream().map(d -> d.get("name")).toList());
        assertEquals("RARE DROP! Enchanted Book", shown("RARE DROP! Enchanted Book"));
    }

    @Test
    void theHelmetDoublesADrop() {
        wear();
        game.prices().name("ISOPOD_HUSK", "Isopod Husk").lowestBin("ISOPOD_HUSK", 1000);
        chat("VERY RARE DROP! Isopod Husk");
        assertTrue(drops.isEmpty());
        chat("JACKPOT! You just DOUBLED a Isopod Husk!");
        assertEquals(2L, drops.getLast().get("count"));
        assertEquals(2000.0, drops.getLast().get("value"));
        assertEquals(true, drops.getLast().get("doubled"));
        assertTrue(game.alerts().contains("title Isopod Husk · doubled"), game.alerts().toString());
        game.ticks(40);
        assertEquals(1, drops.size());
        assertEquals(1L, values.get(DOUBLED).orElseThrow());
        assertEquals(1000.0, values.get(NET).orElseThrow());
    }

    @Test
    void aDeletedDropIsNotCounted() {
        wear();
        game.prices().name("ISOPOD_HUSK", "Isopod Husk").lowestBin("ISOPOD_HUSK", 1000);
        chat("VERY RARE DROP! Isopod Husk");
        chat("WOMP WOMP! You just DELETED a Isopod Husk!");
        game.ticks(40);
        assertTrue(drops.isEmpty());
        assertTrue(logged.isEmpty());
        assertEquals(0L, values.get(TOTAL).orElseThrow());
        assertEquals("Isopod Husk", deleted.getFirst().get("item"));
        assertEquals(1L, values.get(DELETED).orElseThrow());
        assertEquals(-1000.0, values.get(NET).orElseThrow());
        assertTrue(game.alerts().stream().noneMatch(a -> a.startsWith("title") || a.startsWith("sound")),
                game.alerts().toString());
    }

    @Test
    void theHelmetLineMayNameTheHelmet() {
        wear();
        chat("VERY RARE DROP! Isopod Husk");
        chat("JACKPOT! Your High Class Archfiend Helmet just DOUBLED a Isopod Husk!");
        assertEquals(2L, drops.getLast().get("count"));
        chat("VERY RARE DROP! Isopod Husk");
        chat("WOMP WOMP! Your High Class Archfiend Helmet just DELETED a Isopod Husk!");
        game.ticks(40);
        assertEquals(1, drops.size());
        assertEquals(1, deleted.size());
    }

    @Test
    void theHelmetLineNamesAnUnnamedBookAndSpellsPetsItsOwnWay() {
        wear();
        chat("RARE DROP! Enchanted Book");
        chat("JACKPOT! You just DOUBLED a Enchanted Book (Piscary VI)!");
        assertEquals("Piscary VI", drops.getLast().get("name"));
        assertEquals(2L, drops.getLast().get("count"));
        chat("RARE DROP! Flying Fish Pet (+193 Magic Find)");
        chat("JACKPOT! You just DOUBLED a [Lvl 1] Flying Fish!");
        assertEquals("Flying Fish Pet", drops.getLast().get("item"));
        assertEquals(2L, drops.getLast().get("count"));
        chat("RARE DROP! Enchanted Book (Flash 1)");
        chat("WOMP WOMP! You just DELETED a Enchanted Book (Flash I)!");
        assertEquals(2, drops.size());
        assertEquals(1, deleted.size());
    }

    @Test
    void withTheHelmetASilentDropIsKeptAfterAMoment() {
        wear();
        chat("VERY RARE DROP! Isopod Husk");
        chat("JACKPOT! You just DOUBLED a Mystery Thing!");
        assertTrue(drops.isEmpty());
        game.ticks(6);
        assertEquals(1L, drops.getLast().get("count"));
    }

    @Test
    void aWarpDoesNotLoseAHeldDrop() {
        wear();
        chat("VERY RARE DROP! Isopod Husk");
        chat("RARE DROP! Enchanted Book");
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(2, drops.size());
        assertEquals(2, logged.size(), "the log takes both, the book as a discovery: " + logged);
        assertEquals(2L, values.get(TOTAL).orElseThrow());
    }

    @Test
    void yourOwnDyesAreDropsAndOthersAreNot() {
        chat("WOW! [MVP+] Finch found an Aquamarine Dye #95!");
        chat("WOW! [MVP+] River_7 found a Necron Dye #7!");
        assertTrue(drops.isEmpty(), "nobody knows yet who you are");
        game.kernel().events().post(new MobsUpdated(List.of(), "River_7"));
        game.ticks(1);
        assertEquals(List.of("Necron Dye"), drops.stream().map(d -> d.get("item")).toList());
        assertTrue(game.alerts().contains("title Necron Dye"));
        chat("SUPER WOW! [MVP+] River_7 lootshared an Iceberg Dye!");
        assertEquals("Iceberg Dye", drops.getLast().get("item"));
        assertEquals(true, drops.getLast().get("lootshare"));
        assertEquals("dye", drops.getLast().get("rarity"));
        chat("SUPER WOW! [MVP+] Finch lootshared an Iceberg Dye!");
        assertEquals(2, drops.size());
    }

    @Test
    void aDeletedDyeIsNotLoggedAndTheTreasureDyeIsAnnouncedOnce() {
        game.kernel().events().post(new MobsUpdated(List.of(), "River_7"));
        chat("WOW! River_7 found a Treasure Dye!");
        assertEquals(1, drops.size());
        assertTrue(game.alerts().stream().noneMatch(a -> a.contains("Treasure Dye")), "fishing says that one");
        wear();
        chat("WOW! River_7 found a Necron Dye!");
        chat("Tragically, this item was DELETED by their High Class Archfiend Helmet!");
        assertEquals(1, drops.size());
        assertEquals("Necron Dye", deleted.getLast().get("item"));
    }

    @Test
    void withoutTheHelmetADropIsToldAtOnce() {
        chat("VERY RARE DROP! Isopod Husk");
        assertEquals(1, drops.size());
        assertEquals(false, drops.getFirst().get("doubled"));
        assertTrue(game.alerts().contains("title Isopod Husk"), game.alerts().toString());
    }

    @Test
    void yourNameIsStillKnownAfterAWarp() {
        game.kernel().events().post(new MobsUpdated(List.of(), "River_7"));
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        chat("WOW! [MVP+] River_7 found a Necron Dye #7!");
        assertEquals(1, drops.size());
    }

    @Test
    void renamedBooksKeepTheNameTheGameShows() {
        game.prices().lowestBin("ENCHANTMENT_LOOTING_NEW_7", 9000);
        assertEquals(Optional.of("Looting VII"), DropNames.titleOf("ENCHANTMENT_LOOTING_NEW_7"));
        assertEquals(Optional.of("Duplex I"), DropNames.titleOf("ENCHANTMENT_ULTIMATE_REITERATE_1"));
        assertEquals(Optional.of("Ultimate Wise V"), DropNames.titleOf("ENCHANTMENT_ULTIMATE_WISE_5"));
        chat("RARE DROP! Enchanted Book");
        book("ENCHANTMENT_LOOTING_NEW_7");
        assertEquals("Looting VII", drops.getLast().get("name"));
        assertEquals(9000.0, drops.getLast().get("value"));
    }
}
