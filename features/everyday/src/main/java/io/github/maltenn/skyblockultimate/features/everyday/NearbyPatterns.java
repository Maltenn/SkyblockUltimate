package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class NearbyPatterns {
    private NearbyPatterns() {}

    /** OBSERVED suffix from SkyHanni ChumBucketHider.kt and substring from Feesh NearbyEntitiesCounter.kt. */
    static final TextPattern CHUMCAP = TextPattern.anchored("everyday.nearby.chumcap", "Chumcap Bucket",
            "^ *(?:\\[[A-Za-z+]+\\] +)?(?<owner>[A-Za-z0-9_]{1,16})'s Chumcap Bucket *$",
            "Sam's Chumcap Bucket", "Alex_7's Chumcap Bucket");
}
