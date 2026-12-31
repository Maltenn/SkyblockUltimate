package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.ChocolateFactory.*;
import static io.github.maltenn.skyblockultimate.features.items.FactoryRankTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class BarnSpaceTest {
    private static final String FIRST = "00000000-0000-0000-0000-000000000001";
    private static final String NEW = "NEW RABBIT! +2 Chocolate and +0.003x Chocolate per second!";
    @TempDir Path folder;
    private Instant now = SkyblockEvent.HOPPITYS_HUNT.current(Instant.EPOCH).start().plusSeconds(30);
    private ReplayHarness game;
    private Values values;
    private Menu current;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().iterator().next();
        var features = module.features().stream().filter(f -> f.id().value().equals("items.chocolate_factory")).toList();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(), features)).showNotices();
        values = game.session().values();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        profile(1);
        values.observe(Id.of("sbu.alert.line"), v -> v.ifPresent(text -> lines.add(text.toString())));
        game.services().triggers().listen(Id.of("items.barn_low"), events::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), () -> game.errors().toString());
    }

    private void profile(int n) {
        chat("You are playing on profile: " + (n == 1 ? "Profile1" : "Profile2"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + n);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private Menu factory(int rabbits, int max, boolean maxed) {
        var barn = maxed ? item(35, "Rabbit Barn CCXVI", "Your Barn: " + rabbits + "/" + max + " Rabbits")
                : item(35, "Rabbit Barn CXC", "Your Barn: " + rabbits + "/" + max + " Rabbits", "",
                        "UPGRADE ➜ Rabbit Barn CXCI", "  +2 Capacity", "", "Cost", "53,080,722 Chocolate");
        return menu(production(), bro(14, 1200), item(9, "100 Chocolate", "400 per second"), barn);
    }

    private void show(Menu next) {
        game.kernel().events().post(new MenuChanged(Optional.ofNullable(next), Optional.ofNullable(current)));
        current = next;
    }

    private void visit(int rabbits, int max) {
        show(factory(rabbits, max, false));
        show(null);
    }

    private String panel(Menu menu) {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(360, 160);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test
    void countsDownAndSaysItOnceThenOnceMoreWhenFull() {
        visit(392, 398);
        assertEquals(6L, values.get(BARN_FREE).orElseThrow());
        chat(NEW);
        assertTrue(lines.isEmpty());
        chat(NEW);
        assertEquals(1, lines.size(), lines.toString());
        assertTrue(lines.getFirst().contains("4 free") && lines.getFirst().contains("53.1M"), lines.toString());
        chat(NEW);
        chat(NEW);
        game.warp("mini2A", "hub", "Profile1", FIRST);
        assertEquals(2L, values.get(BARN_FREE).orElseThrow());
        chat(NEW);
        assertEquals(1, lines.size(), "not again after a warp");
        chat(NEW);
        game.readLines();
        assertEquals(2, lines.size(), lines.toString());
        assertTrue(lines.getLast().contains("full"), lines.toString());
        chat("BARN FULL! Arnie got crushed! +1,234 Chocolate");
        assertEquals(2, lines.size());
        assertEquals(2, events.size());
        assertEquals(0L, events.getLast().get("free"));
        visit(398, 420);
        for (int i = 0; i < 18; i++) chat(NEW);
        assertEquals(3, lines.size(), "a bigger barn starts over");
    }

    @Test
    void aCrushedRabbitCorrectsTheCount() {
        visit(380, 398);
        chat("BARN FULL! Olivette got crushed! +290,241 Chocolate");
        assertEquals(0L, values.get(BARN_FREE).orElseThrow());
        assertEquals(1, lines.size());
    }

    @Test
    void theFactoryShowsItInsteadOfAnAlert() {
        var menu = factory(396, 398, false);
        show(menu);
        assertTrue(panel(menu).contains("Barn 2 free"), panel(menu));
        chat(NEW);
        assertEquals(2L, values.get(BARN_FREE).orElseThrow(), "the open factory counts itself");
        show(null);
        chat(NEW);
        assertTrue(lines.isEmpty(), "seen a moment ago");
        chat(NEW);
        assertEquals(1, lines.size());
        var roomy = factory(300, 398, false);
        show(roomy);
        assertFalse(panel(roomy).contains("Barn"), panel(roomy));
    }

    @Test
    void quietWhenNothingCanBeLostOrBought() {
        show(factory(449, 450, true));
        show(null);
        chat(NEW);
        try (var total = values.publish(ValueKey.of("everyday.rabbits_total", Long.class))) {
            total.set(398L);
            visit(396, 398);
            chat(NEW);
            chat(NEW);
        }
        now = SkyblockEvent.HOPPITYS_HUNT.current(now).end().plusSeconds(60);
        visit(396, 398);
        chat(NEW);
        chat(NEW);
        assertTrue(lines.isEmpty() && events.isEmpty(), lines.toString());
        var menu = factory(398, 398, false);
        show(menu);
        assertFalse(panel(menu).contains("Barn"), panel(menu));
    }

    @Test
    void lowBeforeTheHuntIsStillSaidInTheHunt() {
        var start = now;
        now = SkyblockEvent.HOPPITYS_HUNT.current(now).end().plusSeconds(60);
        visit(395, 398);
        now = start;
        chat(NEW);
        assertEquals(1, lines.size());
    }

    @Test
    void profilesAndSettings() {
        visit(393, 398);
        profile(2);
        assertTrue(values.get(BARN_FREE).isEmpty());
        chat(NEW);
        assertTrue(lines.isEmpty());
        profile(1);
        assertEquals(5L, values.get(BARN_FREE).orElseThrow());
        game.kernel().settings().set(BARN, false);
        chat(NEW);
        assertEquals(1, events.size());
        assertTrue(lines.isEmpty());
        var menu = factory(397, 398, false);
        show(menu);
        assertFalse(panel(menu).contains("Barn"), panel(menu));
    }
}
