package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.FruitBowlPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.PlayerTag;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FruitBowlTest {
    private static final String APPLE = "11111111-1111-4111-8111-111111111111";
    private static final String BANANA = "22222222-2222-4222-8222-222222222222";
    private static final String DUPLICATE = "You already found this profile name in your bowl!";
    private static final String DONE = "FRUITALICIOUS! You completed your fruit bowl!";

    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> hand;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new GeneratedModule().modules().stream()
                .map(m -> new ModuleDescriptor(m.id(), m.dependsOn(), m.features().stream()
                        .filter(f -> f.id().equals(Id.of("everyday.fruit_bowl"))).toList()))
                .toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        hand = values.publish(SkyblockValues.HELD_ITEM);
        game.warp("mini1", "hub", "Apple", APPLE);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private static SkyblockItem item(String id, String... lore) {
        return new SkyblockItem(id, Optional.empty(), "Fruit Bowl", List.of(lore), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private void bowl(String... names) {
        var lore = new java.util.ArrayList<>(List.of("Click players to learn their profile name.", "", "Names missing:"));
        lore.addAll(List.of(names));
        lore.add("");
        hand.set(item("FRUIT_BOWL", lore.toArray(String[]::new)));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void ask(String player, String name) {
        chat("FRUIT BOWL! " + player + "'s profile name is " + name + "!");
    }

    private boolean marked(String name) {
        return game.services().nameTagText().editPlayer(new PlayerTag(1, name, new UUID(1, 2).toString(), name,
                List.of(new Span(name, 0x55FFFF, false)))).isPresent();
    }

    private List<String> names() {
        return values.get(FruitBowl.CARD).map(FruitBowl.Card::names).orElse(List.of());
    }

    @Test
    void cardOnlyWhileABowlWithMissingNamesIsHeld() {
        assertEquals(Element.EMPTY, FruitBowl.content(values));
        bowl("Lime, Mango,", "Papaya");
        assertEquals(3L, values.get(FruitBowl.LEFT).orElseThrow());
        assertEquals(List.of("Lime", "Mango", "Papaya"), names());
        assertNotEquals(Element.EMPTY, FruitBowl.content(values));
        hand.set(item("HYPERION", "Names missing:", "Lime"));
        assertTrue(values.get(FruitBowl.LEFT).isEmpty());
        assertEquals(Element.EMPTY, FruitBowl.content(values));
        bowl("Lime");
        assertEquals(1L, values.get(FruitBowl.LEFT).orElseThrow());
        hand.set(item("FRUIT_BOWL", "Something new"));
        assertEquals(Element.EMPTY, FruitBowl.content(values));
        bowl("Lime");
        hand.clear();
        assertEquals(Element.EMPTY, FruitBowl.content(values));
        assertEquals(List.of(), game.said());
    }

    @Test
    void foundAndDuplicateInEitherOrder() {
        bowl("Grapes, Lime, Mango");
        ask("[MVP+] L1nker01", "Grapes");
        assertFalse(marked("L1nker01"));
        chat("Grapes has been added to the fruit bowl!");
        assertEquals(List.of("Lime", "Mango"), names());
        assertTrue(marked("L1nker01"));
        chat("Lime has been added to the fruit bowl!");
        ask("Alex", "Lime");
        assertEquals(List.of("Mango"), names());
        assertTrue(marked("Alex"));
        ask("Steve", "Grapes");
        chat(DUPLICATE);
        assertTrue(marked("Steve"));
        chat(DUPLICATE);
        ask("[VIP] Jess", "Mango");
        chat(DUPLICATE);
        assertEquals(List.of(), names());
        assertFalse(marked("Stranger"));
        assertEquals(List.of(), game.said());
        assertEquals(List.of(), game.alerts());
    }

    @Test
    void marksKeepTheNamePlateAndLeaveWithTheBowl() {
        bowl("Lime");
        assertTrue(game.services().nameTagText().playersEmpty());
        ask("Alex", "Kiwi");
        var edit = game.services().nameTagText().editPlayer(new PlayerTag(1, "Alex", new UUID(1, 2).toString(),
                "[MVP] Alex", List.of(new Span("[MVP] Alex", 0x55FFFF, true)))).orElseThrow();
        assertEquals(new Span("[MVP] Alex", 0x55FFFF, true), edit.spans().getFirst());
        assertEquals(" ✓", edit.spans().getLast().text());
        var full = new PlayerTag(1, "Alex", new UUID(1, 2).toString(), "x".repeat(63), List.of(new Span("x".repeat(63), 0, false)));
        assertTrue(game.services().nameTagText().editPlayer(full).isEmpty());
        var parts = new PlayerTag(1, "Alex", new UUID(1, 2).toString(), "x".repeat(16), Collections.nCopies(16, new Span("x", 0, false)));
        assertTrue(game.services().nameTagText().editPlayer(parts).isEmpty());
        game.kernel().settings().set(FruitBowl.MARK, false);
        assertTrue(game.services().nameTagText().playersEmpty());
        game.kernel().settings().set(FruitBowl.MARK, true);
        assertTrue(marked("Alex"));
        hand.clear();
        assertTrue(game.services().nameTagText().playersEmpty());
        bowl("Kiwi, Lime");
        assertFalse(marked("Alex"), "a new bowl needs this name again");
        game.kernel().settings().set(Setting.toggle("everyday.fruit_bowl.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(game.services().nameTagText().playersEmpty());
        assertTrue(values.get(FruitBowl.LEFT).isEmpty());
    }

    @Test
    void completeIsOneLineOnce() {
        bowl("Grapes");
        ask("Alex", "Grapes");
        chat("Grapes has been added to the fruit bowl!");
        chat(DONE);
        chat(DONE);
        hand.set(item("FRUIT_BOWL", "All names found."));
        assertEquals(1, game.said().size());
        assertTrue(game.said().getFirst().endsWith("Fruit Bowl complete"), game.said().toString());
        assertEquals(Element.EMPTY, FruitBowl.content(values));
        assertFalse(marked("Alex"));
        game.warp("mini2", "hub", "Apple", APPLE);
        chat(DONE);
        assertEquals(1, game.said().size());
        bowl("Kiwi");
        chat(DONE);
        assertEquals(2, game.said().size());
    }

    @Test
    void aNewBowlReadBeforeTheProfileIsKnownIsNewsAgain() {
        bowl("Grapes");
        chat(DONE);
        assertEquals(1, game.said().size());
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        bowl("Kiwi");
        ask("Steve", "Lime");
        assertTrue(marked("Steve"));
        chat("You are playing on profile: Apple");
        chat("Profile ID: " + APPLE);
        assertTrue(marked("Steve"));
        chat(DONE);
        assertEquals(2, game.said().size());
    }

    @Test
    void askedPlayersSurviveWarpsRestartsAndStayWithTheirProfile() {
        bowl("Lime, Mango");
        ask("Alex", "Kiwi");
        chat(DUPLICATE);
        game.warp("mini2", "dynamic", "Apple", APPLE);
        assertEquals(List.of("Lime", "Mango"), names());
        assertTrue(marked("Alex"));
        game.warp("mini3", "hub", "Banana", BANANA);
        assertFalse(marked("Alex"));
        ask("Steve", "Kiwi");
        assertTrue(marked("Steve"));
        game.warp("mini4", "hub", "Apple", APPLE);
        assertTrue(marked("Alex"));
        assertFalse(marked("Steve"));
        game.services().flush();
        healthy();
        start();
        bowl("Lime");
        assertTrue(marked("Alex"));
        assertFalse(marked("Steve"));
        assertEquals(List.of(), game.said());
    }

    @Test
    void aDamagedSaveStartsFresh() {
        bowl("Lime");
        ask("Alex", "Kiwi");
        game.services().trackers().damageLabels();
        game.warp("mini2", "hub", "Apple", APPLE);
        assertFalse(marked("Alex"));
        ask("Steve", "Kiwi");
        assertTrue(marked("Steve"));
    }

    @Test
    void playersCannotFakeAnAnswer() {
        bowl("Lime");
        chat("[MVP+] Alex: FRUIT BOWL! Steve's profile name is Lime!");
        chat("Party > Alex: Lime has been added to the fruit bowl!");
        chat("Alex: " + DONE);
        assertEquals(List.of("Lime"), names());
        assertFalse(marked("Steve"));
        assertEquals(List.of(), game.said());
        var match = FruitBowlPatterns.ASKED.compiled().matcher("FRUIT BOWL! James' profile name is Kiwi!");
        assertTrue(match.matches());
        assertEquals("James", match.group("player"));
    }
}
