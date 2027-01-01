package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import org.junit.jupiter.api.Test;

class DamageAttributesTest {
    /** The player's levels come under the product's id, so a row under another id would count for nothing. */
    @Test
    void everyRowHasTheIdOfItsProduct() {
        for (var one : DamageAttributes.all()) {
            String name = ProductNames.shardName(one.shard());
            assertEquals(one.shard(), ProductNames.shardItem(name).orElseThrow(), one.name());
        }
        assertTrue(DamageAttributes.all().stream().anyMatch(a -> a.shard().equals("SHARD_BURNINGSOUL")), "Inferno Demonlord");
    }
}
