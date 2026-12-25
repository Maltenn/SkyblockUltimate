package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.*;

final class CompactorReading {
    private CompactorReading() {}

    enum Kind { COMPACTOR, DELETOR }
    enum Status { ON, OFF, UNKNOWN }

    record Entry(int slot, String skyblockId) {}
    /**
     * @param skill for the compactor of one skill, which keeps its contents in its menu and not on the item; else empty
     * @param hint what is still missing to know the contents, or empty
     */
    record Device(Kind kind, String skill, int tier, List<Entry> entries, Status status, OptionalInt capacity,
                  String hint) {
        Device {
            entries = List.copyOf(entries);
        }

        Device(Kind kind, int tier, List<Entry> entries, Status status, OptionalInt capacity) {
            this(kind, "", tier, entries, status, capacity, "");
        }

        boolean ofSkill() {
            return !skill.isEmpty();
        }

        String title() {
            return (ofSkill() ? words(skill) + " " : "") + words(kind.name()) + " " + tier;
        }

        String id() {
            return "PERSONAL_" + kind + "_" + (ofSkill() ? skill + "_" : "") + tier;
        }
    }

    /** False only where the built-in id pattern cannot match; a remote correction may name other ids. */
    static boolean device(SkyblockItem item) {
        return item.id().startsWith("PERSONAL_")
                || !CompactorPatterns.ID.compiled().pattern().equals(CompactorPatterns.ID.regex());
    }

    static Optional<Device> read(SkyblockItem item) {
        var id = CompactorPatterns.ID.compiled().matcher(item.id());
        if (!id.matches()) return Optional.empty();
        int tier = index(id.group("tier"));
        if (tier < 0) return Optional.empty();
        Kind kind = Kind.valueOf(id.group("type"));
        if (id.group("skill") != null) {
            return Optional.of(new Device(kind, id.group("skill"), tier, List.of(), Status.UNKNOWN,
                    OptionalInt.empty(), SkillCompactors.UNOPENED));
        }
        String prefix = kind == Kind.COMPACTOR ? "compact" : "deletor";
        var entries = new TreeMap<Integer, Entry>();
        Status status = Status.UNKNOWN;
        // SkyHanni (getPersonalCompactorActive) and Skyblocker read PERSONAL_DELETOR_ACTIVE for both kinds; an own
        // PERSONAL_COMPACTOR_ACTIVE byte, if Hypixel sends one, wins.
        Status shared = Status.UNKNOWN;
        for (var field : item.attributes().entrySet()) {
            var active = CompactorPatterns.ACTIVE_FIELD.compiled().matcher(field.getKey());
            if (active.matches()) {
                if (active.group("kind").equals(kind.name())) status = status(field.getValue());
                else if (active.group("kind").equals("DELETOR")) shared = status(field.getValue());
                continue;
            }
            if (!(field.getValue() instanceof String value) || value.isBlank()) continue;
            var slot = CompactorPatterns.SLOT_FIELD.compiled().matcher(field.getKey());
            if (!slot.matches() || !prefix.equals(slot.group("kind"))) continue;
            int n = index(slot.group("slot"));
            if (n >= 0) entries.put(n, new Entry(n, value.strip()));
        }
        if (status == Status.UNKNOWN) status = shared;
        return Optional.of(new Device(kind, tier, List.copyOf(entries.values()), status, capacity(tier)));
    }

    private static int index(String digits) {
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException overflow) {
            return -1;
        }
    }

    private static Status status(Object flag) {
        if (flag instanceof Boolean on) return on ? Status.ON : Status.OFF;
        if (flag instanceof Number number) return number.doubleValue() == 0 ? Status.OFF : Status.ON;
        return Status.UNKNOWN;
    }

    // After the 2026 size increase, from SkyHanni PersonalCompactorOverlay.kt; not seen live, so never filter entries by it.
    private static OptionalInt capacity(int tier) {
        return switch (tier) {
            case 4000 -> OptionalInt.of(7);
            case 5000 -> OptionalInt.of(14);
            case 6000 -> OptionalInt.of(21);
            case 7000 -> OptionalInt.of(28);
            default -> OptionalInt.empty();
        };
    }

    static String words(String id) {
        var result = new StringBuilder();
        boolean start = true;
        for (char c : id.toLowerCase(Locale.ROOT).replace('_', ' ').toCharArray()) {
            result.append(start ? Character.toUpperCase(c) : c);
            start = c == ' ';
        }
        return result.toString();
    }
}
