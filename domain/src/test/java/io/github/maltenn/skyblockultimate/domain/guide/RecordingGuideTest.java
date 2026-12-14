package io.github.maltenn.skyblockultimate.domain.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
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
        MenuTypes.register(catalog);
        SidebarPatterns.register(catalog);
    }

    @Test
    void listsEveryPatternNotYetVerifiedWithAHint() {
        RecordingGuide guide = new RecordingGuide(catalog, List.of());
        long unverified = catalog.entries().stream().filter(e -> e.confidence() != Confidence.VERIFIED).count();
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

    private static RecordingGuide.Item item(RecordingGuide guide, String key) {
        return guide.items().stream().filter(i -> i.key().value().equals(key)).findFirst().orElseThrow();
    }

    private static GameText text(String plain) {
        return new GameText(plain, plain);
    }
}
