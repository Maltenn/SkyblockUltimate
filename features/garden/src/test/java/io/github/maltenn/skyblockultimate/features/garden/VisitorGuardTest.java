package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.menu.GuardMenus;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class VisitorGuardTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("garden.visitor_guard.enabled", false);

    private ReplayHarness game;
    private Settings settings;
    private final List<Map<String, Object>> stopped = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        var garden = new GeneratedModule().modules().iterator().next();
        var features = garden.features().stream()
                .filter(f -> Set.of("garden.visitors", "garden.visitor_guard").contains(f.id().value())).toList();
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new ModuleDescriptor(garden.id(), garden.dependsOn(), features));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
        settings = game.kernel().settings();
        game.services().triggers().listen(VisitorGuard.STOPPED, stopped::add);
        // The request costs 1,000 and the reward sells for less, the Bazaar tax included.
        game.prices().name("WHEAT", "Wheat").bazaar("WHEAT", 10, 8);
        game.prices().name("ESSENCE", "Gold Essence").bazaar("ESSENCE", 500, 400);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void on() {
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
    }

    private void offer(String accepted, String... rewards) {
        var lore = new ArrayList<>(List.of("Items Required:", "Wheat x100", "Rewards:"));
        lore.addAll(List.of(rewards));
        lore.add("Click to give!");
        game.accept(new Facts.MenuOpened(1, GameText.of("Spaceman"), 54));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(13, "minecraft:player_head", null, 1, GameText.of("Spaceman"),
                        List.of(GameText.of("Offers Accepted: " + accepted))),
                new SlotItem(29, "minecraft:clay", null, 1, GameText.of("Accept Offer"),
                        lore.stream().map(GameText::of).toList()),
                new SlotItem(33, "minecraft:clay", null, 1, GameText.of("Refuse Offer"), List.of()))));
    }

    private Optional<String> click(String button) {
        return game.services().itemGuard().check(
                GuardMenus.iconItem(new GuardMenus.Icon(button, List.of()), 1), Action.MENU);
    }

    @Test
    void offUntilThePlayerWantsIt() {
        offer("0", "+2x Gold Essence", "Space Helmet");
        assertTrue(game.services().itemGuard().isEmpty());
        assertTrue(click("Refuse Offer").isEmpty());
    }

    @Test
    void refusingARareRewardTakesTwoClicks() {
        on();
        offer("5", "+2x Gold Essence", "Space Helmet");
        assertEquals(Optional.of("rare reward, Space Helmet"), click("Refuse Offer"));
        assertTrue(click("Refuse Offer").isEmpty(), "the second click goes through");
        assertEquals(List.of(Map.of("name", "Spaceman", "button", "Refuse Offer")), stopped);
        assertTrue(click("Accept Offer").isEmpty(), "Space Helmet has no price");
        assertTrue(click("Spaceman").isEmpty());
        settings.set(VisitorGuard.REFUSE, false);
        assertTrue(click("Refuse Offer").isEmpty());
    }

    @Test
    void aValuableRewardCountsAsRare() {
        on();
        game.prices().name("FLOWER", "Flowering Bouquet").lowestBin("FLOWER", 1_500_000);
        offer("5", "Flowering Bouquet");
        assertEquals(Optional.of("rare reward, Flowering Bouquet"), click("Refuse Offer"));
        settings.set(VisitorValue.RARE_MIN, 9_000_000L);
        game.warp("mini2B", "garden", "Apple", "12345678-1234-1234-1234-123456789ab1");
        offer("5", "Flowering Bouquet");
        assertTrue(click("Refuse Offer").isEmpty());
    }

    @Test
    void aVisitorWhoIsNew() {
        on();
        offer("0", "+1x Gold Essence");
        assertEquals(Optional.of("this visitor is new to you"), click("Refuse Offer"));
        assertTrue(click("Accept Offer").isEmpty(), "a first visit is worth its coins");
        settings.set(VisitorGuard.NEW, false);
        offer("0", "+1x Gold Essence");
        click("Refuse Offer");
        assertTrue(click("Refuse Offer").isEmpty());
    }

    @Test
    void acceptingALossSaysHowMuch() {
        on();
        offer("5", "+1x Gold Essence");
        assertTrue(click("Accept Offer").isEmpty(), "a few coins are no reason to stop anybody");
        settings.set(VisitorGuard.LOSS_FROM, 1L);
        String reason = click("Accept Offer").orElseThrow();
        assertEquals("costs 605 coins more than it pays", reason);
        assertTrue(click("Accept Offer").isEmpty(), "the second click goes through");
        assertTrue(click("Refuse Offer").isEmpty(), "nothing lost there");
        settings.set(VisitorGuard.LOSS_FROM, 1_000L);
        assertTrue(click("Accept Offer").isEmpty());
        settings.set(VisitorGuard.LOSS_FROM, 1L);
        assertTrue(click("Accept Offer").isPresent());
        offer("5", "+3x Gold Essence");
        assertTrue(click("Accept Offer").isEmpty(), "a profit");
    }

    @Test
    void anUnknownPriceIsNoLoss() {
        on();
        offer("5", "+1x Gold Essence", "Unheard Of Thing");
        assertTrue(click("Accept Offer").isEmpty());
        offer("5", "+20 Copper");
        assertTrue(click("Accept Offer").isEmpty());
    }

    @Test
    void afterAWarpAndInOtherMenus() {
        on();
        settings.set(VisitorGuard.LOSS_FROM, 1L);
        offer("5", "+1x Gold Essence");
        game.warp("mini2B", "garden", "Apple", "12345678-1234-1234-1234-123456789ab1");
        assertTrue(click("Accept Offer").isEmpty(), "no menu is open");
        offer("5", "+1x Gold Essence");
        assertTrue(click("Accept Offer").isPresent());
        location("hub");
        assertTrue(click("Accept Offer").isEmpty());
    }
}
