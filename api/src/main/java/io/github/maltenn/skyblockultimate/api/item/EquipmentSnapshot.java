package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.Map;

/** Menu observations in the current equipment context. Missing keys are unknown, empty ids confirmed empty.
 * A restored reading and the first menu after a connection change are baselines. */
@Experimental
public record EquipmentSnapshot(Map<String, String> ids, boolean baseline) {
    public static final ValueKey<EquipmentSnapshot> KEY = ValueKey.of("items.equipment_snapshot", EquipmentSnapshot.class);

    public EquipmentSnapshot {
        ids = Map.copyOf(ids);
    }
}
