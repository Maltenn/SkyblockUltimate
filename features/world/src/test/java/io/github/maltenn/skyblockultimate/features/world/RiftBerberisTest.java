package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.BerberisSignals.*;
import static io.github.maltenn.skyblockultimate.features.world.RiftBerberis.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RiftBerberisTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private long now = 1000;
    private Vec3 at = new Vec3(.5, 70.5, .5);
    private int packets, blocks, quiet, scans;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> orders = new ArrayList<>(), gains = new ArrayList<>();
    private final Setting<Boolean> enabled = Setting.toggle("world.rift_berberis.enabled", true);

    @BeforeEach
    void boot(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) { return () -> {}; }
            public boolean sentAvailable() { return true; }
            public Subscription watchSent(Set<String> ids) {
                if (!ids.equals(TYPES)) return () -> {};
                packets++;
                return () -> packets--;
            }
        });
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                if (!ids.contains(BUSH)) return () -> {};
                blocks++;
                return () -> blocks--;
            }
        });
        game.services().setSounds(new Sounds() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) { return () -> {}; }
            public boolean quietAvailable() { return true; }
            public Subscription quiet(Map<String, Integer> ids) {
                if (!ids.containsKey(DEATH)) return () -> {};
                assertEquals(Map.of(DEATH, 0, HURT, 0), ids);
                quiet++;
                return () -> quiet--;
            }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return true; }
            public List<VisibleBlock> near(Set<String> ids, int radius) {
                if (!ids.equals(BLOCKS)) return List.of();
                scans++;
                return List.of(new VisibleBlock(BUSH, p(1), 0, 0));
            }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(at); }
        });
        settings = game.kernel().settings();
        settings.set(RiftBerberis.ORDER_ALERT, true);
        values = game.kernel().services().get(Values.class);
        held = values.publish(SkyblockValues.HELD_ITEM);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().triggers().listen(Id.of("world.berberis_order_learned"), orders::add);
        game.services().triggers().listen(Id.of("world.berberis_gathered"), gains::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("rift");
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        area("Dreadfarm");
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + name))));
    }

    private void wand() {
        held.set(new SkyblockItem("FARMING_WAND", Optional.empty(), "", List.of(), 1,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of()));
    }

    private Vec3 p(int x) { return new Vec3(x, 70, 0); }
    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private void waitFor(long ms) {
        now += ms;
        game.ticks(5);
    }

    private void packet(String type, Vec3 point) {
        game.kernel().events().post(new ParticleSent(type, point, p(0), 1, false, now));
    }

    private void settle(double x) {
        for (int i = 0; i < 4; i++) packet(SPARK, new Vec3(x, 71.1, .5));
    }

    private void burst() {
        for (int i = 0; i < 5; i++) {
            now += 500;
            packet(GROW, p(i * 3).add(.5, 1, .5));
            game.kernel().events().post(new BlockChanged(AIR, BUSH, p(i * 3), now));
        }
        waitFor(3100);
    }

    private void broken(int x) { game.kernel().events().post(new BlockChanged(BUSH, AIR, p(x), now)); }
    private void gain() { game.kernel().events().post(new ItemGained("WILTED_BERBERIS", ITEM, "", 2)); }

    private void idle() {
        assertEquals(0, packets);
        assertEquals(0, blocks);
        assertTrue(shapes().isEmpty());
        assertFalse(BerberisDisplay.widget().happening().test(values));
        assertEquals(Element.EMPTY, BerberisDisplay.card(values));
    }

    @Test
    void soundScopeAndSwapGrace() {
        idle();
        assertEquals(1, quiet);
        area("West Village");
        assertEquals(1, quiet);
        settings.set(MUTE, false);
        assertEquals(0, quiet);
        settings.set(MUTE, true);
        wand();
        idle();
        area("Dreadfarm");
        assertEquals(0, quiet);
        assertEquals(1, packets);
        assertEquals(1, blocks);
        assertEquals(Element.EMPTY, BerberisDisplay.card(values));
        held.clear();
        waitFor(19999);
        assertTrue(values.get(ACTIVE).orElseThrow());
        waitFor(2);
        idle();
        area("Infested House");
        assertEquals(1, quiet);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertEquals(0, quiet);
        assertTrue(values.get(ACTIVE).isEmpty());
    }

    @Test
    void snappedAndGuessed() {
        wand();
        settle(.95);
        assertTrue(shapes().contains(new Shape.Outline(Box.block(1, 70, 0), 0xFFF0C541, true, false)));
        assertEquals(1, scans);
        assertEquals(1, values.get(DISTANCE).orElseThrow());
        assertTrue(BerberisDisplay.widget().happening().test(values));
        waitFor(601);
        assertTrue(shapes().isEmpty());
        settle(5.5);
        assertTrue(shapes().contains(new Shape.Outline(Box.block(5, 70, 0), 0xFFF0C541, false, false)));
        settings.set(MARKER, false);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(DISTANCE).isEmpty());
    }

    @Test
    void sparksGoOnlyWhereAMarkerStands() {
        wand();
        waitFor(100);
        assertTrue(covered().isEmpty());
        settle(5.5);
        waitFor(100);
        var spots = covered();
        assertEquals(2, spots.size());
        assertTrue(spots.contains(new RenderLimits.Spot(p(5).add(.5, .5, .5), 2.8, Set.of())));
        assertTrue(spots.stream().anyMatch(s -> s.types().equals(Set.of(SPARK))));
        settings.set(HIDE_PARTICLES, false);
        assertTrue(covered().isEmpty());
        settings.set(HIDE_PARTICLES, true);
        waitFor(1);
        assertEquals(2, covered().size());
        location("hub");
        assertTrue(covered().isEmpty());
    }

    private Set<RenderLimits.Spot> covered() {
        return game.services().renderLimits().current().local().particles();
    }

    @Test
    void learnsAndRestoresQuietly() {
        wand();
        burst();
        assertEquals(List.of("Berberis order learned · 5 spots"), lines);
        assertEquals(List.of(Map.of("spots", 5L, "confirmed", false)), orders);
        assertEquals("0,70,0;3,70,0;6,70,0;9,70,0;12,70,0", settings.get(LEARNED));
        assertEquals(List.of(0xFF55E07A, 0xCCF0C541, 0x99E0525F), shapes().stream()
                .filter(Shape.Outline.class::isInstance).map(Shape.Outline.class::cast).map(Shape.Outline::argb).toList());
        SafeMarks.check(game, 0x55E07A, Tone.SUCCESS, "2", "3");
        assertEquals(2, shapes().stream().filter(Shape.Line.class::isInstance).count());
        broken(0);
        assertEquals(2L, values.get(TARGET).orElseThrow());
        broken(9);
        assertEquals(5L, values.get(TARGET).orElseThrow());
        settle(6.5);
        assertEquals(3L, values.get(TARGET).orElseThrow());
        assertEquals(3, shapes().stream().filter(Shape.Outline.class::isInstance).count());
        location("hub");
        idle();
        assertTrue(values.get(SPOTS).isEmpty());
        location("rift");
        area("Dreadfarm");
        wand();
        assertEquals(1L, values.get(TARGET).orElseThrow());
        burst();
        assertEquals(Map.of("spots", 5L, "confirmed", true), orders.getLast());
        assertTrue(settings.get(LEARNED).endsWith("!"));
        assertEquals(1, lines.size());
        assertTrue(game.alerts().isEmpty());
        settings.set(ORDER, false);
        assertTrue(values.get(TARGET).isEmpty());
        assertTrue(shapes().isEmpty());
        settings.set(ORDER, true);
        assertEquals(5L, values.get(SPOTS).orElseThrow());
        settings.set(enabled, false);
        game.kernel().features().refresh();
        idle();
        assertTrue(values.get(DISTANCE).isEmpty());
    }

    @Test
    void particlesAloneNeverLearnAndOnlyConfirmedGrowthSuppliesASpot() {
        wand();
        for (int x = 0; x < 5; x++) packet(GROW, p(x));
        waitFor(4000);
        assertTrue(orders.isEmpty());
        game.kernel().events().post(new BlockChanged("minecraft:dirt", BUSH, p(5), now));
        settle(5.5);
        assertTrue(shapes().contains(new Shape.Outline(Box.block(5, 70, 0), 0xFFF0C541, true, false)));
        broken(5);
        assertTrue(shapes().isEmpty());
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        gain();
        assertTrue(gains.isEmpty());
        settings.set(ORDER_ALERT, false);
        burst();
        assertEquals(1, orders.size());
        assertTrue(lines.isEmpty());
    }

    @Test
    void nearBreakRequiredAndRateWaits() {
        wand();
        gain();
        broken(7);
        gain();
        broken(1);
        waitFor(2001);
        gain();
        assertTrue(gains.isEmpty());
        assertTrue(values.get(GATHERED).isEmpty());
        broken(2);
        gain();
        assertEquals(List.of(Map.of("count", 2L, "session", 2L)), gains);
        assertEquals(2L, values.get(GATHERED).orElseThrow());
        assertTrue(values.get(PER_HOUR).isEmpty());
        waitFor(30000);
        String card = BerberisDisplay.card(values).toString();
        assertTrue(card.contains("Gathered"));
        assertTrue(card.contains(Ui.perHour(240, "240")));
        settings.set(HUD, false);
        assertEquals(Element.EMPTY, BerberisDisplay.card(values));
        settings.set(TRACKER, false);
        assertTrue(values.get(GATHERED).isEmpty());
        settings.set(TRACKER, true);
        assertEquals(2L, values.get(GATHERED).orElseThrow());
        area("West Village");
        idle();
        assertTrue(values.get(GATHERED).isEmpty());
    }

    @Test
    void firstVisitShowsTheListedSizeUntilTheFieldIsLearned() {
        assertEquals(6, BerberisSizes.ALL.size());
        at = new Vec3(-60, 71, -130);
        wand();
        assertEquals(21L, values.get(FIELD).orElseThrow());
        assertTrue(BerberisDisplay.card(values).toString().contains("~21 bushes"));
        at = new Vec3(-60, 90, -130);
        waitFor(300);
        assertTrue(values.get(FIELD).isEmpty(), "The village above is not the field");
        at = new Vec3(-60, 71, -130);
        waitFor(300);
        for (int i = 0; i < 4; i++) {
            now += 500;
            game.kernel().events().post(new BlockChanged(AIR, BUSH, new Vec3(-70 + i, 71, -134), now));
        }
        waitFor(3100);
        assertTrue(values.get(FIELD).isEmpty());
        assertEquals(4L, values.get(SPOTS).orElseThrow());
        // A warp starts the feature again. What was learned still wins.
        game.warp("mini2B", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertTrue(values.get(FIELD).isEmpty());
        game.warp("mini3C", "rift", "Apple", "00000000-0000-0000-0000-000000000001");
        area("Dreadfarm");
        waitFor(300);
        assertTrue(values.get(ACTIVE).orElse(false));
        assertTrue(values.get(FIELD).isEmpty());
        at = new Vec3(-65, 72, -184);
        waitFor(300);
        assertEquals(15L, values.get(FIELD).orElseThrow());
    }
}
