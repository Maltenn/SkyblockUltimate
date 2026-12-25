package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.price.ProductNames;

final class ShardIds {
    private ShardIds() {}

    static String productId(String name) {
        return ProductNames.shard(name);
    }
}
