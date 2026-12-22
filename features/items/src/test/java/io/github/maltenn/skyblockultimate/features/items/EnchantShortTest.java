package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class EnchantShortTest {
    /** Every enchantment id in NotEnoughUpdates-REPO constants/enchants.json (MIT, e36b8e31). */
    private static final String IDS = """
            absorb aiming angler aqua_affinity bane_of_arthropods big_brain blast_protection blessing
            caster cayenne champion chance charm cleave compact corruption counter_strike critical cubism
            cultivating dedication delicate depth_strider divine_gift dragon_hunter efficiency ender_slayer
            execute experience expertise feast feather_falling ferocious_mana fire_aspect fire_protection
            first_strike flame fortune frail frost_walker giant_killer green_thumb growth hardened_mana
            harvesting hecatomb ice_cold impaling infinite_quiver karma knockback lapidary lethality
            life_steal looting luck_of_the_sea lure magmarizer magnet mana_steal mana_vampire overload
            paleontologist pesterminator petalfall piercing piscary power pristine projectile_protection
            prosecute prosperity protection punch quantum quick_bite reflection rejuvenate replenish
            respiration respite scavenger sharpness silk_touch small_brain smarty_pants smite smoldering
            snipe spiked_hook strong_mana sugar_rush syphon tabasco thorns thunderbolt thunderlord tidal
            titan_killer toxophilite transylvanian triple_strike true_protection turbo_cactus turbo_cane
            turbo_carrot turbo_coco turbo_melon turbo_moonflower turbo_mushrooms turbo_potato turbo_pumpkin
            turbo_rose turbo_sunflower turbo_warts turbo_wheat ultimate_bank ultimate_bobbin_time
            ultimate_chimera ultimate_combo ultimate_duplex ultimate_fatal_tempo ultimate_first_impression
            ultimate_flash ultimate_flowstate ultimate_habanero_tactics ultimate_inferno
            ultimate_last_stand ultimate_legion ultimate_missile ultimate_no_pain_no_gain
            ultimate_one_for_all ultimate_refrigerate ultimate_reiterate ultimate_rend ultimate_soul_eater
            ultimate_sunset ultimate_swarm ultimate_the_one ultimate_wisdom ultimate_wise vampirism
            venomous vicious
            """;

    @Test
    void everyEnchantmentKeepsItsOwnShortForm() {
        var seen = new HashMap<String, String>();
        String[] ids = IDS.strip().split("\\s+");
        assertEquals(144, ids.length);
        for (String id : ids) {
            String label = EnchantShort.of(id);
            assertFalse(label.isEmpty(), id);
            assertTrue(label.length() <= 3, id + " " + label);
            assertNull(seen.put(label.toLowerCase(Locale.ROOT), id), label + " for " + id);
        }
    }

    @Test
    void menuNamesGiveTheSameAsIds() {
        assertEquals("Wse", EnchantShort.of("Ultimate Wise"));
        assertEquals("Wse", EnchantShort.of("ultimate_wise"));
        assertEquals("TWh", EnchantShort.of("Turbo-Wheat"));
        assertEquals("TWh", EnchantShort.of("turbo_wheat"));
        assertEquals("DT", EnchantShort.of("Dragon Tracer"));
        assertEquals("DT", EnchantShort.of("aiming"));
        assertEquals("Sha", EnchantShort.of("Sharpness"));
        assertEquals("FS", EnchantShort.of("First Strike"));
        assertEquals("", EnchantShort.of(""));
    }
}
