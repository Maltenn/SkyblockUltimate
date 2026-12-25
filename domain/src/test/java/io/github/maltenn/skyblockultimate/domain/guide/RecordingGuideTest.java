package io.github.maltenn.skyblockultimate.domain.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.sidebar.SidebarPatterns;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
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
    void listsEveryPatternNotYetVerifiedWithAHint() {
        RecordingGuide guide = new RecordingGuide(catalog, List.of());
        long unverified = catalog.entries().stream().filter(e -> e.confidence() != Confidence.VERIFIED
                && !e.declared().key().value().equals("sidebar.area")).count();
        assertEquals(unverified, guide.total());
        assertTrue(guide.items().stream().noneMatch(i -> i.key().value().equals("menu.skyblock_menu")),
                "verified patterns are not on the list");
        assertTrue(guide.items().stream().allMatch(i -> !i.hint().isBlank() && !i.area().isBlank()));
        assertEquals("Type /ah (or talk to an Auction Master)", item(guide, "menu.auction_house").hint());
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
}
