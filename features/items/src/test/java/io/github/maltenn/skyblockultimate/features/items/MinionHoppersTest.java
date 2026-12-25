package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.EntityUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MinionHoppersTest {
    private static final long HOUR = 3_600_000;
    private static final String FIRST = "00000000-0000-0000-0000-000000000001";
    private final List<Map<String, Object>> emptied = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private long now = 1_800_000_000_000L;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dynamic", null));
        profile(1);
        game.services().triggers().listen(Id.of("items.minion_hopper_emptied"), emptied::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void profile(int n) {
        chat("You are playing on profile: Profile" + n);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + n);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void click(int x) {
        game.kernel().events().post(new EntityUsed(x, new Vec3(x + .5, 70, 2.5), List.of(), now));
    }

    private void show(String title, String... hopper) {
        slot(title, "minecraft:hopper", "ENCHANTED_HOPPER", "Enchanted Hopper", hopper);
    }

    private void slot(String title, String icon, String id, String name, String... lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(28, icon, id, 1, GameText.of(name),
                List.of(lore).stream().map(GameText::of).toList()))));
    }

    private void minion(int x, String title, String coins) {
        click(x);
        show(title, "Held Coins: " + coins);
    }

    private void close() {
        game.accept(new Facts.MenuClosed(1));
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var canvas = new TextCanvas(220, 120);
        panels.update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private long held() {
        return values.get(MinionHelper.HOPPER_COINS).orElse(-1L);
    }

    @Test
    void twoLooksAreEnoughForADailyRate() {
        minion(1, "Snow Minion XI", "100,000");
        assertTrue(panel().contains("Hopper"), panel());
        assertTrue(panel().contains("100k"), panel());
        assertFalse(panel().contains("Per day"), panel());
        assertTrue(values.get(MinionHelper.HOPPER_PER_DAY).isEmpty());
        close();
        now += 6 * HOUR;
        minion(1, "Snow Minion XI", "151,389");
        assertEquals(51_389 * 4, values.get(MinionHelper.HOPPER_PER_DAY).orElseThrow(), 1);
        assertTrue(panel().contains("Per day"), panel());
        assertEquals(151_389, held());
    }

    @Test
    void emptyingCountsWhileOpenAndJustAfterClosing() {
        minion(1, "Snow Minion XI", "100,000");
        close();
        now += 12 * HOUR;
        minion(1, "Snow Minion XI", "3,520,690");
        close();
        now += 1500;
        chat("You received 3,520,690 coins!");
        assertEquals(1, emptied.size());
        assertEquals(3_520_690L, emptied.getFirst().get("coins"));
        assertEquals(11L, emptied.getFirst().get("tier"));
        assertEquals("Snow Minion", emptied.getFirst().get("minion"));
        assertEquals(0, held());
        // The rate survives the emptying and is measured afresh from zero.
        double before = values.get(MinionHelper.HOPPER_PER_DAY).orElseThrow();
        assertEquals(3_420_690 * 2, before, 1000);
        now += 24 * HOUR;
        minion(1, "Snow Minion XI", "5,000,000");
        assertEquals(5_000_000, values.get(MinionHelper.HOPPER_PER_DAY).orElseThrow(), 1000);
        close();
        now += 2500;
        chat("You received 5,000,000 coins!");
        assertEquals(1, emptied.size(), "coins from somewhere else");
        minion(1, "Snow Minion XI", "5,000,000");
        chat("You received 12 coins!");
        assertEquals(1, emptied.size(), "a hopper gives all it holds");
    }

    @Test
    void someoneElseEmptiedItOrAnotherMinionStandsThere() {
        minion(1, "Snow Minion XI", "900,000");
        close();
        now += 5 * HOUR;
        minion(1, "Snow Minion XI", "40,000");
        assertTrue(values.get(MinionHelper.HOPPER_PER_DAY).isEmpty());
        close();
        now += 12 * HOUR;
        minion(1, "Snow Minion XI", "90,000");
        assertEquals(100_000, values.get(MinionHelper.HOPPER_PER_DAY).orElseThrow(), 1);
        close();
        now += HOUR;
        minion(1, "Clay Minion XI", "100,000");
        assertTrue(values.get(MinionHelper.HOPPER_PER_DAY).isEmpty());
        assertEquals(100_000, held());
    }

    @Test
    void pickedUpAndRemovedHoppersLeave() {
        minion(1, "Snow Minion XI", "900,000");
        close();
        minion(2, "Clay Minion X", "50,000");
        assertTrue(panel().contains("All 2"), panel());
        assertTrue(panel().contains("Snow XI"), panel());
        close();
        chat("You picked up a minion!");
        assertEquals(900_000, held());
        click(1);
        slot("Snow Minion XI", "minecraft:hopper", null, "Enchanted Hopper");
        assertEquals(900_000, held(), "a hopper without a coins line is not a missing hopper");
        close();
        click(1);
        slot("Snow Minion XI", "minecraft:blue_stained_glass_pane", null, "Automated Shipping");
        assertEquals(-1, held());
        assertFalse(panel().contains("Per day"), panel());
    }

    @Test
    void aMenuWithoutAPlaceShowsButStoresNothing() {
        click(1);
        game.kernel().events().post(new BlockUsed("minecraft:chest", new Vec3(5, 70, 5), now));
        show("Snow Minion XI", "Held Coins: 151,389");
        assertTrue(panel().contains("151.4k"), panel());
        assertEquals(-1, held());
        close();
        click(1);
        now += 6000;
        show("Snow Minion XI", "Held Coins: 151,389");
        assertEquals(-1, held());
        game.accept(new Facts.MenuOpened(1, GameText.of("Large Chest"), 54));
        assertFalse(panel().contains("Hopper"), panel());
    }

    @Test
    void warpProfileAndSwitch() {
        minion(1, "Snow Minion XI", "900,000");
        close();
        game.warp("mini2A", "dynamic", "Profile1", FIRST);
        assertEquals(900_000, held());
        now += 24 * HOUR;
        minion(1, "Snow Minion XI", "1,000,000");
        assertEquals(100_000, values.get(MinionHelper.HOPPER_PER_DAY).orElseThrow(), 1);
        close();
        profile(2);
        assertEquals(-1, held());
        profile(1);
        assertEquals(1_000_000, held());
        minion(1, "Snow Minion XI", "1,000,000");
        game.kernel().settings().set(MinionHelper.HOPPER, false);
        assertFalse(panel().contains("Hopper"), panel());
    }

    @Test
    void savedBookSurvivesDamageAndStaysSmall() {
        var book = new HopperBook();
        for (int i = 0; i < 80; i++) book.read(HopperBook.key(new Vec3(-i - .5, 70, 1.5)), "Snow Minion", 11, i, now);
        assertEquals(HopperBook.CAP, book.all().size());
        assertEquals(book.encode(), HopperBook.decode(book.encode()).encode());
        assertEquals(1, HopperBook.decode("junk|1 2 3\tSnow Minion\t11\t5\t1\t5\t1\t0.0|1\tx\t\t").all().size());
        assertTrue(HopperBook.decode("1 2 3\tSnow Minion\t11\t5\t1\t5\t1\tNaN").all().isEmpty());
    }

    @Test
    void coinsWithDecimals() {
        assertEquals(1234, MinionPatterns.coins("1,234.5").orElseThrow());
        assertTrue(MinionPatterns.HELD_COINS.compiled().matcher("  Held Coins: 151,389").matches());
        assertFalse(MinionPatterns.HELD_COINS.compiled().matcher("Held Coins: 1,51").matches());
    }
}
