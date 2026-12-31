package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.features.world.ButtonCatalog.Button;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RiftButtonsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private ValuePublisher<SkyblockItem> hand;
    private long now = 1_000_000;
    private Vec3 feet;
    private final List<Map<String, Object>> hits = new ArrayList<>(), all = new ArrayList<>();

    @BeforeEach
    void start() {
        feet = b(1).stand();
        boot();
    }

    private void boot() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        hand = values.publish(SkyblockValues.HELD_ITEM);
        game.services().triggers().listen(RiftButtons.BUTTON_HIT, hits::add);
        game.services().triggers().listen(RiftButtons.ALL_HIT, all::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        warp("rift", 1);
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private static Button b(int index) { return ButtonCatalog.BUNDLED.get(index - 1); }
    private void warp(String island, int profile) {
        game.warp("mini1A", island, profile == 1 ? "Apple" : "Banana", "00000000-0000-0000-0000-00000000000" + profile);
    }
    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void click(int index) { game.kernel().events().post(new BlockUsed(RiftButtons.BUTTON, b(index).block(), now)); }
    private void hit(int index, int count) {
        click(index);
        now += 100;
        chat("You have hit " + count + "/56 of the wooden buttons!");
    }
    private void pass(int seconds) {
        now += seconds * 1000L;
        game.ticks(20);
    }
    private List<Vec3> marked() {
        return game.services().worldShapes().shapes().stream().filter(s -> s instanceof Shape.Outline o
                && o.argb() == RiftButtons.COLOR).map(s -> ((Shape.Outline) s).box().min()).toList();
    }
    private Optional<String> label() {
        return game.services().worldShapes().shapes().stream().filter(s -> s instanceof Shape.Label l
                && l.argb() == RiftButtons.COLOR).map(s -> ((Shape.Label) s).text()).findFirst();
    }
    private void page(String name, String lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Dreadfarm ➜ Enigma Souls"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(1, "minecraft:player_head", null, 1, GameText.of(name),
                List.of(GameText.of(lore))))));
        game.accept(new Facts.MenuClosed(1));
    }
    private long souls() {
        var at = RiftButtons.SOUL.getFirst().place();
        return game.services().worldShapes().shapes().stream().filter(s -> s instanceof Shape.Beam beam && beam.base().equals(at)).count();
    }
    private RiftButtons.View card() { return values.get(RiftButtons.VIEW).orElseThrow(); }
    private void equip(String id) {
        hand.set(new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
    }

    @Test
    void quietUntilAButtonIsHit() {
        pass(2);
        assertTrue(marked().isEmpty());
        assertTrue(values.get(RiftButtons.VIEW).isEmpty());
        click(1);
        assertTrue(marked().isEmpty());
        chat("You have hit 1/56 of the wooden buttons!");
        assertEquals(List.of(Map.of("index", 1L, "house", "Mirrorverse House", "hit", 1L, "total", 56L)), hits);
        assertFalse(marked().contains(b(1).block()));
        for (int i = 2; i <= 4; i++) assertTrue(marked().contains(b(i).block()));
        assertTrue(game.services().worldShapes().shapes().stream().noneMatch(s -> s instanceof Shape.Outline o
                && o.throughWalls()), "buttons never show through walls");
        assertEquals(1, card().hit());
        assertEquals(55L, values.get(RiftButtons.LEFT).orElseThrow());
        click(2);
        assertFalse(marked().contains(b(2).block()), "a click takes the mark at once");
        assertTrue(game.said().isEmpty(), "" + game.said());
    }

    @Test
    void leadsToTheNextStand() {
        for (int i = 1; i <= 4; i++) hit(i, i);
        assertNotEquals("", card().next());
        game.kernel().settings().set(RiftButtons.MARK, "walls");
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(s -> s instanceof Shape.Outline o
                && o.throughWalls()), "without a name, the next stand has an outline");
        game.kernel().settings().set(RiftButtons.MARK, "both");
        assertTrue(label().orElseThrow().endsWith(" · 4"), label().orElseThrow());
        assertTrue(values.get(RiftButtons.DISTANCE).orElseThrow() > 3);
        feet = b(5).stand();
        pass(1);
        assertTrue(marked().contains(b(5).block()));
    }

    @Test
    void whatWasHitBeforeTurnsUpByClicking() {
        hit(1, 20);
        assertEquals(19, card().unknown());
        click(2);
        pass(4);
        assertEquals(18, card().unknown());
        assertFalse(marked().contains(b(2).block()));
    }

    @Test
    void theLastOneLeadsToTheSoul() {
        hit(1, 55);
        click(2);
        chat("You've hit all 56 wooden buttons!");
        assertEquals(List.of(Map.of("total", 56L)), all);
        assertTrue(marked().isEmpty());
        assertEquals("Buttons Soul", card().next());
        assertEquals(1, game.said().stream().filter(s -> s.contains("All buttons hit")).count());
        chat("SOUL! You unlocked an Enigma Soul!");
        assertFalse(values.get(RiftButtons.VIEW).isEmpty(), "that was another soul");
        feet = RiftButtons.SOUL.getFirst().place();
        chat("SOUL! You unlocked an Enigma Soul!");
        assertTrue(values.get(RiftButtons.VIEW).isEmpty());
        assertTrue(label().isEmpty());
    }

    @Test
    void theWayToTheSoulLeadsToTheButtonsFirst() {
        Vec3 away = new Vec3(-44.5, 122, 69.5);
        feet = away;
        page("Enigma: Buttons", "✖ Not completed yet!");
        pass(2);
        assertEquals("Buttons Soul", values.get(EnigmaSouls.NEAREST).orElseThrow());
        assertTrue(values.get(RiftButtons.VIEW).isEmpty(), "far away it is a soul like any other");
        assertEquals(1, souls());
        feet = b(1).stand();
        pass(2);
        pass(2);
        for (int i = 1; i <= 4; i++) assertTrue(marked().contains(b(i).block()));
        assertEquals(0, card().hit());
        pass(2);
        assertEquals(0, souls(), "it only counts with all buttons hit");
        now += RiftButtons.LASTS;
        game.ticks(60);
        assertTrue(marked().isEmpty(), "ten minutes without a button");
        assertEquals(1, souls());
        feet = away;
        pass(2);
        pass(2);
        feet = b(1).stand();
        pass(2);
        pass(2);
        assertTrue(marked().contains(b(1).block()), "back again");
        page("✔ Enigma: Buttons", "Completed!");
        pass(2);
        assertTrue(marked().isEmpty());
        hit(1, 1);
        assertTrue(marked().isEmpty(), "this profile has the soul");
        assertEquals(1, hits.size());
    }

    @Test
    void theSoulIsMarkedOnce() {
        page("Enigma: Buttons", "✖ Not completed yet!");
        hit(1, 1);
        chat("You've hit all 56 wooden buttons!");
        pass(2);
        pass(2);
        assertEquals("Buttons Soul", card().next());
        assertEquals(1, souls());
        settings.set(RiftButtons.MARKERS, false);
        pass(2);
        assertEquals(1, souls(), "then the soul guide marks it");
    }

    @Test
    void warpsProfilesRestartAndTheEnd() {
        hit(1, 1);
        warp("hub", 1);
        assertTrue(marked().isEmpty());
        warp("rift", 1);
        assertEquals(1, card().hit());
        assertFalse(marked().contains(b(1).block()));
        warp("rift", 2);
        assertTrue(values.get(RiftButtons.VIEW).isEmpty());
        assertTrue(marked().isEmpty());
        warp("rift", 1);
        hit(2, 2);
        game.services().flush();
        clean();
        boot();
        assertTrue(values.get(RiftButtons.VIEW).isEmpty(), "a new session starts quiet");
        hit(3, 3);
        assertEquals(0, card().unknown());
        now += RiftButtons.LASTS;
        game.ticks(20);
        assertTrue(values.get(RiftButtons.VIEW).isEmpty());
        assertTrue(marked().isEmpty());
        assertTrue(values.get(RiftButtons.HIT).isEmpty());
    }

    @Test
    void aShotIsReadFromTheButton() {
        equip(RiftButtons.BLOWGUN);
        chat("You have hit 1/56 of the wooden buttons!");
        assertEquals(1, card().unknown());
        var p = b(3).block();
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(new SeenEntity(0, SeenEntity.BLOCK,
                RiftButtons.BUTTON, p.x(), p.y(), p.z(), 1, 1, null, null, null, 1.0))));
        assertEquals(0, card().unknown());
        assertFalse(marked().contains(p));
        assertTrue(marked().contains(b(2).block()));
    }

    /** Known ground leads from house to house, so a round needs no straight lines. */
    @Test
    void knownWaysLeadThroughAllHouses() {
        int count = 0, ways = 0;
        var been = new ArrayList<String>();
        for (int i = 1; i <= 4; i++) hit(i, ++count);
        while (count < 56) {
            pass(1);
            pass(1);
            var next = card().next();
            var stand = ButtonCatalog.STANDS.stream().filter(this::marksStand)
                    .findFirst().orElseThrow();
            been.add(next);
            if (game.services().worldShapes().shapes().stream().anyMatch(s -> s instanceof Shape.Guide)) ways++;
            feet = stand.place();
            for (var button : stand.buttons()) hit(button.index(), ++count);
        }
        assertEquals(13, been.size());
        assertEquals(13, ways, been.toString());
    }

    private boolean marksStand(ButtonCatalog.Stand stand) {
        return game.services().worldShapes().shapes().stream().anyMatch(s -> s instanceof Shape.Beam b
                && b.argb() == RiftButtons.COLOR && b.base().equals(stand.place()));
    }

    @Test
    void settings() {
        hit(1, 1);
        settings.set(RiftButtons.MARKERS, false);
        assertTrue(marked().isEmpty());
        assertEquals(1, card().hit());
        settings.set(RiftButtons.HUD, false);
        settings.set(RiftButtons.HUD, true);
        settings.set(RiftButtons.ALERT, false);
        chat("You've hit all 56 wooden buttons!");
        assertTrue(game.said().isEmpty(), "" + game.said());
    }
}
