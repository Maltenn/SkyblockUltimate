package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code /sbu buy sources} for players without a market, and what others see there. */
class MaterialPageTest {
    private ReplayHarness game;
    private RankedPage page;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().value().equals("items.shopping_list")).toList()));
        game.services().installRankedPages(opened -> {
            page = opened;
            return true;
        });
        game.warp("mini1", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
    }

    @AfterEach
    void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void list(Valuation valuation, String items) {
        game.prices().valuation(valuation);
        game.kernel().settings().set(ShoppingList.ITEMS, items);
        game.ticks(21);
        var reply = game.services().modCommands().run("buy sources");
        assertTrue(reply.done(), reply.text());
    }

    private String text() {
        var text = new StringBuilder(page.facts()).append('\n');
        String group = "";
        for (var row : page.rows(0)) {
            if (!row.group().equals(group)) text.append("== ").append(group = row.group()).append('\n');
            text.append(row.name()).append(" | ").append(row.note()).append(" | ").append(row.gain()).append(" | ").append(row.price())
                    .append(" | ").append(row.state()).append('\n');
        }
        return text.toString();
    }

    private RankedPage.Row row(String id) {
        return page.rows(0).stream().filter(row -> row.id().equals(id)).findFirst().orElseThrow(() -> new AssertionError(text()));
    }

    private String details(String id) { return String.join("\n", AccessoryPages.text(page.details(id))); }

    private List<String> commands(String id) {
        return page.actions(id).stream().flatMap(action -> action.command().stream()).map(MenuButton::command).toList();
    }

    private void track(String tracker, String counter, double amount) {
        game.kernel().services().get(Trackers.class).tracker(Id.of(tracker)).add(counter, amount);
    }

    @Test
    void oneTripStandsUnderOneHeading() {
        list(Valuation.NPC, "ENCHANTED_COAL_BLOCK,SUPER_COMPACTOR_3000,ENCHANTED_EMERALD");
        assertEquals("Hub · 2 in one trip", row("COAL").group(), text());
        assertEquals("Hub · 2 in one trip", row("COBBLESTONE").group());
        assertEquals("Deep Caverns · 2 in one trip", row("EMERALD").group());
        assertEquals("Coal Mine · Mine", row("COAL").note());
        // Nothing says how long mining takes, so no time stands there and the minion is only named beside it.
        assertEquals("", row("COAL").gain());
        assertTrue(row("COAL").price().startsWith("minion "), row("COAL").price());
        assertTrue(details("COAL").contains("On the same trip\nCobblestone : Coal Mine"), details("COAL"));
        assertFalse(text().toLowerCase(java.util.Locale.ROOT).contains("best"));
        assertEquals(List.of("sbu area Coal Mine"), commands("COAL"), "already in the Hub");
        assertEquals(List.of("sbu area Slimehill", "warp deep"), commands("EMERALD"));
        assertTrue(page.actions("EMERALD").getLast().main());
    }

    @Test
    void ownRatesDecideAndAMinionWinsOnlyWhenItIsNoSlower() {
        track("garden.milestones", "Wheat.rate", 60_000);
        list(Valuation.NPC, "HAY_BLOCK:1000");
        assertEquals("9m", row("WHEAT").gain(), text());
        assertTrue(details("WHEAT").contains("Fastest first\nYour Garden : 9m"), details("WHEAT"));
        game.kernel().services().get(Trackers.class).tracker(Id.of("garden.milestones")).replace("Wheat.rate", 2);
        for (int i = 0; i < 40; i++) page.version();
        assertEquals("Minions", row("WHEAT").group(), text());
        assertTrue(row("WHEAT").price().endsWith("by hand"), row("WHEAT").price());
        assertEquals(List.of("sbu minions"), commands("WHEAT"));
    }

    @Test
    void aShopLeadsWhenItCostsNextToNothing() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 5,000,000"))));
        list(Valuation.NPC, "HAY_BLOCK:10");
        assertEquals("Now", row("WHEAT").gain(), text());
        assertTrue(row("WHEAT").note().endsWith(" coins"), text());
        list(Valuation.NPC, "HAY_BLOCK:1000");
        assertTrue(details("WHEAT").contains("An NPC sells about 640 of an item a day"), details("WHEAT"));
        // Mayor Diaz: ten times as much.
        try (var spree = game.session().values().publish(NpcStock.SPREE)) {
            spree.set(true);
            list(Valuation.NPC, "HAY_BLOCK:1000");
            assertTrue(details("WHEAT").contains("An NPC sells about 6,400 of an item a day"), details("WHEAT"));
        }
    }

    @Test
    void mobsThePlayerKillsComeFirst() {
        list(Valuation.NPC, "ENCHANTED_ENDER_PEARL:4");
        assertEquals("6 mobs have it", row("ENDER_PEARL").note(), text());
        track("mob_kills", "enderman", 500);
        list(Valuation.NPC, "ENCHANTED_ENDER_PEARL:5");
        var body = details("ENDER_PEARL");
        assertTrue(body.contains("Enderman"), body);
        assertTrue(body.indexOf("Enderman :") < body.indexOf("Voidling Extremist"), body);
    }

    @Test
    void aMarketBuysAndShowsSourcesOnlyInTheDetails() {
        game.prices().name("COAL", "Coal").bazaar("COAL", 4, 2);
        list(Valuation.MARKET, "COAL:640");
        assertEquals("Buy", row("COAL").group(), text());
        assertEquals("Bazaar", row("COAL").price());
        assertTrue(details("COAL").contains("Coal Mine"), details("COAL"));
        assertEquals(List.of("sbu area Coal Mine"), commands("COAL"), "for those who would rather mine it");
    }

    @Test
    void theCardNamesThePlaceOnlyWithoutAMarket() {
        list(Valuation.NPC, "ENCHANTED_COAL");
        var card = game.session().values().get(ShoppingList.CARD).orElseThrow();
        assertTrue(AccessoryPages.text(card.normal()).contains("Coal Mine"), AccessoryPages.text(card.normal()));
        list(Valuation.MARKET, "ENCHANTED_COAL:2");
        card = game.session().values().get(ShoppingList.CARD).orElseThrow();
        assertFalse(AccessoryPages.text(card.normal()).contains("Coal Mine"));
    }

    @Test
    void nothingOnTheList() {
        list(Valuation.NPC, "");
        assertEquals(List.of(), page.rows(0));
        assertTrue(page.nothing(0).contains("/sbu buy"));
    }
}
