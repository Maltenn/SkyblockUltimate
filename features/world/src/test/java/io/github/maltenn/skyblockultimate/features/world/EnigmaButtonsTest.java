package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.features.world.SoulCatalog.Pos;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnigmaButtonsTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private static final ButtonSpots.Spot CAKE = ButtonSpots.ALL.get(11), CHEF = ButtonSpots.ALL.get(5);
    private ReplayHarness game;
    private Values values;
    private long now = 1000;
    private Vec3 feet = CAKE.feet();

    @BeforeEach
    void boot(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.warp("mini1A", "rift", "Apple", PROFILE);
        game.ticks(20);
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void click(Pos b) { game.kernel().events().post(new BlockUsed("minecraft:oak_button", new Vec3(b.x(), b.y(), b.z()), now)); }
    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }
    private long marked(ButtonSpots.Spot spot) {
        return shapes().stream().filter(s -> s instanceof Shape.Outline o && spot.buttons().stream()
                .anyMatch(b -> o.box().min().equals(new Vec3(b.x(), b.y(), b.z())))).count();
    }
    private String card() { return game.hud().widget(Id.of("world.enigma_souls")).content().apply(values).toString(); }

    private void page(String name, String lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Dreadfarm ➜ Enigma Souls"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(1, "minecraft:player_head", null, 1, GameText.of(name),
                List.of(GameText.of(lore))))));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test
    void quietUntilTheFirstButtonThenTicksWhatTheGameCounts() {
        assertEquals(List.of(), shapes());
        click(CAKE.buttons().getFirst());
        game.ticks(20);
        assertEquals(List.of(), shapes(), "a press the game says nothing to");
        now += 10_000;
        click(CAKE.buttons().getFirst());
        chat("You have hit 1/56 of the wooden buttons!");
        assertEquals(3, marked(CAKE));
        assertEquals(1L, values.get(EnigmaSouls.BUTTONS_HIT).orElseThrow());
        assertEquals(3L, values.get(EnigmaSouls.BUTTONS_HERE).orElseThrow());
        assertTrue(card().contains("1/56"), card());
        for (int i = 1; i < 4; i++) {
            click(CAKE.buttons().get(i));
            chat("You have hit " + (i + 1) + "/56 of the wooden buttons!");
        }
        assertEquals(0, marked(CAKE));
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("4 buttons")), shapes().toString());
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Line), "a way to the next place");
        // The count of the session stays over a warp, and the game says when it does not.
        game.warp("mini2B", "rift", "Apple", PROFILE);
        assertEquals(0, marked(CAKE));
        click(CAKE.buttons().get(2));
        chat("You have hit 1/56 of the wooden buttons!");
        assertEquals(3, marked(CAKE));
        now += EnigmaSouls.PRESSING;
        game.ticks(40);
        assertEquals(0, marked(CAKE), "nobody goes on");
        assertTrue(values.get(EnigmaSouls.BUTTONS_HIT).isEmpty());
        game.ticks(100);
        assertEquals(0, marked(CAKE), "and it stays quiet");
        click(CAKE.buttons().get(3));
        chat("You have hit 2/56 of the wooden buttons!");
        assertEquals(2, marked(CAKE));
    }

    @Test
    void theLastButtonLeadsToTheSoulAndAFindEndsIt() {
        chat("You have hit 55/56 of the wooden buttons!");
        assertTrue(card().contains("55 hit before"), card());
        chat("You've hit all 56 wooden buttons!");
        assertEquals("Buttons Soul", values.get(EnigmaSouls.NEAREST).orElseThrow());
        assertEquals(0, marked(CAKE));
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Beam b && b.base().equals(new Pos(-74, 65, -119).center())));
        feet = new Vec3(-73.5, 65, -117.5);
        chat("SOUL! You unlocked an Enigma Soul!");
        game.ticks(20);
        assertTrue(values.get(EnigmaSouls.BUTTONS_HIT).isEmpty());
        chat("You have hit 1/56 of the wooden buttons!");
        assertTrue(values.get(EnigmaSouls.BUTTONS_HIT).isEmpty(), "this profile has the soul");
    }

    @Test
    void theGuideLeadsToTheButtonsFirst() {
        feet = new Vec3(-44.5, 122, 69.5);
        page("Enigma: Buttons", "✖ Not completed yet!");
        game.ticks(20);
        assertEquals("Buttons Soul", values.get(EnigmaSouls.NEAREST).orElseThrow());
        assertTrue(values.get(EnigmaSouls.BUTTONS_HIT).isEmpty(), "far away it is a soul like any other");
        feet = CHEF.feet();
        game.ticks(20);
        assertEquals(4, marked(CHEF));
        now += EnigmaSouls.PRESSING;
        game.ticks(40);
        assertEquals(0, marked(CHEF), "ten minutes without a button");
        feet = new Vec3(-44.5, 122, 69.5);
        game.ticks(20);
        feet = CHEF.feet();
        game.ticks(40);
        assertEquals(4, marked(CHEF), "back again");
        game.kernel().settings().set(EnigmaSouls.BUTTONS, false);
        assertEquals(0, marked(CHEF));
        game.kernel().settings().set(EnigmaSouls.BUTTONS, true);
        page("✔ Enigma: Buttons", "Completed!");
        game.ticks(20);
        assertEquals(0, marked(CHEF));
    }

    @Test
    void aShotTicksTheButtonItPressed() {
        chat("You have hit 1/56 of the wooden buttons!");
        assertEquals(4, marked(CAKE));
        var gun = new SkyblockItem("BERBERIS_BLOWGUN", Optional.empty(), "Berberis Blowgun", List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        game.kernel().events().post(new ItemUsed(gun, feet.add(0, 1.6, 0), new Vec3(-1, 0, 0), now));
        var b = CAKE.buttons().get(1);
        now += 400;
        chat("You have hit 2/56 of the wooden buttons!");
        assertEquals(4, marked(CAKE));
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(new SeenEntity(0, SeenEntity.BLOCK,
                "minecraft:oak_button", b.x(), b.y(), b.z(), 0, 0, null, null, null, 1.0))));
        assertEquals(3, marked(CAKE));
    }
}
