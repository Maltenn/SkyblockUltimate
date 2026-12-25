package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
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
                ShopUpgradePatterns.DONE, ShopUpgradePatterns.STARTED, ShopUpgradePatterns.CLAIMED)) {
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
        advance(2 * 86_400 - 1);
        assertEquals(List.of(), game.alerts());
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
        advance(86_400);
        assertEquals(List.of(), game.alerts());
        assertEquals(1, fired.size(), "rules still hear it");
    }

    @Test
    void accountUpgradeClaimedOnAnotherProfileIsNotToldForever() {
        open(upgrade(36, "Coins Allowance I", "Account", "1d", RUNNING));
        close();
        game.warp("mini1", "hub", "Banana", "00000000-0000-0000-0000-000000000002");
        advance(86_400);
        open(upgrade(36, "Coins Allowance I", "Account", "1d", CLAIM));
        chat("You claimed the Coins Allowance I upgrade!");
        close();
        warp();
        advance(13 * 3_600);
        assertEquals(List.of(), game.alerts());
        // An unclaimed one of that name (Alpha, another Minecraft account) is told again.
        open(upgrade(36, "Coins Allowance I", "Account", "1d", RUNNING));
        close();
        warp();
        advance(86_400);
        assertEquals(1, game.alerts().size());
    }
}
