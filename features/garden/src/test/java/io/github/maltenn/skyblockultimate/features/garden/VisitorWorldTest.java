package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.VisitorWorld.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class VisitorWorldTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private SkyblockState state;
    private Vec3 feet = new Vec3(0, 75, -20);
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        var garden = new GeneratedModule().modules().iterator().next();
        var features = garden.features().stream()
                .filter(f -> Set.of("garden.visitors", "garden.visitor_world").contains(f.id().value())).toList();
        game = ReplayHarness.withServices(folder, InstantSource.system(),
                new ModuleDescriptor(garden.id(), garden.dependsOn(), features));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        settings.set(OUTLINE, true);
        state = game.kernel().services().get(SkyblockState.class);
        game.services().triggers().listen(Id.of("garden.visitor_rare_found"), events::add);
    }

    @AfterEach
    void safe() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.services().itemGuard().isEmpty());
        assertTrue(game.services().menuButtons().buttons(state.menu()).isEmpty());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void tab(String name) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("          Coop (1)", "Me",
                "", "               Info", "Area: Garden", "Visitors: (1)", " " + name, " Next Visitor: 5m")
                .stream().map(GameText::of).toList()));
    }

    private void move(String... names) {
        List<Facts.SeenEntity> entities = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            entities.add(new Facts.SeenEntity(i * 3 + 1, Facts.SeenEntity.PLAYER, "", i * 5, 75, -20, .6, 1.8));
            entities.add(new Facts.SeenEntity(i * 3 + 2, Facts.SeenEntity.NAME_TAG, names[i], i * 5, 77.3, -20, .5, 1));
            entities.add(new Facts.SeenEntity(i * 3 + 3, Facts.SeenEntity.NAME_TAG, "CLICK", i * 5, 77, -20, .5, 1));
        }
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), entities));
        game.ticks(5);
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void show(String reward, String footer) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Spaceman"), 54));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(13, "minecraft:player_head", null, 1, GameText.of("Spaceman"),
                        List.of(GameText.of("Offers Accepted: 0"))),
                new SlotItem(29, "minecraft:clay", null, 1, GameText.of("Accept Offer"),
                        List.of("Items Required:", "Enchanted Sugar Cane x9,639", "Rewards:", "+100k Farming XP",
                                "+75 Garden Experience", "+150 Copper ❤", reward, "Visitors' Gratitude ❤",
                                "Astronaut Minion Skin ❤", footer).stream().map(GameText::of).toList()),
                new SlotItem(33, "minecraft:clay", null, 1, GameText.of("Refuse Offer"), List.of()))));
    }

    private List<String> labels() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(Shape.Label.class::cast).map(Shape.Label::text).toList();
    }

    private boolean hidden(int id) {
        var tag = new NameTagText.Tag(id, "CLICK", List.of(new NameTagText.Span("CLICK", 0, false)));
        return game.services().nameTagText().edit(tag).filter(NameTagText.Edit::hidden).isPresent();
    }

    private String panel() {
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(state.menu(), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(90, 50);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test
    void spaceman() {
        tab("Spaceman");
        move("Spaceman");
        assertEquals(List.of("New"), labels());
        assertTrue(hidden(3));
        assertFalse(hidden(6));
        assertEquals(2, game.services().worldShapes().shapes().size());
        SafeMarks.check(game, 0xFFFF55, Tone.INFO);
        assertTrue(game.services().worldShapes().tagged().getFirst().living(), "no look shows a visitor through walls");
        show("Space Helmet", "Missing items!");
        assertEquals(List.of("Waiting", "Space Helmet", "New to you"), labels());
        assertEquals("Spaceman: Space Helmet", values.get(RARE).orElseThrow());
        assertTrue(panel().contains("Do not refuse"), panel());
        var overlays = game.services().slotOverlays();
        assertTrue(overlays.iconDecoration("Accept Offer", List.of(), state.menu()).isEmpty());
        assertEquals(0x60FF5555, overlays.iconDecoration("Refuse Offer", List.of(), state.menu())
                .orElseThrow().highlight().orElseThrow());
        assertTrue(game.services().itemGuard().isEmpty());
        assertTrue(game.services().menuButtons().buttons(state.menu()).isEmpty());
        show("Space Helmet", "Click to give!");
        assertTrue(labels().contains("Ready"));
        SafeMarks.check(game, 0x55FF55, Tone.SUCCESS);
        settings.set(LABELS, false);
        game.ticks(5);
        SafeMarks.check(game, 0x55FF55, Tone.SUCCESS, "Ready");
        settings.set(LABELS, true);
        game.ticks(5);
        assertEquals(1L, values.get(READY_COUNT).orElseThrow());
        assertEquals(List.of(Map.of("name", "Spaceman", "item", "Space Helmet", "reason", "list",
                "value", -1d)), events);
        assertEquals(List.of("title Rare reward · Space Helmet · Spaceman",
                "sound PING"), game.alerts());
        chat("You gave some of the required items!");
        assertTrue(labels().contains("Partial"));
        tab("Sam");
        assertTrue(labels().isEmpty());
        assertFalse(hidden(3));
        assertTrue(values.get(RARE).isEmpty());
    }

    @Test
    void returningVisitorStartsNewButDoesNotRepeatTheAlert() {
        tab("Spaceman");
        move("Spaceman");
        show("Space Helmet", "Click to give!");
        tab("Sam");
        tab("Spaceman");
        move("Spaceman");
        assertEquals(List.of("New"), labels());
        show("Space Helmet", "Missing items!");
        assertEquals(1, events.size());
        assertEquals(2, game.alerts().size());
    }

    @Test
    void arrivalAndRange() {
        chat("Banker Broadjaw has arrived on your Garden!");
        move("Banker Broadjaw");
        assertEquals(List.of("New"), labels());
        feet = feet.add(100, 0, 0);
        game.ticks(10);
        assertFalse(game.session().mobs().wanted());
        assertEquals(1L, values.get(UNMARKED).orElseThrow());
        feet = feet.add(-100, 0, 0);
        game.ticks(10);
        assertTrue(game.session().mobs().wanted());
    }

    @Test
    void learnsDeskUntilSkinChanges() {
        tab("Sam");
        move("Jacob");
        tab("Jacob");
        move("Jacob", "Jacob");
        assertFalse(hidden(3));
        assertTrue(hidden(6));
        chat("Changing Barn skin to Mansion Heights!");
        assertTrue(labels().isEmpty());
        assertEquals(1L, values.get(UNMARKED).orElseThrow());
    }

    @Test
    void valueAndRematching() {
        tab("Spaceman");
        move("Spaceman");
        game.prices().name("FLOWER", "Flowering Bouquet").lowestBin("FLOWER", 1000000);
        settings.set(ALERT, false);
        show("Flowering Bouquet", "Click to give!");
        assertEquals("value", events.getFirst().get("reason"));
        assertTrue(game.alerts().isEmpty());
        settings.set(USE_VALUE, false);
        assertTrue(values.get(RARE).isEmpty());
        settings.set(REWARDS, "Flowering Bouquet");
        assertTrue(labels().contains("Flowering Bouquet"));
        assertEquals(1, events.size());
        settings.set(REWARDS, "Brass");
        assertTrue(values.get(RARE).isEmpty());
    }

    @Test
    void switchesAndDisable() {
        tab("Spaceman");
        move("Spaceman");
        show("Space Helmet", "Missing items!");
        settings.set(FIRST_OFFER, false);
        assertFalse(labels().contains("New to you"));
        settings.set(REFUSE_TINT, false);
        settings.set(PANEL, false);
        assertTrue(panel().isBlank());
        assertTrue(game.services().slotOverlays().iconDecoration("Refuse Offer", List.of(), state.menu()).isEmpty());
        settings.set(HIDE_CLICK, false);
        assertFalse(hidden(3));
        settings.set(OUTLINE, false);
        assertEquals(2, game.services().worldShapes().shapes().size());
        settings.set(LABELS, false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        settings.set(Setting.toggle("garden.visitor_world.enabled", true), false);
        game.kernel().features().refresh();
        cleared();
    }

    @Test
    void leaveGarden() {
        tab("Spaceman");
        move("Spaceman");
        show("Space Helmet", "Missing items!");
        location("hub");
        cleared();
    }

    private void cleared() {
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(game.services().menuPanels().isEmpty());
        assertTrue(game.services().slotOverlays().isEmpty());
        assertTrue(game.services().nameTagText().empty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(NEW).isEmpty());
        assertTrue(values.get(RARE).isEmpty());
    }
}
