package io.github.maltenn.skyblockultimate.domain.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.CityProjectPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.sidebar.SidebarPatterns;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.LiveEvidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecordingGuideTest {
    private final PatternCatalog catalog = new PatternCatalog();

    RecordingGuideTest() {
        PatternCatalog live = new PatternCatalog();
        io.github.maltenn.skyblockultimate.domain.actionbar.ActionBarState.register(live);
        MenuTypes.register(live);
        SidebarPatterns.register(live);
        // Exercise checklist transitions even after the live examples graduate to VERIFIED.
        for (PatternCatalog.Entry e : live.entries()) {
            String key = e.declared().key().value();
            Confidence confidence = key.equals("sidebar.copper") || key.equals("actionbar.skill_xp")
                    || key.equals("sidebar.profile_mode") || key.equals("sidebar.motes")
                    || key.startsWith("menu.") && !key.equals("menu.skyblock_menu")
                    ? Confidence.UNVERIFIED : e.confidence();
            catalog.add(e.declared(), confidence, e.source());
        }
    }

    @Test
    void asksForNothingThatIsAlreadyRecorded() {
        var recorded = LiveEvidence.recorded();
        assertTrue(recorded.contains("menu.your_bags") && !recorded.contains("menu.harp"), "a played song is still missing");
        var guide = new RecordingGuide(catalog, List.of(Id.of("menu.your_bags")), recorded);
        assertTrue(guide.items().stream().noneMatch(item -> recorded.contains(item.key().value())));
        assertTrue(guide.total() > 0);
        assertTrue(guide.seen().contains(Id.of("menu.your_bags")), "an old tick stays saved");
    }

    @Test
    void patternsThatComeLaterJoinTheList() {
        RecordingGuide guide = new RecordingGuide(catalog, List.of(Id.of("chat.late_seen")));
        int first = guide.total();
        catalog.unverified(TextPattern.of("chat.late", "Late", "Late"), TextPattern.of("chat.late_seen", "Seen", "Seen"));
        assertEquals(first + 2, guide.total());
        assertEquals(List.of(Id.of("chat.late_seen")), guide.seen());
    }

    @Test
    void ticksOfPatternsThatComeLaterAreSavedAndReset() {
        RecordingGuide guide = new RecordingGuide(catalog, List.of(Id.of("chat.late_seen")));
        assertTrue(guide.seen().contains(Id.of("chat.late_seen")), "saved before its pattern joined");
        guide.reset();
        catalog.unverified(TextPattern.of("chat.late_seen", "Seen", "Seen"));
        assertTrue(guide.seen().isEmpty(), "a reset forgets it too");
    }

    @Test
    void listsWhatIsNotYetVerifiedWithAHint() {
        RecordingGuide guide = new RecordingGuide(catalog, List.of());
        assertTrue(guide.items().stream().noneMatch(i -> i.key().value().equals("menu.skyblock_menu")),
                "verified patterns are not on the list");
        assertTrue(guide.items().stream().allMatch(i -> !i.hint().isBlank() && !i.area().isBlank()));
        assertEquals("Type /bags, then click the Quiver", item(guide, "menu.your_bags").hint());
    }

    @Test
    void whatNoRecordingCanTickIsNotAskedForButStaysSaved() {
        catalog.unverified(TextPattern.of("item.test.damage", "Damage", "Damage"), TextPattern.of("chat.test", "Hi", "Hi"));
        // The progress file of an older version: one key that left the list, one that is still on it.
        RecordingGuide guide = new RecordingGuide(catalog, List.of(Id.of("item.test.damage"), Id.of("menu.your_bags")));
        assertTrue(catalog.contains(Id.of("menu.sell_all")));
        List<String> keys = guide.items().stream().map(i -> i.key().value()).toList();
        assertTrue(keys.contains("chat.test"));
        assertFalse(keys.contains("item.test.damage"), "item lore has no route");
        assertFalse(keys.contains("menu.sell_all"), "a button is no menu title");
        assertTrue(item(guide, "menu.your_bags").done());
        assertTrue(guide.seen().containsAll(List.of(Id.of("item.test.damage"), Id.of("menu.your_bags"))));
    }

    @Test
    void oneActionIsOneStep() {
        PatternCatalog boss = new PatternCatalog();
        boss.unverified(TextPattern.of("sidebar.combat.magma_boss", "Boss: \\d+%", "Boss: 45%"),
                TextPattern.of("sidebar.combat.magma_soaked", "Damage Soaked:", "Damage Soaked:"),
                TextPattern.of("menu.your_bags", "Your Bags", "Your Bags"),
                TextPattern.of("menu.bingo.title", "Bingo Card", "Bingo Card"),
                TextPattern.of("chat.test", "Hi", "Hi"));
        RecordingGuide guide = new RecordingGuide(boss, List.of());
        assertEquals(List.of("Magma Boss", "Menus", "Chat", "Bingo profile"),
                guide.steps().stream().map(RecordingGuide.Step::area).toList(), "file order, unknown ones, optional ones");
        List<RecordingGuide.Step> steps = new ArrayList<>();
        guide.accept(new Facts.Scoreboard(text("SKYBLOCK"), List.of(text("Boss: 45%"))), item -> steps.add(guide.step(item)));
        assertEquals(1, steps.getFirst().seen());
        assertEquals(2, steps.getFirst().parts());
        assertFalse(steps.getFirst().done());
        assertEquals("Magma Boss", guide.steps().get(2).area(), "a step that is half done makes room for new ones");
        guide.accept(new Facts.Scoreboard(text("SKYBLOCK"), List.of(text("Damage Soaked:"))), item -> steps.add(guide.step(item)));
        assertTrue(steps.getLast().done());
    }

    @Test
    void ticksOffWhatAFactContainsOnceAndRemembers() {
        RecordingGuide guide = new RecordingGuide(catalog, List.of());
        List<Id> ticked = new ArrayList<>();
        assertTrue(guide.accept(new Facts.MenuOpened(1, text("Auction House"), 54), item -> ticked.add(item.key())));
        assertFalse(guide.accept(new Facts.MenuOpened(2, text("Auction House"), 54), item -> ticked.add(item.key())));
        assertTrue(guide.accept(new Facts.Scoreboard(text("SKYBLOCK"), List.of(text("Copper: 3,416"))),
                item -> ticked.add(item.key())));
        assertEquals(List.of(Id.of("menu.auction_house"), Id.of("sidebar.copper")), ticked);
        assertTrue(item(guide, "menu.auction_house").done());

        RecordingGuide reloaded = new RecordingGuide(catalog, guide.seen());
        assertEquals(guide.seen(), reloaded.seen());
        assertTrue(reloaded.remaining().stream().noneMatch(i -> i.key().value().equals("menu.auction_house")));
        reloaded.reset();
        assertTrue(reloaded.seen().isEmpty());
    }

    @Test
    void optionalItemsComeLast() {
        List<RecordingGuide.Item> remaining = new RecordingGuide(catalog, List.of()).remaining();
        int firstOptional = remaining.indexOf(remaining.stream().filter(RecordingGuide.Item::optional).findFirst().orElseThrow());
        assertTrue(remaining.subList(firstOptional, remaining.size()).stream().allMatch(RecordingGuide.Item::optional));
    }

    @Test
    void recordsCurrentMenusAndTitleButNeverRequestsTheRetiredAreaLine() {
        RecordingGuide guide = new RecordingGuide(catalog, List.of());
        assertTrue(guide.items().stream().noneMatch(i -> i.key().value().equals("sidebar.area")));
        guide.accept(new Facts.Scoreboard(text("SKYBLOCK ♲"), List.of(text("Brass: 260"),
                text("Motes: 2,868,052.5"))), ignored -> {});
        for (String key : List.of("sidebar.profile_mode", "sidebar.copper", "sidebar.motes")) {
            assertTrue(item(guide, key).done(), key);
        }
        for (String[] pair : List.of(
                new String[]{"(1/3) Crafted Minions", "crafted_minions"},
                new String[]{"(2/3) Armor Sets", "wardrobe"},
                new String[]{"(1/3) Loadouts", "loadouts"},
                new String[]{"(6/6) Accessory Bag", "accessory_bag"},
                new String[]{"(1/2) Equipment Sets", "equipment_and_stats"},
                new String[]{"(1/4) Abiphone Flip+: Clockwork", "contacts"},
                new String[]{"Melody ♫", "melody"},
                new String[]{"Harp - Hymn to the Joy", "harp"},
                new String[]{"Party Finder", "party_finder"})) {
            assertEquals(pair[1], MenuTypes.recognise(catalog, pair[0]).orElseThrow().type());
            guide.accept(new Facts.MenuOpened(1, text(pair[0]), 54), ignored -> {});
            assertTrue(item(guide, "menu." + pair[1]).done(), pair[0]);
        }
        assertTrue(MenuTypes.recognise(catalog, "Abiphone Repair Shop").isEmpty());
        assertEquals("2/3", MenuTypes.recognise(catalog, "(2/3) Armor Sets").orElseThrow().detail().orElseThrow());
    }

    @Test
    void loreOfTheProgressMenusTicksOnlyInThem() {
        RecordingGuide guide = new RecordingGuide(catalog, List.of());
        var item = new Facts.MenuContents(1, List.of(new io.github.maltenn.skyblockultimate.domain.fact.SlotItem(10,
                "minecraft:paper", null, 1, text("Suus"), List.of(text("This task can only be completed once!")))));
        guide.accept(new Facts.MenuOpened(1, text("Large Chest"), 54), ignored -> {});
        guide.accept(item, ignored -> {});
        assertFalse(item(guide, "lore.progress.task_open").done());
        guide.accept(new Facts.MenuOpened(1, text("Miscellaneous ➜ Abiphone Contac"), 54), ignored -> {});
        guide.accept(item, ignored -> {});
        assertTrue(item(guide, "lore.progress.task_open").done());
    }

    @Test
    void skillXpMustAppearOnTheActionBar() {
        RecordingGuide guide = new RecordingGuide(catalog, List.of());
        GameText message = text("123/123     +3 Mining (45.2%)     100/100");
        assertFalse(guide.accept(new Facts.Chat(message, false), ignored -> {}));
        assertTrue(guide.accept(new Facts.Chat(message, true), ignored -> {}));
        assertTrue(item(guide, "actionbar.skill_xp").done());
    }

    private static RecordingGuide.Item item(RecordingGuide guide, String key) {
        return guide.items().stream().filter(i -> i.key().value().equals(key)).findFirst().orElseThrow();
    }

    private static GameText text(String plain) {
        return new GameText(plain, plain);
    }

    @Test
    void tabNamesCountWithAndWithoutTheirValue() {
        catalog.unverified(TextPattern.of("tab.test.name", "Pet", "Pet"), TextPattern.of("tab.test.line", "Farming 54: 100%", "Farming 54: 100%"));
        RecordingGuide guide = new RecordingGuide(catalog, List.of());
        assertFalse(guide.accept(new Facts.Chat(text("Pet"), false), ignored -> {}), "chat does not tick the tab list");
        assertTrue(guide.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(text(""), text("Pet: None"), text(" Farming 54: 100%"))), ignored -> {}));
        assertTrue(item(guide, "tab.test.name").done());
        assertTrue(item(guide, "tab.test.line").done());
    }

    @Test
    void factoryLoreCountsOnlyInTheFactory() {
        catalog.unverified(TextPattern.of("lore.chocolate_factory.produces", ".*Chocolate per second!",
                "and produce +460 Chocolate per second!"));
        RecordingGuide guide = new RecordingGuide(catalog, List.of());
        var page = new Facts.MenuContents(3, List.of(slot(10, "Rabbit", "and produce +460 Chocolate per second!")));
        assertFalse(guide.accept(page, ignored -> {}), "no menu was opened");
        guide.accept(new Facts.MenuOpened(3, text("Chest"), 54), ignored -> {});
        assertFalse(guide.accept(page, ignored -> {}));
        guide.accept(new Facts.MenuOpened(4, text("Chocolate Factory"), 54), ignored -> {});
        assertFalse(guide.accept(page, ignored -> {}), "a late page of the menu before");
        guide.accept(new Facts.MenuClosed(4), ignored -> {});
        assertFalse(guide.accept(new Facts.MenuContents(4, page.items()), ignored -> {}));
        guide.accept(new Facts.MenuOpened(3, text("Chocolate Factory"), 54), ignored -> {});
        assertTrue(guide.accept(page, ignored -> {}));
        assertTrue(item(guide, "lore.chocolate_factory.produces").done());
    }

    @Test
    void aCityProjectTicksEachPartOnce() {
        PatternCatalog projects = new PatternCatalog();
        projects.unverified(CityProjectPatterns.PROJECT, CityProjectPatterns.OPEN, CityProjectPatterns.READY, CityProjectPatterns.COMPLETE,
                CityProjectPatterns.AGAIN, CityProjectPatterns.TIME, CityProjectPatterns.SOON, CityProjectPatterns.HEADER,
                CityProjectPatterns.COST, CityProjectPatterns.BITS);
        RecordingGuide guide = new RecordingGuide(projects, List.of());
        List<String> ticked = new ArrayList<>();
        var marker = slot(4, "Project", "City Project");
        assertFalse(guide.accept(new Facts.MenuContents(1, List.of(slot(4, "Project"), slot(11, "Contribute this component!"))),
                item -> ticked.add(item.key().value())), "not a project without its marker");
        var page = new Facts.MenuContents(1, List.of(marker, slot(10, "Coal", "Cost: 5,000 Bits"), slot(11, "Contribute this component!",
                "Donation Cost:", "8x Enchanted Pork", "", "10x Glacite Jewel", "Click to contribute!")));
        assertTrue(guide.accept(page, item -> ticked.add(item.key().value())));
        assertEquals(List.of("fame.projects.project", "fame.projects.open", "fame.projects.ready", "fame.projects.cost_header",
                "fame.projects.material"), ticked, "a cost counts only on an open part");
        assertFalse(guide.accept(page, item -> ticked.add(item.key().value())));
        ticked.clear();
        assertTrue(guide.accept(new Facts.MenuContents(1, List.of(marker, slot(10, "Coal", "Contribute again: Soon!"),
                slot(12, "Contribute this component!", "Cost: 5,000 Bits", "Contribute again: 1d 3h"),
                slot(13, "Done", "Project is released!"))), item -> ticked.add(item.key().value())));
        assertEquals(List.of("fame.projects.contribute", "fame.projects.soon", "fame.projects.bits", "fame.projects.time",
                "fame.projects.completed"), ticked);
        assertTrue(guide.remaining().isEmpty());
    }

    private static SlotItem slot(int index, String name, String... lore) {
        return new SlotItem(index, "minecraft:coal", null, 1, text(name), List.of(lore).stream().map(RecordingGuideTest::text).toList());
    }
}
