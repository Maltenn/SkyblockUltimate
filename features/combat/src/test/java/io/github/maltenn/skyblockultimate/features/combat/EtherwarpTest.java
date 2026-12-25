package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EtherwarpTest {
    private ReplayHarness game;
    private ValuePublisher<SkyblockItem> held;
    private boolean sneak;
    private int reads, range;
    private EtherwarpHit.Outcome outcome = EtherwarpHit.Outcome.LANDS;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().value().equals("combat.etherwarp")).toList()));
        held = game.session().values().publish(SkyblockValues.HELD_ITEM);
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return true; }
            public Optional<EtherwarpHit> etherwarp(int reach) {
                reads++;
                range = reach;
                var box = Box.block(2, 3, 4);
                return Optional.of(switch (outcome) {
                    case TOO_FAR, UNKNOWN -> new EtherwarpHit(outcome, sneak, null, null, null, 0);
                    default -> new EtherwarpHit(outcome, sneak, box.min(), box, box.min(), 12.5);
                });
            }
        });
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", "Hub"));
    }

    private void equip(Map<String, Object> data, String... lore) {
        held.set(ItemReader.read(data, "Test", List.of(lore), 1).orElseThrow());
        game.ticks(2);
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }
    private String state() { return game.session().values().get(Etherwarp.STATE).orElse(""); }

    @Test
    void requiresMergedAspectAndSneakAndStopsOnSwap() {
        equip(Map.of("id", "ASPECT_OF_THE_VOID"));
        equip(Map.of("id", "OTHER", "ethermerge", 1));
        assertEquals(0, reads);
        equip(Map.of("id", "ASPECT_OF_THE_VOID", "ethermerge", 1));
        assertEquals("", state());
        sneak = true;
        game.ticks(1);
        assertEquals("Ready", state());
        assertEquals(57, range);
        assertEquals(12.5, game.session().values().get(Etherwarp.METRES).orElseThrow());
        assertEquals(Tone.ACCENT, game.services().worldShapes().tagged().getFirst().target());
        int before = reads;
        equip(Map.of("id", "ASPECT_OF_THE_END", "ethermerge", 0));
        assertEquals(before, reads);
        assertTrue(shapes().isEmpty());
        assertTrue(game.session().values().get(Etherwarp.METRES).isEmpty());
    }

    @Test
    void conduitAndTuning() {
        for (int i = -1; i <= 5; i++) {
            equip(Map.of("id", "ETHERWARP_CONDUIT", "tuned_transmission", i));
            assertEquals(57 + Math.clamp(i, 0, 4), range);
            assertEquals("Ready", state());
        }
        equip(Map.of("id", "ETHERWARP_CONDUIT", "tuned_transmission", "damaged"));
        assertEquals(57, range);
    }

    @Test
    void onlyEtherCostCountsAndWarpRefreshes() {
        sneak = true;
        var data = Map.<String, Object>of("id", "ASPECT_OF_THE_END", "ethermerge", 1);
        game.accept(new Facts.Chat(GameText.of("100/100\uE010     100/1,500\uE003"), true));
        equip(data, "Ability: Instant Transmission  RIGHT CLICK", "Mana Cost: 1,200");
        assertEquals("Ready", state());
        equip(data, "Ability: Instant Transmission  RIGHT CLICK", "Mana Cost: 45",
                "Ability: Ether Transmission  SNEAK RIGHT CLICK", "Mana Cost: 1,200\uE003");
        assertEquals("Mana", state());
        assertEquals(Tone.WARNING, game.services().worldShapes().tagged().getFirst().target());
        assertEquals("Not enough mana", ((Shape.Label) shapes().getLast()).text());
        game.accept(new Facts.Chat(GameText.of("100/100\uE010     1,200/1,500\uE003"), true));
        game.ticks(1);
        assertEquals("Ready", state());
        outcome = EtherwarpHit.Outcome.UNKNOWN;
        game.warp("mini2", "hub", "Apple", "abc");
        game.ticks(2);
        assertTrue(shapes().isEmpty());
        assertEquals("", state());
        outcome = EtherwarpHit.Outcome.LANDS;
        equip(Map.of("id", "ETHERWARP_CONDUIT"));
        assertEquals("Ready", state());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void noRoomAndNoTarget() {
        outcome = EtherwarpHit.Outcome.NO_ROOM;
        equip(Map.of("id", "ETHERWARP_CONDUIT"));
        assertEquals("No room", state());
        game.kernel().settings().set(Etherwarp.DISTANCE, true);
        game.ticks(1);
        assertTrue(((Shape.Label) shapes().getLast()).showDistance());
        game.kernel().settings().set(Etherwarp.LABEL, false);
        game.ticks(1);
        assertEquals(1, shapes().size());
        assertFalse(((Shape.Outline) shapes().getFirst()).throughWalls());
        game.kernel().settings().set(Etherwarp.FAILS, false);
        game.ticks(1);
        assertTrue(shapes().isEmpty());
        outcome = EtherwarpHit.Outcome.TOO_FAR;
        game.ticks(1);
        assertEquals("Too far", state());
        assertTrue(shapes().isEmpty());
        assertTrue(game.session().values().get(Etherwarp.METRES).isEmpty());
    }

    @Test
    void theShortJumpLeavesNothingBehindAndHasItsOwnColour() {
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return true; }
            public Optional<Vec3> landing(int range) { return Optional.of(new Vec3(5, 63, 5)); }
            public Optional<EtherwarpHit> etherwarp(int reach) {
                var box = Box.block(2, 3, 4);
                return Optional.of(outcome == EtherwarpHit.Outcome.UNKNOWN
                        ? new EtherwarpHit(outcome, sneak, null, null, null, 0)
                        : new EtherwarpHit(outcome, sneak, box.min(), box, box.min(), 12.5));
            }
        });
        game.kernel().settings().set(Etherwarp.SHORT, true);
        equip(Map.of("id", "ASPECT_OF_THE_VOID", "ethermerge", 1));
        assertEquals(1, shapes().size());
        sneak = true;
        outcome = EtherwarpHit.Outcome.UNKNOWN;
        game.ticks(1);
        assertEquals(List.of(), shapes(), "sneaking aims an Etherwarp, so the short jump's block is wrong");
        outcome = EtherwarpHit.Outcome.NO_ROOM;
        game.ticks(1);
        assertEquals(Tone.WARNING, game.services().worldShapes().tagged().getFirst().target());
        sneak = false;
        game.ticks(1);
        assertEquals(1, shapes().size());
        assertNull(game.services().worldShapes().tagged().getFirst().target());
    }

    @Test
    void shortJumpShowsItsBlockOnlyWhenAsked() {
        int[] asked = {0};
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return true; }
            public Optional<Vec3> landing(int range) {
                asked[0] = range;
                return Optional.of(new Vec3(5, 63, 5));
            }
        });
        equip(Map.of("id", "ASPECT_OF_THE_END", "tuned_transmission", 3));
        assertEquals(0, asked[0]);
        game.kernel().settings().set(Etherwarp.SHORT, true);
        game.ticks(2);
        assertEquals(11, asked[0]);
        assertEquals(1, shapes().size());
        assertEquals("", state());
        asked[0] = 0;
        equip(Map.of("id", "HYPERION"));
        equip(Map.of("id", "HYPERION", "ability_scroll", List.of("SHADOW_WARP_SCROLL")));
        assertEquals(0, asked[0], "without all three scrolls it does not teleport");
        assertTrue(shapes().isEmpty());
        equip(Map.of("id", "HYPERION", "ability_scroll",
                List.of("IMPLOSION_SCROLL", "SHADOW_WARP_SCROLL", "WITHER_SHIELD_SCROLL")));
        assertEquals(10, asked[0]);
        asked[0] = 0;
        equip(Map.of("id", "VALKYRIE", "ability_scroll", List.of("ULTIMATE_WITHER_SCROLL")));
        assertEquals(10, asked[0]);
        equip(Map.of("id", "DIRT"));
        assertTrue(shapes().isEmpty());
    }
}
