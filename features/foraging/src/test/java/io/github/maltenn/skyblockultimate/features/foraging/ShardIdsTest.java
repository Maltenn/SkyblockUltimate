package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.ShardIds.productId;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ShardIdsTest {
    @Test void products() {
        assertEquals("SHARD_BIRRIES", productId("Birries"));
        assertEquals("SHARD_WATER_SNAKE", productId(" Water   Snake "));
        assertEquals("SHARD_CINDER_BAT", productId("cinderbat"));
        assertEquals("SHARD_ENDSTONE_PROTECTOR", productId("End Stone Protector"));
        assertEquals("SHARD_WITHER_SPECTER", productId("Wither Spectre"));
        assertEquals("SHARD_SEA_EMPEROR", productId("Loch Emperor"));
        assertEquals("SHARD_BARBARIAN_DUKE_X", productId("Barbarian Duke X"));
        assertEquals("SHARD_HUNTERS_FIREFLY", productId("Hunter's Fire-fly"));
        assertEquals("SHARD_PACKRAT_SKULL", productId("Packrat"));
        assertEquals("SHARD_SEA_ARCHER", productId("Bogged"));
        assertEquals("SHARD_BURNINGSOUL", productId("Inferno Demonlord"));
        assertEquals("SHARD_NIGHT_SQUID", productId("Inkling"));
        assertEquals("SHARD_PEST", productId("Field Mouse"));
        assertEquals("SHARD_TERMITE", productId("Earthworm"));
        assertEquals("SHARD_CROPEETLE", productId("Beetle"));
    }
}
