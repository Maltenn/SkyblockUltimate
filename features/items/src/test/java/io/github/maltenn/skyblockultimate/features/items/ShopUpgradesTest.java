package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShopUpgradesTest {
    private static final String DONE = "title Minion Slots V is done, claim it from Elizabeth";
    private static final String IDLE = "Click to start upgrade!", RUNNING = "Currently upgrading!", CLAIM = "Click to claim!";

    private Instant now = Instant.parse("2026-12-24T10:00:00Z");
    private final List<Map<String, Object>> fired = new ArrayList<>();
    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(Id.of(ShopUpgrades.ID))).toList()));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("items.shop_upgrades_done")) fired.add(fields);
        });
        warp();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp() {
        game.warp("mini1", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(20);
    }

    private static SlotItem upgrade(int slot, String name, String kind, String time, String status) {
        return new SlotItem(slot, "minecraft:paper", null, 1, GameText.of(name),
                Arrays.asList(kind + " Upgrade", "", "Duration: " + time, "", status).stream().map(GameText::of).toList());
    }

    private void open(SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Community Shop"), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
        game.ticks(20);
    }

    private void close() {
        game.accept(new Facts.MenuClosed(1));
        game.ticks(20);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private Object value(String key) {
        return game.session().values().get(Id.of(ShopUpgrades.ID + "_" + key)).orElse(null);
    }

    @Test
    void examplesMatch() {
        for (TextPattern p : List.of(ShopUpgradePatterns.KIND, ShopUpgradePatterns.DURATION, ShopUpgradePatterns.RUNNING,
                ShopUpgradePatterns.STARTABLE, ShopUpgradePatterns.DONE, ShopUpgradePatterns.STARTED, ShopUpgradePatterns.CLAIMED)) {
            for (String line : p.examples()) assertTrue(p.compiled().matcher(line).matches(), line);
        }
        assertEquals(4 * 86_400 + 7_200, ShopUpgradePatterns.seconds("4 Days 2 hours"));
        assertEquals(86_400, ShopUpgradePatterns.seconds("1d"));
        assertEquals(0, ShopUpgradePatterns.seconds("Instant!"));
    }

    @Test
    void startedUpgradeIsToldOnceWhenDoneThenAgainHoursLater() {
        open(upgrade(27, "Minion Slots V", "Profile", "2d", IDLE));
        chat("You started the Minion Slots V upgrade!");
        close();
        assertEquals(2 * 86_400L, value("next_seconds"));
        warp();
        advance(2 * 86_400);
        assertEquals(1L, value("ready"));
        advance(ShopUpgrades.CALL - 1);
        assertEquals(List.of(), game.alerts(), "Elizabeth calls first");
        advance(1);
        assertEquals(List.of(DONE), game.alerts());
        assertEquals(List.of(Map.of("name", "Minion Slots V", "kind", "profile")), fired);
        warp();
        advance(12 * 3_600 - 1);
        assertEquals(1, game.alerts().size());
        advance(1);
        assertEquals(2, game.alerts().size());
        assertEquals(1, fired.size());
        chat("You claimed the Minion Slots V upgrade!");
        advance(24 * 3_600);
        assertEquals(2, game.alerts().size());
        assertEquals(0L, value("ready"));
    }

    @Test
    void aKindIsFreeWhileTheShopOffersOneAndNoneRuns() {
        assertEquals(0L, value("free"), "never been there");
        open(upgrade(27, "Minion Slots V", "Profile", "2d", IDLE), upgrade(36, "Coins Allowance I", "Account", "1d", RUNNING));
        assertEquals(1L, value("free"));
        warp();
        assertEquals(1L, value("free"));
        open(upgrade(27, "Minion Slots V", "Profile", "2d", IDLE), upgrade(36, "Coins Allowance I", "Account", "1d", RUNNING));
        chat("You started the Minion Slots V upgrade!");
        close();
        assertEquals(0L, value("free"));
        advance(2 * 86_400);
        assertEquals(0L, value("free"), "both wait to be claimed");
        chat("You claimed the Minion Slots V upgrade!");
        advance(1);
        assertEquals(0L, value("free"), "whether another one is left only the shop knows");
    }

    @Test
    void lookingAgainDoesNotStartTheTimeOver() {
        open(upgrade(27, "Minion Slots V", "Profile", "2d", RUNNING));
        close();
        advance(86_400);
        open(upgrade(27, "Minion Slots V", "Profile", "2d", RUNNING));
        close();
        assertEquals(86_400L, value("next_seconds"));
        open(upgrade(27, "Minion Slots V", "Profile", "3h", RUNNING));
        close();
        assertEquals(3 * 3_600L, value("next_seconds"), "a lore that counts down is right too");
    }

    @Test
    void theShopItselfNeedsNoNoticeAndClearsWhatIsGone() {
        open(upgrade(27, "Minion Slots V", "Profile", "2d", CLAIM), upgrade(36, "Coins Allowance I", "Account", "1d", RUNNING));
        advance(1);
        assertEquals(List.of(), game.alerts());
        assertEquals(1L, value("ready"));
        open(upgrade(27, "Minion Slots VI", "Profile", "2d", IDLE), upgrade(36, "Coins Allowance I", "Account", "1d", RUNNING));
        assertEquals(0L, value("ready"));
        close();
        game.kernel().services().get(Settings.class).set(ShopUpgrades.ALERT, false);
        advance(86_400 + ShopUpgrades.CALL);
        assertEquals(List.of(), game.alerts());
        assertEquals(1, fired.size(), "rules still hear it");
    }

    @Test
    void accountUpgradesCountForEveryProfile() {
        open(upgrade(27, "Minion Slots V", "Profile", "30d", RUNNING), upgrade(36, "Coins Allowance I", "Account", "1d", RUNNING));
        close();
        game.warp("mini1", "hub", "Banana", "00000000-0000-0000-0000-000000000002");
        game.ticks(20);
        assertNull(current("profile"));
        assertEquals("Coins Allowance I", current("account"));
        advance(86_400);
        open(upgrade(36, "Coins Allowance I", "Account", "1d", CLAIM));
        chat("You claimed the Coins Allowance I upgrade!");
        close();
        warp();
        advance(13 * 3_600);
        assertEquals(List.of(), game.alerts());
        assertEquals("Minion Slots V", current("profile"));
        assertNull(current("account"));
        // The next one of that name is told again.
        open(upgrade(36, "Coins Allowance I", "Account", "1d", RUNNING));
        close();
        warp();
        advance(86_400 + ShopUpgrades.CALL);
        assertEquals(1, game.alerts().size());
    }

    @Test
    void waitsWhileBusyAndLeavesItToElizabeth() {
        open(upgrade(27, "Minion Slots V", "Profile", "1d", IDLE));
        chat("You started the Minion Slots V upgrade!");
        close();
        game.warp("mini3", "dungeon", "Apple", "00000000-0000-0000-0000-000000000001");
        advance(90_000);
        assertEquals(List.of(), game.alerts());
        warp();
        game.ticks(100);
        assertEquals(List.of("title While you fought · Minion Slots V is done at Elizabeth"), game.alerts());

        open(upgrade(27, "Minion Slots V", "Profile", "1h", RUNNING));
        close();
        advance(3_600);
        chat("\u2706 Elizabeth \u2706 ");
        advance(120);
        assertEquals(1, game.alerts().size(), "she said it herself");
        assertEquals(2, fired.size());
        advance(12 * 3_600);
        assertEquals(2, game.alerts().size(), "still not claimed");
    }

    @Test
    void inAMineshaftItWaitsForTheWayOut() {
        open(upgrade(27, "Minion Slots V", "Profile", "1d", RUNNING));
        close();
        game.warp("mini3", "mineshaft", "Apple", "00000000-0000-0000-0000-000000000001");
        advance(90_000);
        assertEquals(List.of(), game.alerts());
        warp();
        assertEquals(List.of(DONE), game.alerts());
    }

    @Test
    void anUnreadLengthIsNeverCalledDone() {
        open(upgrade(27, "Minion Slots V", "Profile", "a while", "Click to instantly upgrade!"));
        close();
        advance(1_000);
        assertNull(current("profile"));
        assertEquals(List.of(), game.alerts());
    }

    @Test
    void theOpenShopShowsWhatRunsAndWhatIsFree() {
        open(upgrade(27, "Minion Slots V", "Profile", "1d", IDLE), upgrade(36, "Coins Allowance I", "Account", "4 days", IDLE));
        assertTrue(panel().contains("ProfileFree") && panel().contains("AccountFree"), panel());
        chat("You started the Minion Slots V upgrade!");
        close();
        assertEquals("", panel());
        advance(80_000);
        open(upgrade(27, "Minion Slots V", "Profile", "1d", RUNNING));
        assertTrue(panel().contains("Profile1h46mleft"), panel());
        open(upgrade(27, "Minion Slots V", "Profile", "1d", CLAIM));
        assertTrue(panel().contains("ProfileReady"), panel());
        game.kernel().services().get(Settings.class).set(ShopUpgrades.PANEL, false);
        game.services().menuPanels().refresh();
        assertEquals("", panel());
    }

    @Test
    void savedForm() {
        var saved = new ShopUpgrades.Upgrade("Minion Slots V", 50, true, 2);
        assertEquals(saved, ShopUpgrades.Upgrade.decode(saved.encode()));
        for (String bad : List.of("", "x\ttrue\t1\ta", "5\ttrue\tx\ta", "5\ttrue\t1", "5\ttrue\t1\t ")) {
            assertNull(ShopUpgrades.Upgrade.decode(bad), bad);
        }
    }

    private Object current(String kind) {
        return game.session().values().get(Id.of("upgrades." + kind)).orElse(null);
    }

    private String panel() {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        if (panels.update(new MenuContents(menu, List.of()), Themes.MODERN, layout).height() == 0) return "";
        var canvas = new TextCanvas(160, 80);
        panels.drawList().replay(canvas);
        return canvas.toString().replace(" ", "").replace(".", "");
    }
}
