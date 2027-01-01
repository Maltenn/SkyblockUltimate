package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.*;

/**
 * What a contest with one of your crops still needs in its last minutes. Only what was read for certain and can be
 * done right now: a full Vacuum Bag for Phillip, and the spray on the plot you stand on.
 */
final class ContestPrep {
    static final ValueKey<String> MISSING = ValueKey.of("garden.contest_missing", String.class);

    private ContestPrep() {}

    /** @param spray the tab list's Spray line, @param crops the player's crops in the contest */
    static String missing(ValueReader values, Optional<String> spray, InventorySnapshot inventory, List<String> crops) {
        if (values.get(SkyblockValues.GUEST).orElse(false)) return "";
        var missing = new ArrayList<String>();
        if (values.get(VacuumTracker.READY).orElse(false)) {
            values.get(VacuumTracker.PESTS).ifPresent(n -> missing.add("Hand in " + Math.min(n, VacuumBag.LIMIT) + " " + Plural.of(n, "pest")));
        }
        var materials = crops.stream().map(SprayTable::materialForCrop).flatMap(Optional::stream).distinct().toList();
        if (!materials.isEmpty() && inventory != null && unsprayed(values, spray, materials)
                && inventory.slots().values().stream().anyMatch(item -> SprayTable.isSprayonator(item.id()))) {
            missing.add((missing.isEmpty() ? "Spray " : "spray ") + String.join(" or ", materials));
        }
        return String.join(", ", missing);
    }

    private static boolean unsprayed(ValueReader values, Optional<String> spray, List<String> materials) {
        if (!SprayPatterns.PLOT.compiled().matcher(values.get(SkyblockValues.AREA).orElse("")).matches()) return false;
        if (values.get(Sprays.SPRAY_MATERIAL).filter(m -> has(materials, m)).isPresent()) return false;
        var line = SprayPatterns.SPRAY.compiled().matcher(spray.orElse(""));
        if (!line.matches()) return false;
        String now = line.group("material");
        // Any other word is one we do not know, and says nothing.
        return now.equals("None") || SprayTable.idForMaterial(now).isPresent() && !has(materials, now);
    }

    private static boolean has(List<String> materials, String material) {
        return materials.stream().anyMatch(material::equalsIgnoreCase);
    }
}
