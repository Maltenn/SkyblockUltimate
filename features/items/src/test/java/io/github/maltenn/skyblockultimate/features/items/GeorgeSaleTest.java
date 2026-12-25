package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.GeorgeOfferTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GeorgeSaleTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Settings settings;
    private final SkyblockItem bee = pet("BEE", "");
    private final List<Map<String, Object>> seen = new ArrayList<>();
    private final List<Map<String, Object>> changed = new ArrayList<>();
    private final List<Map<String, Object>> better = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        game.prices().lowestBin("BEE;0", 1200).averageBin("BEE;0", 1000, 800);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        var triggers = game.services().triggers();
        triggers.listen(Id.of("items.george_offer_seen"), seen::add);
        triggers.listen(Id.of("items.george_price_changed"), changed::add);
        triggers.listen(Id.of("items.george_better"), better::add);
    }

    private String panel(MenuContents contents) {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(180, 90);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private List<String> lines(SkyblockItem item) {
        return game.services().tooltips().lines(item).stream().map(TooltipLine::text)
                .filter(line -> line.contains("George")).toList();
    }

    @Test
    void remembersAcrossOpensAndClearsValues() {
        var contents = menu("Offer Pets", "2k coins", bee);
        assertTrue(lines(bee).isEmpty());
        settings.set(GeorgeSale.SHOW_UNKNOWN, true);
        assertEquals(List.of("George: unknown, offer one to learn"), lines(bee));
        assertTrue(panel(contents).contains("George"));
        panel(contents);
        assertEquals(List.of(Map.of("pet", "BEE;0", "coins", 2000L, "known_before", false)), seen);
        assertEquals(List.of("George 2k · AH net 990 · George +1k"), lines(bee));
        var values = game.session().values();
        assertEquals(990L, values.get(GeorgeSale.AH_NET).orElseThrow());
        assertEquals(1010L, values.get(GeorgeSale.GAIN).orElseThrow());
        assertEquals("george", values.get(GeorgeSale.BEST).orElseThrow());
        panel(menu("Offer Pets", "3000 coins", bee));
        assertEquals(2, seen.size());
        assertEquals(List.of(Map.of("pet", "BEE;0", "old", 2000L, "new", 3000L)), changed);
        assertEquals(1, better.size());
        assertEquals(1L, values.get(GeorgeSale.KNOWN).orElseThrow());
        game.kernel().events().post(new MenuChanged(Optional.empty(), contents.menu()));
        assertTrue(values.get(GeorgeSale.OFFER).isEmpty());
        assertTrue(values.get(GeorgeSale.AH_NET).isEmpty());
        assertTrue(values.get(GeorgeSale.GAIN).isEmpty());
        assertTrue(values.get(GeorgeSale.BEST).isEmpty());
        assertTrue(values.get(GeorgeSale.KNOWN).isEmpty());
        assertTrue(lines(bee).getFirst().contains("George 3k"));
        panel(menu("Offer Pets", "3000 coins", bee));
        assertEquals(2, better.size());
        assertEquals(true, seen.getLast().get("known_before"));
        assertEquals(1, changed.size());
        settings.set(Setting.toggle("items.george.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(GeorgeSale.OFFER).isEmpty());
        assertTrue(values.get(GeorgeSale.KNOWN).isEmpty());
        assertTrue(lines(bee).isEmpty());
    }

    @Test
    void hiddenPanelStillLearnsAndLevelledCanHideComparison() {
        settings.set(GeorgeSale.PANEL, false);
        assertFalse(panel(menu("Offer Pets", "2000 coins", bee)).contains("George"));
        assertEquals(1, seen.size());
        var levelled = pet("BEE", ",\"exp\":42,\"heldItem\":\"BOOST\",\"skin\":\"SUN\"");
        game.prices().lowestBin("PET_SKIN_SUN", 500);
        var text = lines(levelled);
        assertTrue(text.getFirst().contains("any level"));
        assertTrue(text.contains("Held item: Boost not in George's price"));
        assertTrue(text.contains("Skin: Sun (500) not in George's price"));
        settings.set(GeorgeSale.LEVELLED, false);
        settings.set(GeorgeSale.EXTRAS, false);
        assertEquals(List.of("George 2k"), lines(levelled));
        settings.set(GeorgeSale.TOOLTIP, false);
        assertTrue(lines(bee).isEmpty());
    }

    @Test
    void ranksSnapshotBySignedGain() {
        var bat = pet("BAT", "");
        game.prices().lowestBin("BAT;0", 5000);
        assertFalse(panel(menu("Pets", "2k coins", bee)).contains("George"));
        assertTrue(seen.isEmpty());
        panel(menu("Offer Pets", "2000 coins", bee));
        panel(menu("Offer Pets", "1000 coins", bat));
        game.kernel().events().post(new InventorySnapshot(Map.of(0, bat, 1, pet("CAT", ""), 2, bee)));
        settings.set(GeorgeSale.ROWS, 2L);
        var text = panel(menu("Offer Pets", ""));
        assertTrue(text.contains("BEE") && text.indexOf("BEE") < text.indexOf("BAT"), text);
        assertTrue(text.contains("+1 more"), text);
        assertFalse(text.contains("CAT"));
        settings.set(GeorgeSale.ROWS, 3L);
        text = panel(menu("Offer Pets", ""));
        assertTrue(text.indexOf("CAT") > text.indexOf("BAT") && text.contains("unknown"), text);
    }

    @Test
    void listsThePetsForTaming() {
        var egg = new MenuItem(41, "minecraft:ghast_spawn_egg", Optional.empty(), 1, "Pet Collector",
                List.of("Needed pets:", "  Mythic Enderman", "  Legendary Black Cat", "  Common Bee", "  Rare Frost Wisp"));
        var contents = new MenuContents(Optional.of(new Menu("unknown", "Offer Pets", Optional.empty(), 54, List.of(egg))),
                List.of());
        game.prices().lowestBin("ENDERMAN;5", 9_000_000).lowestBin("ENDERMAN;4", 7_000_000).lowestBin("BLACK_CAT;4", 20_000_000);
        game.kernel().events().post(new InventorySnapshot(Map.of(0, bee)));
        String text = panel(contents);
        assertTrue(text.contains("Taming 60") && text.contains("Common Bee") && text.contains("Owned"), text);
        assertTrue(text.indexOf("Mythic Enderman") < text.indexOf("Legendary Black Cat"), "cheapest first: " + text);
        assertTrue(text.contains("None sold"), text);
        assertEquals(29_000_000L, game.session().values().get(GeorgeSale.TAMING_COST).orElseThrow());

        var wanted = GeorgeWanted.read(contents.menu().orElseThrow(), List.of(), game.prices());
        var rows = new ArrayList<Element>();
        var parts = new IdentityHashMap<Element, PanelPart>();
        wanted.show(rows, parts);
        var enderman = parts.values().stream().filter(p -> p.tip().orElseThrow().name().equals("Mythic Enderman")).findFirst().orElseThrow();
        assertEquals("ahs ] Enderman", enderman.click().orElseThrow().command());
        assertEquals("Legendary costs 7M, then Kat", enderman.tip().orElseThrow().lore().getFirst());
        // No auctions on Ironman, so no prices and nothing to click.
        game.prices().valuation(Valuation.NPC);
        var alone = GeorgeWanted.read(contents.menu().orElseThrow(), List.of(), game.prices());
        parts.clear();
        alone.show(new ArrayList<>(), parts);
        assertTrue(parts.isEmpty());
        assertEquals(0, alone.cost());
        game.prices().valuation(Valuation.MARKET);
        settings.set(GeorgeSale.TAMING, false);
        assertFalse(panel(contents).contains("Taming 60"));
    }
}
