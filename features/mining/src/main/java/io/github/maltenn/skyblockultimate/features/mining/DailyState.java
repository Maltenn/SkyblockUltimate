package io.github.maltenn.skyblockultimate.features.mining;

import java.util.HashSet;
import java.util.Set;

record DailyState(Set<String> met, boolean talisman, long lastKingDay, long lastCultStart) {
    static final DailyState EMPTY = new DailyState(Set.of(), false, Long.MIN_VALUE, Long.MIN_VALUE);

    DailyState {
        met = talisman ? Set.copyOf(KingRotation.KINGS) : Set.copyOf(met);
    }

    String save() {
        return talisman + ":" + lastKingDay + ":" + lastCultStart + ":" + String.join(",", met);
    }

    static DailyState restore(String saved) {
        String[] fields = saved.split(":", -1);
        if (fields.length != 4 || !(fields[0].equals("true") || fields[0].equals("false"))) return EMPTY;
        try {
            Set<String> kings = new HashSet<>();
            for (String name : fields[3].split(",")) {
                if (KingRotation.KINGS.contains(name)) kings.add(name);
            }
            return new DailyState(kings, Boolean.parseBoolean(fields[0]),
                    Long.parseLong(fields[1]), Long.parseLong(fields[2]));
        } catch (NumberFormatException invalid) {
            return EMPTY;
        }
    }
}
