package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.features.items.BazaarKey.Jump;
import io.github.maltenn.skyblockultimate.features.items.BazaarKey.Kind;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BazaarKeyTest {
    private final FixedPrices prices = new FixedPrices().name("ENCHANTED_DIAMOND", "Enchanted Diamond")
            .bazaar("ENCHANTED_DIAMOND", 170, 160).name("HYPERION", "Hyperion").lowestBin("HYPERION", 9e8)
            .name("ESSENCE_WITHER", "Wither Essence").bazaar("ESSENCE_WITHER", 4000, 3500);

    private static SkyblockItem item(Map<String, Object> data, String name, String... lore) {
        return ItemReader.read(data, name, List.of(lore), 1).orElseThrow();
    }

    private Jump press(SkyblockItem item) {
        return press(item, "", "hub", true);
    }

    private Jump press(SkyblockItem item, String mode, String island, boolean auction) {
        return BazaarKey.resolve(new ItemKeyPressed("bazaar", Optional.of(item), item.name(), item.lore(),
                Optional.of("Menu")), prices, mode, island, auction);
    }

    private Jump icon(String name) {
        return BazaarKey.resolve(new ItemKeyPressed("bazaar", Optional.empty(), name, List.of(), Optional.of("Menu")),
                prices, "", "hub", true);
    }

    private static Jump command(String text) {
        return new Jump(Kind.COMMAND, text);
    }

    @Test
    void productsGoToTheBazaarAndTheRestToTheAuctions() {
        assertEquals(command("bz Enchanted Diamond"),
                press(item(Map.of("id", "ENCHANTED_DIAMOND"), "Enchanted Diamond")));
        var blade = item(Map.of("id", "HYPERION", "modifier", "heroic"), "Heroic Hyperion ✪✪✪");
        assertEquals(command("auctionsearch Hyperion"), press(blade));
        assertEquals(new Jump(Kind.MESSAGE, "Not sold at the Bazaar"), press(blade, "", "hub", false));
        assertEquals(Kind.MESSAGE, press(item(Map.of("id", "NOTHING"), "Nothing")).kind());
    }

    @Test
    void booksPetsAndShards() {
        prices.bazaar("ENCHANTMENT_TURBO_CANE_4", 10, 8).bazaar("ENCHANTMENT_ULTIMATE_WISE_5", 10, 8)
                .lowestBin("BLACK_CAT;4", 5e6).name("SHARD_NESSIE", "Nessie Shard").bazaar("SHARD_NESSIE", 3, 2);
        assertEquals(command("bz Turbo-Cane IV"), press(item(Map.of("id", "ENCHANTED_BOOK", "enchantments",
                Map.of("turbo_cane", 4)), "Enchanted Book", "Turbo-Cane IV", "Grants more.")));
        assertEquals(command("bz Wise V"), press(item(Map.of("id", "ENCHANTED_BOOK", "enchantments",
                Map.of("ultimate_wise", 5)), "Enchanted Book")));
        assertEquals(command("bz Ultimate Wise V"), press(item(Map.of("id", "ENCHANTED_BOOK", "enchantments",
                Map.of("ultimate_wise", 5)), "Enchanted Book", "Ultimate Wise V")));
        assertEquals(command("auctionsearch Black Cat"), press(item(Map.of("id", "PET", "petInfo",
                "{\"type\":\"BLACK_CAT\",\"tier\":\"LEGENDARY\",\"exp\":0}"), "[Lvl 1] Black Cat")));
        assertEquals(command("bz Nessie Shard"), press(item(Map.of("id", "ATTRIBUTE_SHARD"), "Nessie Shard")));
    }

    @Test
    void iconsCountOnlyWhenTheyNameAnItem() {
        assertEquals(command("bz Wither Essence"), icon("BUY Wither Essence"));
        assertEquals(command("bz Enchanted Diamond"), icon("Enchanted Diamond x64"));
        assertEquals(Kind.NONE, icon("Go Back").kind());
        assertEquals(Kind.NONE, icon("").kind());
        assertEquals(Kind.NONE, press(item(Map.of("id", "SKYBLOCK_MENU"), "SkyBlock Menu (Click)")).kind());
    }

    @Test
    void profilesWithoutTradingAndRunsNeverSend() {
        var diamond = item(Map.of("id", "ENCHANTED_DIAMOND"), "Enchanted Diamond");
        assertEquals(new Jump(Kind.RECIPE, "No Bazaar on Ironman"), press(diamond, "Ironman", "hub", true));
        assertEquals(Kind.MESSAGE, press(diamond, "", "dungeon", true).kind());
        assertEquals(Kind.MESSAGE, press(diamond, "", "kuudra", true).kind());
    }

    @Test
    void oneCommandWhateverTheNameHolds() {
        prices.name("TRICK", "Trick; /pay && me §cnow").bazaar("TRICK", 5, 4);
        assertEquals(command("bz Trick pay  me cnow"), press(item(Map.of("id", "TRICK"), "Trick")));
    }
}
