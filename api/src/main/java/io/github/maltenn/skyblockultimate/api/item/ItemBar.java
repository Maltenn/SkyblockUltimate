package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Vanilla durability bar, with a fraction remaining and a 24-bit colour. */
@Experimental
public record ItemBar(float fill, int rgb) {
    public ItemBar {
        if (!(fill >= 0 && fill <= 1) || (rgb & 0xFF000000) != 0) {
            throw new IllegalArgumentException("Expected a fraction in [0,1] and RGB");
        }
    }
}
