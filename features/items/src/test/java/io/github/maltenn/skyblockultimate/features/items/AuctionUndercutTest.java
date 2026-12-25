package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AuctionUndercutTest {
    @TempDir
    Path folder;
    private ReplayHarness harness;
    private Settings settings;
    private Instant now = Instant.EPOCH;

    @BeforeEach
    void start() {
        harness = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = harness.kernel().services().get(Settings.class);
        harness.prices().lowestBin("GEM", 1000).averageBin("GEM", 1000, 1500);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private Size open(String type, String... ids) {
        Menu menu = new Menu(type, type, Optional.empty(), 54, List.of());
        harness.kernel().events().post(new MenuChanged(Optional.of(menu), Optional.empty()));
        List<SkyblockItem> items = java.util.Arrays.stream(ids).map(id ->
                ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), "Gem", List.of(), 64)
                        .orElseThrow()).toList();
        return harness.services().menuPanels().update(new MenuContents(Optional.of(menu), items),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
    }

    private void close() {
        harness.kernel().events().post(new MenuChanged(Optional.empty(), Optional.empty()));
    }

    private String sign() {
        return harness.services().signSuggestions().suggest(List.of("", "", "", ""))
                .map(answer -> answer.label() + "/" + answer.text()).orElse("");
    }

    @Test
    void stackValuesAndGracePeriod() {
        assertTrue(open("create_bin_auction", "GEM").width() > 0);
        var values = harness.session().values();
        assertEquals(63_900L, values.get(AuctionUndercut.PRICE).orElseThrow());
        assertEquals(64_000L, values.get(AuctionUndercut.LOWEST_BIN).orElseThrow());
        assertEquals(63_261L, values.get(AuctionUndercut.NET).orElseThrow());
        assertEquals("low_outlier", values.get(AuctionUndercut.FLAG).orElseThrow());
        now = now.plusSeconds(60);
        close();
        assertTrue(values.get(AuctionUndercut.PRICE).isEmpty());
        assertTrue(values.get(AuctionUndercut.LOWEST_BIN).isEmpty());
        assertTrue(values.get(AuctionUndercut.NET).isEmpty());
        assertTrue(values.get(AuctionUndercut.FLAG).isEmpty());
        now = now.plusSeconds(29);
        assertEquals("List for 63.9k/63900", sign());
        now = now.plusSeconds(1);
        assertEquals("", sign());
    }

    @Test
    void classicAndHiddenFees() {
        settings.set(AuctionUndercut.FEES, false);
        assertTrue(open("create_auction", "GEM").width() > 0);
        assertEquals("Start at 63.9k/63900", sign());
        assertEquals(60_705L, harness.session().values().get(AuctionUndercut.NET).orElseThrow());
        close();
        assertEquals(Size.ZERO, open("auction_house", "GEM"));
        assertEquals("", sign());
    }

    @Test
    void independentSwitches() {
        settings.set(AuctionUndercut.PANEL, false);
        assertEquals(Size.ZERO, open("create_bin_auction", "GEM"));
        close();
        assertEquals("List for 63.9k/63900", sign());
        settings.set(AuctionUndercut.SIGN, false);
        assertEquals("", sign());
    }

    @Test
    void noItemAmbiguityOrBazaar() {
        assertEquals(Size.ZERO, open("create_bin_auction"));
        assertEquals(Size.ZERO, open("create_bin_auction", "GEM", "OTHER"));
        harness.prices().bazaar("OTHER", 20, 19);
        assertTrue(open("create_bin_auction", "OTHER").width() > 0);
        assertEquals("bazaar_item", harness.session().values().get(AuctionUndercut.FLAG).orElseThrow());
        assertTrue(harness.session().values().get(AuctionUndercut.PRICE).isEmpty());
        assertEquals("", sign());
    }

    @Test
    void warpDropsSuggestion() {
        open("create_bin_auction", "GEM");
        close();
        harness.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "garden", null));
        assertEquals("", sign());
    }

    private String typed(String text) {
        return harness.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.SIGN, text,
                List.of(text, "", "", ""), 0)).map(TextInputs.Hint::label).orElse("");
    }

    @Test
    void aTypedPriceShowsWhatIsKept() {
        assertEquals("", typed("5000000"));
        open("create_bin_auction", "GEM");
        close();
        assertEquals("You keep 4.9M · fee to list 50k", typed("5000000"));
        assertEquals("You keep more at 9,999,999", typed("10,050,000"));
        assertEquals("", typed("336"));
        assertEquals("", typed("5m"));
        assertEquals("", typed("99999999999"));
        settings.set(AuctionUndercut.FEES, false);
        assertEquals("", typed("5000000"));
        settings.set(AuctionUndercut.FEES, true);
        open("create_auction", "UNPRICED");
        close();
        assertEquals("", sign());
        assertEquals("You keep 4.7M · fee to list 250k", typed("5000000"));
        now = now.plusSeconds(30);
        assertEquals("", typed("5000000"));
    }

    @Test
    void feeCommand() {
        assertTrue(harness.services().modCommands().run("fee 12.5m").toString().contains("12,125,000"));
    }
}
