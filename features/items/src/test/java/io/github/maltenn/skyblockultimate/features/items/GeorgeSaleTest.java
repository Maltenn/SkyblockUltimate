package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.GeorgeOfferTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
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
        assertEquals(List.of("George: unknown until you offer one"), lines(bee));
        assertTrue(panel(contents).contains("George"));
        panel(contents);
        assertEquals(List.of(Map.of("pet", "BEE;0", "coins", 2000L, "known_before", false)), seen);
        assertEquals(List.of("George 2k · AH after fees 990 · George +1k"), lines(bee));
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
        settings.set(GeorgeSale.ROWS, 1L);
        var text = panel(menu("Offer Pets", ""));
        assertTrue(text.contains("BEE") && text.contains("+2 more"), text);
        assertFalse(text.contains("BAT") || text.contains("CAT"));
        settings.set(GeorgeSale.ROWS, 2L);
        text = panel(menu("Offer Pets", ""));
        assertFalse(text.contains("more"), "the last one fits where the line about it would stand: " + text);
        assertTrue(text.indexOf("BEE") < text.indexOf("BAT"), text);
        assertTrue(text.indexOf("CAT") > text.indexOf("BAT") && text.contains("unknown"), text);
    }

    @Test
    void onIronmanOnlyGeorgeBuys() {
        assertTrue(panel(menu("Offer Pets", "500 coins", bee)).contains("AH after fees"));
        game.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        assertEquals(List.of("George 500"), lines(bee));
        assertTrue(game.session().values().get(GeorgeSale.GAIN).orElse(0L) >= 0);
    }

    @Test
    void aTrainedPetIsComparedWithTrainedOnes() {
        panel(menu("Offer Pets", "2000 coins", bee));
        var trained = pet("BEE", ",\"exp\":30000000,\"skin\":\"SUN\"");
        assertTrue(lines(trained).getFirst().contains("any level"));
        game.prices().lowestBin("BEE;0+100", 900_000).lowestBin("BEE;0@SUN+100", 5_000_000);
        String text = lines(trained).getFirst();
        assertFalse(text.contains("any level"), text);
        assertTrue(text.contains("AH after fees 891k"), text);
    }
}
