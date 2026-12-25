package io.github.maltenn.skyblockultimate.api.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Names from the Bazaar recordings and SkyHanni's tests, ids from NotEnoughUpdates-REPO. */
class ProductNamesTest {
    @Test void renamedEnchantmentsKeepTheirId() {
        Map.of("Looting", "looting_new", "Vivacious Vitality", "ferocious_mana", "Turbo-Cacti", "turbo_cactus",
                "Triple-Strike", "triple_strike", "Bobbin' Time", "ultimate_bobbin_time", "Duplex", "ultimate_reiterate",
                "Ultimate Wise", "ultimate_wise", "One For All", "ultimate_one_for_all", "Sharpness", "sharpness",
                "Turbo-Warts", "turbo_warts").forEach((name, id) -> assertEquals(id, ProductNames.enchantment(name)));
    }

    @Test void guessesBooksAndShards() {
        Map.of("Nessie Shard", "SHARD_NESSIE", "Bogged Shard", "SHARD_SEA_ARCHER",
                "Looting V", "ENCHANTMENT_LOOTING_NEW_5", "Drain 4", "ENCHANTMENT_SYPHON_4",
                "Enchanted Book (Fatal Tempo I)", "ENCHANTMENT_ULTIMATE_FATAL_TEMPO_1")
                .forEach((name, id) -> assertEquals(Optional.of(id), ProductNames.guess(name)));
        for (String other : new String[] {"Coal", "", "V", "Enchanted Ender Pearl", "Hyperion XII"})
            assertEquals(Optional.empty(), ProductNames.guess(other));
    }

    @Test void namesAnIdAsTheGameDoes() {
        assertEquals("Drain", ProductNames.enchantmentName("SYPHON"));
        assertEquals("Looting", ProductNames.enchantmentName("looting_new"));
        assertEquals("Duplex", ProductNames.enchantmentName("ultimate_reiterate"));
        assertEquals("Ultimate Wise", ProductNames.enchantmentName("ultimate_wise"));
        assertEquals("Bogged Shard", ProductNames.shardName("SHARD_SEA_ARCHER"));
        assertEquals("Water Snake Shard", ProductNames.shardName("SHARD_WATER_SNAKE"));
    }
}
