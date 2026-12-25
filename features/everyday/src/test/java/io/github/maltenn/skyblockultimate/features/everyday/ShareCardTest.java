package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.core.command.PromptClicks;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Channel;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Offer;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.command.ShareRegistry.Press;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShareCardTest {
    private long now = 1_000;

    @Test
    void showsTheExactLineAndTellsRules(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = module.features().stream().filter(f -> f.id().equals(Id.of("everyday.share"))).toList();
        var game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), only));
        var values = game.kernel().services().get(Values.class);
        var fired = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("share.sent"), fired::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", "Hub"));
        var offers = game.kernel().services().get(ShareOffers.class).open(Id.of("test.mob"), sent -> {});
        var card = game.hud().widget(Id.of("everyday.share"));
        offers.set(new Offer("a", "Vanquisher", Channel.PARTY, "x: 1, y: 2, z: 3 | Vanquisher", 60_000, true));
        assertEquals(Element.EMPTY, card.content().apply(values));
        game.services().shareOffers().setKey("G");
        String shown = card.content().apply(values).toString();
        for (String part : List.of("Share to party", "G", "x: 1, y: 2, z: 3 | Vanquisher"))
            assertTrue(shown.contains(part), shown);
        assertTrue(card.happening().test(values));
        assertEquals("Vanquisher", values.get(ShareCard.LABEL).orElseThrow());
        assertEquals("party", values.get(ShareCard.CHANNEL).orElseThrow());
        // Official news that you are alone hides a party line.
        game.accept(new Facts.PartyInfo(false, List.of()));
        assertFalse(card.happening().test(values));
        assertTrue(values.get(ShareCard.LABEL).isEmpty());
        game.accept(new Facts.PartyInfo(true, List.of()));
        now += 1_000;
        var sent = new ArrayList<String>();
        assertEquals(Press.SENT, game.services().shareOffers().press(true, sent::add));
        assertEquals(List.of("pc x: 1, y: 2, z: 3 | Vanquisher"), sent);
        assertEquals(List.of(Map.of("owner", "test.mob", "label", "Vanquisher", "channel", "party")), fired);
        offers.set(new Offer("b", "Vanquisher", Channel.PARTY, "again", 60_000, true));
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "hub", "Hub"));
        assertFalse(card.happening().test(values));
        assertNotEquals(Element.EMPTY, card.content().apply(card.previewReader()));
        game.kernel().settings().set(Setting.toggle("everyday.share.enabled", true), false);
        game.kernel().features().refresh();
        assertFalse(game.hud().widgets().contains(Id.of("everyday.share")));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    /** A warp is a new connection and posts no ServerChanged: what was offered or asked there must still end. */
    @Test
    void aWarpEndsOffersAndQuestionsOfTheOldServer(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1A", "hub", "Apple", "id-1");
        var share = game.services().shareOffers();
        var prompts = game.services().promptKeys();
        share.setKey("G");
        var offers = share.open(Id.of("test.mob"), sent -> {});
        offers.set(new Offer("here", "Vanquisher", Channel.ALL, "x: 1, y: 2, z: 3", 60_000, true));
        offers = share.open(Id.of("test.catch"), sent -> {});
        offers.set(new Offer("catch", "Catch", Channel.ALL, "Thunder", 60_000, false));
        share.open(Id.of("test.new"), sent -> {}).set(new Offer("new", "Spot", Channel.ALL, "x: 4, y: 5, z: 6", 60_000, true));
        assertEquals("Spot", share.next().orElseThrow().label());
        String line = "Hunt? [YES] - [NO]";
        var question = new PromptKeys.Question(line, "YES", "NO", false, 30_000);
        prompts.received(line, List.of(new PromptClicks.Choice("YES", "/chatprompt a YES"),
                new PromptClicks.Choice("NO", "/chatprompt a NO")));
        var asker = prompts.open(Id.of("test.prompt"), answer -> {});
        asker.ask(question);
        assertTrue(prompts.asking().isPresent());

        game.warp("mini2A", "hub", "Apple", "id-1");
        assertEquals("Catch", share.next().orElseThrow().label(), "only what is not about the place stays");
        assertTrue(prompts.asking().isEmpty());
        asker.ask(question);
        assertTrue(prompts.asking().isEmpty(), "the old server's command is gone too");
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void longLinesWrapAndLoseNothing() {
        assertEquals(List.of("short"), ShareCard.lines("short"));
        String text = "Double Hook Thunder (legendary) at Fishing Outpost | x: -123, y: 64, z: -456";
        var lines = ShareCard.lines(text);
        assertEquals(2, lines.size());
        assertEquals(text, String.join(" ", lines));
        assertTrue(lines.stream().allMatch(l -> l.length() <= ShareCard.LINE));
        assertEquals("x".repeat(100), String.join("", ShareCard.lines("x".repeat(100))));
    }
}
