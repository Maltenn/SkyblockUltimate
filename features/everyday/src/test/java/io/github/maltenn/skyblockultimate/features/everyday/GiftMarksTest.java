package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.PlayerTag;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GiftMarksTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private static final String BANANA = "00000000-0000-0000-0000-000000000002";
    private static final String RED = "color:FF5555", GREEN = "color:55FF55", GOLD = "color:FFAA00";

    @TempDir Path folder;
    private ReplayHarness game;
    private ValuePublisher<SkyblockItem> hand;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new GeneratedModule().modules().stream()
                .map(m -> new ModuleDescriptor(m.id(), m.dependsOn(), m.features().stream()
                        .filter(f -> f.id().equals(Id.of("everyday.gifts"))).toList()))
                .toArray(ModuleDescriptor[]::new));
        hand = game.session().values().publish(SkyblockValues.HELD_ITEM);
        game.warp("mini1", "hub", "Apple", APPLE);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void hold(String id) {
        hand.set(ItemReader.read(Map.of("id", id), id, List.of(), 10).orElseThrow());
    }

    private void give(String player) {
        game.accept(new Facts.Chat(GameText.of("+1 Unique Gift given! To " + player + "!"), false));
    }

    private String plate(String name, String plain) {
        return game.services().nameTagText().editPlayer(new PlayerTag(1, name, new UUID(1, 2).toString(), plain,
                List.of(new Span(plain, 0x55FFFF, false)))).map(Object::toString).orElse("");
    }

    private boolean ticked(String name) {
        return plate(name, name).contains("✓");
    }

    private boolean starred(String name, String plain) {
        return plate(name, plain).contains("✦");
    }

    /** One read of one player with these tags overhead. */
    private void see(int times, String name, String... textAndColour) {
        var seen = new ArrayList<SeenEntity>();
        String uuid = "00000000-0000-4000-8000-00000000000a";
        seen.add(new SeenEntity(5, SeenEntity.PLAYER, null, 3, 64, 0, .6, 1.8));
        seen.add(new SeenEntity(5, SeenEntity.BODY, "minecraft:player", 3, 64, 0, .6, 1.8, "real", 100L));
        seen.add(new SeenEntity(5, SeenEntity.PLAYER_PROFILE, name, 3, 64, 0, .6, 1.8, uuid, null));
        for (int i = 0; i < textAndColour.length; i += 2) {
            seen.add(new SeenEntity(50 + i, SeenEntity.NAME_TAG, textAndColour[i], 3, 66.5 + i * .3, 0, 0, 0,
                    textAndColour[i + 1], null));
        }
        for (int i = 0; i < times; i++) game.accept(new Facts.Entities("Me", 0, 64, 0, seen));
    }

    @Test
    void ticksGiftedPlayersOnlyWhileAGiftIsHeld() {
        give("[MVP+] Pear_Tester");
        assertFalse(ticked("Pear_Tester"));
        hold("WHITE_GIFT");
        assertTrue(ticked("Pear_Tester"));
        assertFalse(ticked("Alex"));
        give("Alex");
        assertTrue(ticked("Alex"));
        hold("HYPERION");
        assertFalse(ticked("Pear_Tester"));
        hold("RED_GIFT");
        game.kernel().settings().set(Gifts.PLAYERS, "off");
        assertFalse(ticked("Pear_Tester"));
    }

    @Test
    void namesStayWithTheProfileAcrossWarps() {
        give("Pear_Tester");
        game.warp("mini2", "hub", "Apple", APPLE);
        hold("WHITE_GIFT");
        assertTrue(ticked("Pear_Tester"));
        game.warp("mini3", "hub", "Banana", BANANA);
        hold("WHITE_GIFT");
        assertFalse(ticked("Pear_Tester"));
        game.warp("mini4", "hub", "Apple", APPLE);
        hold("WHITE_GIFT");
        assertTrue(ticked("Pear_Tester"));
    }

    @Test
    void theSignOverAPlayerCorrectsTheList() {
        see(5, "Alex", "ꤥ", RED);
        hold("WHITE_GIFT");
        assertFalse(ticked("Alex"), "nothing is read without a gift in the hand");
        see(2, "Alex", "ꤥ", RED);
        assertFalse(ticked("Alex"));
        see(1, "Alex", "ꤥ", RED);
        assertTrue(ticked("Alex"));
        see(3, "Alex", "ꤥ", GREEN);
        assertFalse(ticked("Alex"));
    }

    @Test
    void aGreenSignDoesNotUndoAGiftJustGiven() {
        hold("WHITE_GIFT");
        give("Alex");
        see(4, "Alex", "ꤥ", GREEN);
        assertTrue(ticked("Alex"));
        // After a warp the sign may correct the saved list again, as for a gift from last year.
        game.warp("mini2", "hub", "Apple", APPLE);
        hold("WHITE_GIFT");
        assertTrue(ticked("Alex"));
        see(3, "Alex", "ꤥ", GREEN);
        assertFalse(ticked("Alex"));
    }

    @Test
    void otherSignsSayNothing() {
        hold("WHITE_GIFT");
        see(4, "Alex", "ꤥ", GOLD);
        see(4, "Alex", "ꤥ", RED, "Some label", RED);
        see(4, "Alex", "Some label", RED);
        assertFalse(ticked("Alex"));
    }

    @Test
    void starsTheOthersWhenAsked() {
        give("Pear_Tester");
        game.kernel().settings().set(Gifts.PLAYERS, "new");
        hold("GREEN_GIFT");
        assertFalse(starred("Pear_Tester", "Pear_Tester"));
        assertTrue(starred("Alex", "[12] Alex"));
        assertFalse(starred("Alex", "[12] Alex ♲"));
        assertFalse(starred("Alex", "[12] Alex Ⓑ"));
        game.kernel().settings().set(Gifts.PLAYERS, "done");
        assertFalse(starred("Alex", "[12] Alex"));
    }
}
