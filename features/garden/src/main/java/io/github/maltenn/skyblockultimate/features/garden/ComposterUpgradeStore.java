package io.github.maltenn.skyblockultimate.features.garden;

import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.ComposterUpgradeSheet.*;

record ComposterUpgradeStore(Store store) {
    interface Store {
        Optional<String> label(String key);
        void setLabel(String key, String value);
    }

    ComposterUpgradeSheet load() {
        var entries = new EnumMap<Upgrade, Entry>(Upgrade.class);
        for (var key : Upgrade.values()) {
            store.label(key.name()).flatMap(ComposterUpgradeStore::decode).ifPresent(e -> entries.put(key, e));
        }
        return new ComposterUpgradeSheet(entries);
    }

    void save(ComposterUpgradeSheet sheet) {
        sheet.entries().forEach((key, entry) -> {
            // The item grammar excludes the separator.
            var label = new StringJoiner("|").add("v1").add(Integer.toString(entry.level()));
            entry.cost().ifPresent(cost -> {
                label.add(Long.toString(cost.brass()));
                cost.parts().forEach(p -> label.add(p.name()).add(Long.toString(p.amount())));
            });
            store.setLabel(key.name(), label.toString());
        });
    }

    private static Optional<Entry> decode(String label) {
        String[] fields = label.split("\\|", -1);
        if (fields.length < 2 || !fields[0].equals("v1")) return Optional.empty();
        try {
            int level = Integer.parseInt(fields[1]);
            if (level < 0 || level > 25) return Optional.empty();
            Optional<Cost> cost = Optional.empty();
            if (fields.length > 2) {
                if (level == 25 || fields.length % 2 == 0) return Optional.empty();
                long brass = Long.parseLong(fields[2]);
                if (brass < 0 || brass == 0 && fields.length == 3) return Optional.empty();
                var parts = new ArrayList<Part>();
                for (int i = 3; i < fields.length; i += 2) {
                    long amount = Long.parseLong(fields[i + 1]);
                    if (fields[i].isBlank() || amount <= 0) return Optional.empty();
                    parts.add(new Part(fields[i], amount));
                }
                cost = Optional.of(new Cost(brass, parts));
            }
            return Optional.of(new Entry(-1, List.of(), level, cost, false));
        } catch (NumberFormatException invalid) {
            return Optional.empty();
        }
    }
}
