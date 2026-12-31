package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The Pet card (everyday) says the name of the equipped pet, the item in the Pets menu says its type (items). Both have
 * to mean the same pet, also for the T-Rex and the Iron Golem, whose types are TYRANNOSAURUS and GOLEM.
 */
class PetNamesTest {
    private Instant now = Instant.parse("2026-12-14T12:00:00Z");

    @Test
    void theEquippedPetIsTheItemInTheMenu(@TempDir Path folder) {
        var modules = Stream.of(new io.github.maltenn.skyblockultimate.features.everyday.GeneratedModule().modules(),
                new io.github.maltenn.skyblockultimate.features.items.GeneratedModule().modules())
                .flatMap(List::stream).toArray(ModuleDescriptor[]::new);
        var game = ReplayHarness.withServices(folder, () -> now, modules);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        for (var pet : List.of(List.of("Blue Whale", "BLUE_WHALE"), List.of("T-Rex", "TYRANNOSAURUS"),
                List.of("Iron Golem", "GOLEM"))) {
            for (int xp = 0; xp <= 300; xp += 100) {
                tab(game, pet.getFirst(), xp);
                now = now.plusSeconds(30);
                game.ticks(20);
            }
            var values = game.session().values();
            assertEquals(pet.getFirst(), values.get(ValueKey.of("pet.name", String.class)).orElseThrow());
            assertTrue(values.get(ValueKey.of("pet.xp_per_hour", Long.class)).orElse(0L) > 0, pet.getFirst());
            var lines = game.services().tooltips().lines(item(pet.getLast())).stream().map(TooltipLine::text).toList();
            assertTrue(lines.stream().anyMatch(line -> line.startsWith("Next level: ") && line.endsWith(" XP/h")),
                    pet.getFirst() + " " + lines);
        }
        assertEquals(List.of(), game.errors());
    }

    private static void tab(ReplayHarness game, String pet, int xp) {
        String label = " [Lvl 1] ";
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"), GameText.of("Pet:"),
                new GameText(label + pet, label + "§6" + pet), GameText.of(" " + xp + "/660 XP"))));
    }

    private static SkyblockItem item(String type) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"PET\",\"petInfo\":{\"type\":\"" + type
                + "\",\"tier\":\"LEGENDARY\",\"exp\":300}}"), "[Lvl 1] Pet", List.of("LEGENDARY PET"), 1).orElseThrow();
    }
}
