package io.github.maltenn.skyblockultimate.features.garden;

import java.util.OptionalDouble;

/** Compare only the blocks between two readings of the same counter. */
final class DropsPerBlock {
    private String identity;
    private String crop;
    private long first, last, start, end;

    void block(String name) {
        if (!name.equals(crop)) identity = null;
    }

    void counter(String toolIdentity, String toolCrop, long value, long blocksSoFar) {
        if (!toolIdentity.equals(identity) || !toolCrop.equals(crop) || value < last || blocksSoFar < end) {
            identity = toolIdentity;
            crop = toolCrop;
            first = value;
            start = blocksSoFar;
        }
        last = value;
        end = blocksSoFar;
    }

    OptionalDouble ratio() {
        return identity != null && end - start >= 50
                ? OptionalDouble.of((double) (last - first) / (end - start)) : OptionalDouble.empty();
    }
}
