package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TermPractice.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class TermPracticeTest {
    private static final ValueKey<Double> ORDER = ValueKey.of("dungeon.practice_best_order", Double.class);
    private static final ValueKey<String> ALERT = ValueKey.of("sbu.alert.line", String.class);
    private static final Setting<Boolean> ENABLED = Setting.toggle("dungeons.term_practice.enabled", true);
    private final List<Map<String, Object>> done = new ArrayList<>(), best = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;
    private ClientMenus.Model model;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.term_practice"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only).showNotices();
        var services = game.kernel().services();
        values = services.get(Values.class);
        settings = services.get(Settings.class);
        services.register(ClientMenus.class, (owner, opened) -> {
            assertNull(model);
            model = opened;
            return Optional.of((Subscription) this::close);
        });
        game.services().triggers().listen(DONE, done::add);
        game.services().triggers().listen(BEST, best::add);
    }

    private void close() {
        model.closed();
        model = null;
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
        assertTrue(game.kernel().services().get(SkyblockState.class).menu().isEmpty());
        assertTrue(values.get(TermTimes.BEST).isEmpty());
        assertTrue(values.get(TermTimes.LAST).isEmpty());
    }

    private void open(String terminal) {
        game.services().triggers().fire(OPEN, Map.of("terminal", terminal));
        assertTrue(values.get(ACTIVE).orElseThrow());
    }

    private void order(int ms) {
        assertEquals("Terminal practice", model.title());
        model.click(10, 0);
        assertEquals("Click in order!", model.title());
        assertTrue(game.kernel().services().get(SkyblockState.class).menu().isEmpty());
        model.tick();
        var panes = OrderBoard.read(new Menu(Menu.UNKNOWN, model.title(), Optional.empty(), 36, model.items()), 0)
                .orElseThrow().panes();
        model.click(panes.getFirst().slot(), 0);
        now += ms;
        for (var pane : panes.subList(1, panes.size())) model.click(pane.slot(), 0);
        assertEquals("Terminal practice", model.title());
    }

    private TermKind solve() {
        String title = model.title();
        boolean letter = title.startsWith("What");
        var menu = new Menu(letter ? "terminal_starts_with" : Menu.UNKNOWN, title,
                letter ? Optional.of(title.substring(title.indexOf('\'') + 1, title.indexOf('\'') + 2)) : Optional.empty(),
                model.rows() * 9, model.items());
        var kind = TermKind.of(menu).orElseThrow();
        switch (kind) {
            case ORDER -> OrderBoard.read(menu, 0).orElseThrow().panes().forEach(p -> model.click(p.slot(), 0));
            case PANES -> PaneSolver.solve(PaneBoard.read(menu).orElseThrow(), PaneRule.SINGLE)
                    .orElseThrow().forEach(slot -> model.click(slot, 0));
            case COLOR -> ColorBoard.read(menu).orElseThrow().targets().forEach(slot -> model.click(slot, 0));
            case STARTS_WITH -> StartsWith.read(menu).orElseThrow().targets().forEach(slot -> model.click(slot, 0));
            case SAME_COLOR -> ColorCycle.plan(SameColorBoard.read(menu).orElseThrow().steps(), true).clicks()
                    .forEach((slot, n) -> {
                        for (int i = 0; i < Math.abs(n); i++) model.click(slot, n < 0 ? 1 : 0);
                    });
            case MELODY -> {
                for (int row = 1; row <= 3; row++) {
                    for (int t = 0; t < 90; t++) {
                        var items = model.items();
                        int target = items.stream().filter(i -> i.name().equals("magenta")).findFirst().orElseThrow().slot();
                        if (items.get(row * 9 + target).name().equals("lime")) break;
                        model.tick();
                    }
                    model.click(row * 9 + 7, 0);
                }
            }
        }
        assertNotEquals(title, model.title());
        return kind;
    }

    @Test
    void marksAloneSolveEveryBoard() {
        assertFalse(settings.get(PING) != 0);
        settings.set(PING, 200L);
        for (var kind : PracticeKind.values()) {
            open(kind.id());
            assertTrue(model.rapidClicks());
            model.tick();
            String title = model.title();
            int clicks = 0;
            for (int t = 0; t < 4000 && model.title().equals(title); t++) {
                now += 50;
                for (int slot = 0; slot < model.rows() * 9; slot++) {
                    var mark = model.hint(slot).orElse(null);
                    if (mark == null || mark.equals(ColorTerminal.DIM)) continue;
                    int light = mark.highlight().orElse(0);
                    boolean go = switch (kind) {
                        case ORDER -> light == 0x403adf86;
                        case MELODY -> slot % 9 == 7;
                        default -> true;
                    };
                    if (!go || kind == PracticeKind.MELODY && t % 5 != 0) continue;
                    model.click(slot, mark.text().orElse("").endsWith("R") ? 1 : 0);
                    clicks++;
                    break;
                }
                model.tick();
            }
            assertEquals("Terminal practice", model.title(), kind + " after " + clicks);
            assertTrue(model.hint(10).isEmpty());
            if (kind != PracticeKind.MELODY) assertEquals(0, done.getLast().get("misses"), kind.id());
            assertFalse(model.rapidClicks());
            close();
        }
        open("");
        assertEquals("Marks on", model.items().get(18).name());
        long version = model.version();
        model.click(18, 0);
        assertTrue(model.version() > version);
        assertEquals("Marks off", model.items().get(18).name());
        model.click(10, 0);
        for (int slot = 0; slot < 36; slot++) assertTrue(model.hint(slot).isEmpty());
        close();
    }

    @Test
    void customAudioWorksOutsideTheDungeon() {
        var notes = new ArrayList<String>();
        game.services().setOutput(new ClientOutput() {
            public void chat(String text) {}
            public void sound(Alerts.Sound cue) {
                notes.add(cue.name());
            }
        });
        open("");
        order(3000);
        assertTrue(notes.isEmpty());
        settings.set(TermSounds.ENABLED, true);
        settings.set(TermSounds.CLICK, "none");
        settings.set(TermSounds.DONE, "bell");
        order(4000);
        assertEquals(List.of("BELL"), notes);
        settings.set(TermSounds.VOLUME, 0L);
        order(5000);
        assertEquals(List.of("BELL"), notes);
    }

    @Test
    void onlyImprovementsNotifyAndStoredTimesRepublish() {
        assertNull(model);
        settings.set(LINE, false);
        open("");
        order(4210);
        assertEquals(4.21, values.get(ORDER).orElseThrow());
        assertEquals(1, done.size());
        assertEquals(10, done.getFirst().get("best_clicks"));
        assertTrue(best.isEmpty());
        assertTrue(values.get(ALERT).isEmpty());
        settings.set(LINE, true);
        order(5100);
        assertTrue(best.isEmpty());
        assertTrue(values.get(ALERT).isEmpty());
        order(3500);
        assertEquals(1, best.size());
        assertEquals(4.21, best.getFirst().get("previous"));
        assertEquals("Order 3.50s · best", values.get(ALERT).orElseThrow());
        assertEquals(List.of("Best 3.50s", "Median 4.21s", "Last 3.50s", "Clicks 10, fewest possible 10"),
                model.items().get(10).lore());
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        assertNull(model);
        assertTrue(values.get(ACTIVE).isEmpty());
        assertTrue(values.get(ORDER).isEmpty());
        assertTrue(values.get(LAST).isEmpty());
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        assertEquals(3.5, values.get(ORDER).orElseThrow());
        assertEquals(1, best.size());
        assertEquals(3, done.size());
    }

    @Test
    void sectionIsOneRun() {
        open("section");
        var kinds = new HashSet<TermKind>();
        for (int i = 0; i < 4; i++) {
            model.tick();
            if (i > 0) now += 4000;
            kinds.add(solve());
        }
        assertEquals(4, kinds.size());
        assertEquals(1, done.size());
        assertEquals("section", values.get(LAST).orElseThrow());
        assertEquals(12.0, values.get(ValueKey.of("dungeon.practice_best_section", Double.class)).orElseThrow());
        assertTrue(values.get(ORDER).isEmpty());
    }

    @Test
    void queuedClicksStayLocalAndNeverSpillIntoStartMenu() {
        settings.set(PING, 500L);
        game.services().triggers().fire(OPEN, Map.of("terminal", "order", "ping", 100));
        var initial = model.items();
        long version = model.version();
        var panes = OrderBoard.read(new Menu(Menu.UNKNOWN, model.title(), Optional.empty(), 36, initial), 0)
                .orElseThrow().panes();
        model.click(panes.getFirst().slot(), 0); // Transition input must never enter the delay queue.
        model.tick();
        now += 1000;
        model.click(panes.getLast().slot(), 0);
        for (var pane : panes) model.click(pane.slot(), 0);
        model.click(10, 0);
        now += 500;
        model.tick();
        assertEquals(version, model.version());
        assertEquals(initial, model.items());
        assertTrue(done.isEmpty());
        now += 50;
        model.tick();
        assertEquals("Terminal practice", model.title());
        assertEquals(1L, values.get(MISSES).orElseThrow());
        assertEquals(11, done.getFirst().get("clicks"));
        assertEquals(0.55, values.get(ORDER).orElseThrow());
        assertEquals(100, done.getFirst().get("ping"));
        assertTrue(values.get(ALERT).isEmpty());
    }

    @Test
    void strayOpeningPressAndFillerDoNotStartTheClock() {
        open("order");
        var initial = model.items();
        int first = initial.stream().filter(i -> i.name().equals("red") && i.count() == 1)
                .findFirst().orElseThrow().slot();
        model.click(first, 0);
        model.tick();
        assertEquals(initial, model.items());
        now += 1000;
        model.click(0, 0);
        now += 2000;
        model.click(first, 0);
        now += 750;
        OrderBoard.read(new Menu(Menu.UNKNOWN, model.title(), Optional.empty(), 36, model.items()), 0)
                .orElseThrow().panes().stream().filter(p -> !p.done()).forEach(p -> model.click(p.slot(), 0));
        assertEquals(0.75, values.get(ORDER).orElseThrow());
        assertEquals(10, done.getFirst().get("clicks"));
        assertEquals(0L, values.get(MISSES).orElseThrow());
    }

    @Test
    void cancelAndTimedReset() {
        settings.set(PING, 100L);
        open("order");
        model.tick();
        model.click(10, 0);
        close();
        assertFalse(values.get(ACTIVE).orElseThrow());
        assertTrue(done.isEmpty());
        assertTrue(values.get(ORDER).isEmpty());
        settings.set(PING, 0L);
        open("");
        order(5000);
        model.click(24, 0);
        assertEquals("Click again to reset", model.items().get(24).name());
        now += 3000;
        model.tick();
        assertEquals("Reset bests", model.items().get(24).name());
        model.click(24, 0);
        assertTrue(values.get(ORDER).isPresent());
        model.click(24, 0);
        assertTrue(values.get(ORDER).isEmpty());
    }
}
