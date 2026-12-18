package io.github.maltenn.skyblockultimate.features.mining;

enum WormKind {
    WORM, SCATHA;

    String id() {
        return this == WORM ? "worm" : "scatha";
    }

    String title() {
        return this == WORM ? "Worm" : "Scatha!";
    }
}
