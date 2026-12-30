package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.time.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage.Row;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DyesTest {
    @TempDir Path folder;
    private Instant now = SkyblockCalendar.startOf(535, new SkyblockDate(SkyblockDate.Season.EARLY_SPRING, 1)).plusSeconds(100);
    private ReplayHarness game;
    private RankedPage page;

    @BeforeEach void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().installRankedPages(opened -> {
            page = opened;
            return true;
        });
        game.prices().lowestBin("DYE_ARCHFIEND", 200_000_000).lowestBin("DYE_MATCHA", 50_000_000).lowestBin("RED_GIFT", 100_000);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        profile(1);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void profile(int number) {
        chat("You are playing on profile: " + (number == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + number);
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private Tracker tracker(String id) { return game.services().trackers().tracker(Id.of(id)); }

    private void open() {
        page = null;
        assertEquals("", game.services().modCommands().run("dyes").text());
    }

    private Row row(int tab, String id) {
        return page.rows(tab).stream().filter(row -> row.id().equals(id)).findFirst().orElseThrow();
    }

    private String details(String id) { return page.details(id).stream().map(DyesTest::text).collect(Collectors.joining("\n")); }

    private static String text(Element element) {
        return switch (element) {
            case Element.Text text -> text.spans().stream().map(Span::text).collect(Collectors.joining()).strip();
            case Element.Box box -> text(box.child());
            case Element.Flex flex -> text(flex.child());
            case Element.Flow flow -> flow.children().stream().map(DyesTest::text).filter(part -> !part.isEmpty())
                    .collect(Collectors.joining(" : "));
            case Element.Columns columns -> text(columns.label()) + columns.cells().stream().map(cell -> " : " + text(cell))
                    .collect(Collectors.joining());
            default -> "";
        };
    }

    private void kill(String name) {
        game.kernel().events().post(new KillCredited(new MobDied(1, name, OptionalLong.empty(), List.of(), true), KillCredited.Proof.HIT));
    }

    private static SlotItem dye(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name), Arrays.stream(lore).map(GameText::of).toList());
    }

    @Test void everyDyeOnceInEveryOrder() {
        open();
        assertEquals("0 of 70", page.facts());
        for (int tab = 0; tab < page.tabs().size(); tab++) {
            assertEquals(70, page.rows(tab).stream().map(Row::id).distinct().count());
            assertEquals(70, page.rows(tab).size());
        }
        // Groups stay together, and every row has something to say and to do.
        var groups = new ArrayList<String>();
        for (Row row : page.rows(DyesPage.CLOSEST)) {
            if (groups.isEmpty() || !groups.getLast().equals(row.group())) groups.add(row.group());
            assertFalse(row.note().isEmpty(), row.id());
            assertFalse(page.details(row.id()).isEmpty(), row.id());
            assertTrue(page.actions(row.id()).stream().filter(RankedPage.Action::main).count() <= 1);
        }
        assertEquals(List.of("By playing", "For coins", "In a shop", "Sold now and then"), groups);
        assertEquals("Type /sbu dyes", game.services().modCommands().run("dyes red").text());
    }

    @Test void whatThePlayerDoesComesFirst() {
        tracker("slayer").add("bosses_zombie_3", 900);
        open();
        var first = page.rows(DyesPage.CLOSEST).getFirst();
        assertEquals("DYE_MATCHA", first.id());
        assertEquals("You already play for it", first.group());
        assertEquals("3× this year · Revenant Horror III", first.note());
        assertEquals("50M", first.price());
        var text = details("DYE_MATCHA");
        assertTrue(text.contains("Revenant Horror III : 166.7k : 900"), text);
        assertTrue(text.contains("Revenant Horror I : 833.3k : –"), text);
        assertTrue(text.contains("Filled : Not seen"), text);
        assertTrue(text.contains("Magic Find : Not seen"), text);
        assertEquals("sbu area Maddox", page.actions("DYE_MATCHA").getLast().command().map(MenuButton::command).orElseThrow());

        long version = page.version();
        tracker("rng.slayer.zombie").add("xp", 20_000_000);
        tracker("rng.slayer.zombie").setLabel("drop", "Matcha Dye");
        tracker("diana_rates").setLabel("menu_magic_find", "200");
        for (int i = 0; i < 50; i++) page.version();
        assertTrue(page.version() > version);
        text = details("DYE_MATCHA");
        assertTrue(text.contains("Revenant Horror III : 55,556 : 900"), text);
        assertTrue(text.contains("Filled : 20M of 25M"), text);
        assertTrue(text.contains("Picked."), text);
        assertTrue(text.contains("Magic Find : +200%"), text);
        game.kernel().services().get(Settings.class).set(Dyes.MAGIC_FIND, 500.);
        open();
        assertTrue(details("DYE_MATCHA").contains("Revenant Horror III : 27,778"));
    }

    @Test void countsWhatNobodyElseCounts() {
        for (int i = 0; i < 4; i++) kill("Wither Skeleton");
        kill("Zombie");
        var triggers = game.services().triggers();
        triggers.fire(Id.of("combat.special_killed"), Map.of("kind", "runic", "name", "Zombie", "level", 163));
        triggers.fire(Id.of("combat.special_killed"), Map.of("kind", "corrupted", "name", "Zombie", "level", 163));
        triggers.fire(Id.of("combat.special_killed"), Map.of("kind", "both", "name", "Zombie", "level", 700));
        triggers.fire(Id.of("combat.special_killed"), Map.of("kind", "runic", "name", "Zombie", "level", -1));
        triggers.fire(Id.of("kuudra.run_done"), Map.of("tier", 5));
        triggers.fire(Id.of("gifts.used"), Map.of("type", "red"));
        triggers.fire(Id.of("gifts.used"), Map.of("type", "white"));
        open();
        assertTrue(details("DYE_BONE").contains(" : 4"), details("DYE_BONE"));
        assertTrue(details("DYE_CYCLAMEN").contains("Common mobs : 5M : 4"), details("DYE_CYCLAMEN"));
        assertTrue(details("DYE_PERIWINKLE").contains("Level 150 to 199 : 50,000 : 1"), details("DYE_PERIWINKLE"));
        assertTrue(details("DYE_PERIWINKLE").contains("Level 200 and up : 25,000 : 1"));
        assertTrue(details("TENTACLE_DYE").contains("Infernal : 10,000 : 1"));
        assertTrue(details("DYE_HOLLY").contains("Red Gift : 8,000 : 1"));
        assertTrue(details("DYE_HOLLY").contains("Costs : ~800M coins"), details("DYE_HOLLY"));
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        open();
        assertTrue(details("DYE_CYCLAMEN").contains("Common mobs : 5M : 4"));
        profile(2);
        open();
        assertTrue(details("DYE_CYCLAMEN").contains("Common mobs : 5M : –"));
    }

    @Test void vincentsMenusAreBelieved() {
        open();
        assertEquals("Year 535 : 3× Matcha · 2× Aquamarine, Celeste", text(page.summary().getFirst()));
        assertTrue(page.summary().stream().anyMatch(line -> text(line).startsWith("Worked out")));
        assertTrue(details("DYE_ARCHFIEND").contains("Year 536 : 3× in 5d"), details("DYE_ARCHFIEND"));
        game.menuInTwoParts(1, "Dyes", List.of(
                dye(10, "Matcha Dye", "Combinable in Anvil", "", "This dye is 3x as common during", "SkyBlock Year 535!"),
                dye(11, "Celeste Dye", "This dye is 2x as common during", "SkyBlock Year 535!"),
                dye(12, "Jade Dye", "This dye is 2x as common during", "SkyBlock Year 534!")));
        open();
        assertEquals("Year 535 : 3× Matcha · 2× Aquamarine, Celeste", text(page.summary().getFirst()));
        assertFalse(page.summary().stream().anyMatch(line -> text(line).startsWith("Worked out")));
        // He says something else: only he counts, and nothing is worked out any more.
        game.menuInTwoParts(2, "Dyes", List.of(dye(10, "Jade Dye", "This dye is 2x as common during", "SkyBlock Year 535!")));
        open();
        assertEquals("Year 535 : 3× Matcha · 2× Celeste, Jade", text(page.summary().getFirst()));
        assertFalse(details("DYE_ARCHFIEND").contains("Year 536"));
        now = now.plusSeconds(SkyblockCalendar.YEAR_SECONDS);
        open();
        assertEquals("Year 536 : 3× Archfiend · 2× Wild Strawberry, Pelt", text(page.summary().getFirst()));
    }

    @Test void theGuideAndOwnDropsAreNotCountedTwice() {
        game.services().triggers().fire(Id.of("drop.rare"), Map.of("item", "Jade Dye", "count", 1L));
        open();
        assertEquals("1 of 70", page.facts());
        assertEquals("You had one", row(DyesPage.CLOSEST, "DYE_JADE").group());
        game.menuInTwoParts(1, "Dye Guide", List.of(dye(10, "Jade Dye", "You've dropped: 1", "You've bought: 1"),
                dye(11, "Mango Dye", "You've dropped: 0", "You've bought: 0")));
        open();
        assertEquals("1 of 70", page.facts());
        assertTrue(details("DYE_JADE").contains("You got : 2×"), details("DYE_JADE"));
        game.services().triggers().fire(Id.of("drop.rare"), Map.of("item", "Mango Dye", "count", 1L));
        open();
        assertEquals("2 of 70", page.facts());
    }

    @Test void noMarketNoPrices() {
        game.prices().valuation(Valuation.NPC);
        open();
        assertEquals("", row(DyesPage.CLOSEST, "DYE_MATCHA").price());
        assertFalse(details("DYE_MATCHA").contains("Auction House"));
        assertTrue(page.actions("DYE_JADE").stream().noneMatch(action -> action.label().equals("Auctions")));
    }

    @Test void wikiAsksFirst() {
        open();
        page.actions("DYE_WILD_STRAWBERRY").getFirst().local().orElseThrow().run();
        assertEquals("https://hypixelskyblock.minecraft.wiki/w/Wild_Strawberry_Dye",
                game.links().confirmations().getLast().uri().toString());
    }
}
