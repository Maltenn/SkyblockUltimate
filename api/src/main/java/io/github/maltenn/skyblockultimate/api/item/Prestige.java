package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/** The next tier and the ingredients consumed to reach it. */
@Experimental
public record Prestige(String nextId, List<UpgradeCost> costs) {
    public Prestige {
        costs = List.copyOf(costs);
    }
}
