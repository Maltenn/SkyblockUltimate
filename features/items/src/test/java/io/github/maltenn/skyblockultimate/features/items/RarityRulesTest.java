package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotBackground;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RarityRulesTest {
    private final ClientThread thread = new ClientThread();
    private final SettingsStore settings = new SettingsStore(thread);

    RarityRulesTest() {
        thread.bindToCurrentThread();
    }

    private static SkyblockItem item(String json, String... lore) {
        return ItemReader.read(ItemReader.parseJson(json), "Legendary", List.of(lore), 1).orElseThrow();
    }

    private static SkyblockItem sword(String line) {
        return item("{\"id\":\"SWORD\"}", line);
    }

    private Optional<SlotBackground> menu(SkyblockItem item) {
        return RarityRules.background(item, SlotSurface.MENU, RarityBackground.options(settings));
    }

    @Test
    void colorsOpacityAndShapes() {
        var sword = sword("LEGENDARY SWORD");
        var expected = new SlotBackground(ColorRef.token("rarity_legendary"), 115, SlotBackground.Shape.CIRCLE, false);
        assertEquals(expected, menu(sword).orElseThrow());
        assertEquals(expected, menu(sword("LEGENDARY DUNGEON SWORD")).orElseThrow());
        settings.set(RarityBackground.COLORS, "game");
        assertEquals(ColorRef.rgb(0xFFAA00), menu(sword).orElseThrow().color());
        for (var shape : SlotBackground.Shape.values()) {
            settings.set(RarityBackground.SHAPE, shape.name().toLowerCase(Locale.ROOT));
            assertEquals(shape, menu(sword).orElseThrow().shape());
        }
    }

    @Test
    void recombobulationUsesFinalRarity() {
        var upgraded = item("{\"id\":\"SWORD\",\"rarity_upgrades\":1}", "a MYTHIC SWORD a");
        assertEquals(ColorRef.token("rarity_mythic"), menu(upgraded).orElseThrow().color());
        assertTrue(menu(upgraded).orElseThrow().mark());
        settings.set(RarityBackground.RECOMB_MARK, false);
        assertFalse(menu(upgraded).orElseThrow().mark());
    }

    private static SkyblockItem boosted(String tier, String... lore) {
        return item("""
                {"id":"PET","petInfo":{"type":"RABBIT","tier":"%s","heldItem":"PET_ITEM_TIER_BOOST"}}
                """.formatted(tier), lore);
    }

    @Test
    void boostOnlyAppliesToPetData() {
        var gold = ColorRef.token("rarity_legendary");
        assertEquals(gold, menu(boosted("EPIC")).orElseThrow().color());
        assertEquals(gold, menu(boosted("EPIC", "LEGENDARY PET")).orElseThrow().color());
        var pink = ColorRef.token("rarity_mythic");
        assertEquals(pink, menu(boosted("MYTHIC")).orElseThrow().color());
        assertEquals(pink, menu(boosted("EPIC", "MYTHIC PET")).orElseThrow().color());
        settings.set(RarityBackground.PETS, false);
        assertTrue(menu(boosted("EPIC", "LEGENDARY PET")).isEmpty());
    }

    @Test
    void tiersAndMissingSignals() {
        assertTrue(menu(sword("COMMON SWORD")).isEmpty());
        settings.set(RarityBackground.MIN_RARITY, "common");
        assertEquals(ColorRef.token("rarity_common"), menu(sword("COMMON SWORD")).orElseThrow().color());
        assertTrue(menu(sword("Find a RARE drop")).isEmpty());
        assertTrue(menu(sword("ADMIN SWORD")).isEmpty());
        settings.set(RarityBackground.MIN_RARITY, "legendary");
        assertTrue(menu(sword("EPIC SWORD")).isEmpty());
        for (String tier : List.of("DIVINE", "SPECIAL", "VERY SPECIAL", "ULTIMATE")) {
            assertEquals(ColorRef.token("rarity_" + tier.toLowerCase(Locale.ROOT).replace(' ', '_')),
                    menu(sword(tier)).orElseThrow().color());
        }
    }

    @Test
    void switchesAreIndependent() {
        for (var disabled : SlotSurface.values()) {
            var toggle = switch (disabled) {
                case MENU -> RarityBackground.MENUS;
                case INVENTORY -> RarityBackground.INVENTORY;
                case HOTBAR -> RarityBackground.HOTBAR;
            };
            settings.set(toggle, false);
            for (var surface : SlotSurface.values()) {
                assertEquals(surface != disabled, RarityRules.background(sword("RARE SWORD"), surface,
                        RarityBackground.options(settings)).isPresent());
            }
            settings.reset(toggle);
        }
    }
}
