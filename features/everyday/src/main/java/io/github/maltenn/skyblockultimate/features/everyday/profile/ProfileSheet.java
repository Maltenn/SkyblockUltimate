package io.github.maltenn.skyblockultimate.features.everyday.profile;

import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import java.util.*;
import io.github.maltenn.skyblockultimate.features.everyday.profile.SkillReaders.Skill;

record ProfileSheet(int v, String key, String name, String mode, long seen, Map<String, Row> rows,
                    Map<String, Skill> skills, long worth, long sackTotal) {
    enum Page { OVERVIEW, SKILLS, COMBAT, GEAR, WARDROBE, INVENTORY, SACKS, PROFILES, NETWORTH, MUSEUM, BESTIARY, GARDEN, MINIONS, COLLECTIONS;

        /** Its tab: the first nine along the top, the rest beside Close. */
        int slot() { return ordinal() < 9 ? ordinal() : List.of(46, 47, 51, 52, 53).get(ordinal() - 9); }

        static Optional<Page> at(int slot) { return Arrays.stream(values()).filter(p -> p.slot() == slot).findFirst(); }
    }

    record Row(Page page, String name, String icon, int count, List<String> lore, long worth,
               long seen, String source) {
        Row {
            Objects.requireNonNull(page);
            Objects.requireNonNull(name);
            Objects.requireNonNull(icon);
            Objects.requireNonNull(source);
            lore = List.copyOf(lore);
            if (count < 1 || page == Page.PROFILES) throw new IllegalArgumentException();
        }

        /** Nothing a summary leaves out. */
        private boolean small() {
            return switch (page) {
                case OVERVIEW, COMBAT, SKILLS -> true;
                case MUSEUM, BESTIARY, GARDEN, MINIONS, COLLECTIONS -> lore.size() < 2;
                case GEAR -> count == 1 && lore.isEmpty() && worth == 0;
                default -> false;
            };
        }
    }

    ProfileSheet {
        if (v != 1) throw new IllegalArgumentException();
        Objects.requireNonNull(key);
        Objects.requireNonNull(name);
        Objects.requireNonNull(mode);
        rows = Map.copyOf(rows);
        skills = Map.copyOf(skills);
        for (var e : rows.entrySet()) {
            if (e.getValue().page == Page.INVENTORY) Objects.checkIndex(Integer.parseInt(e.getKey()), 36);
        }
    }

    static ProfileSheet empty(String key, String name) {
        return new ProfileSheet(1, key, name, "", 0, Map.of(), Map.of(), 0, 0);
    }

    /** Known by name only, until the join line with the ID arrives. */
    boolean provisional() { return !key.isBlank() && Profiles.uuid(key).equals(name); }

    String label() { return label(""); }

    /** @param other what tells it from another one of its name, see {@link ProfileBook#others} */
    String label(String other) {
        return (key.startsWith("alpha-") ? "Alpha " : "") + name + other + " · " + (mode.isBlank() ? "Normal" : mode);
    }

    ProfileSheet summary() {
        if (sackTotal == 0 && rows.values().stream().allMatch(Row::small)) return this;
        var small = new HashMap<String, Row>();
        rows.forEach((id, row) -> {
            switch (row.page) {
                case OVERVIEW, COMBAT, SKILLS -> small.put(id, row);
                case MUSEUM, BESTIARY, GARDEN, MINIONS, COLLECTIONS -> small.put(id, row.small() ? row : new Row(row.page, row.name, row.icon, 1,
                        row.lore.subList(0, 1), 0, row.seen, row.source));
                case GEAR -> small.put(id, new Row(row.page, row.name, row.icon, 1, List.of(), 0, row.seen, row.source));
                default -> { }
            }
        });
        return new ProfileSheet(v, key, name, mode, seen, small, skills, worth, 0);
    }
}
