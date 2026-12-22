package io.github.maltenn.skyblockultimate.features.garden;

import java.util.List;

record DnaPlan(List<Swap> swaps) {
    record Swap(int first, int second) {}

    DnaPlan {
        swaps = List.copyOf(swaps);
    }

    int swapsLeft() {
        return swaps.size();
    }
}
