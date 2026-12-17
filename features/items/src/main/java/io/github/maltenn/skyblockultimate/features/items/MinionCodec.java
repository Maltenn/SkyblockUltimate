package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.MinionCosts.Requirement;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** Index keys contain no commas. Values use tabs, which never occur in plain item names. */
final class MinionCodec {
    private MinionCodec() {}

    static String slug(String name) {
        return name.toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    static boolean valid(String name) {
        return !name.isBlank() && name.length() <= 128 && name.indexOf(',') < 0
                && name.chars().noneMatch(Character::isISOControl);
    }

    static String encode(Requirement r) {
        return String.join("\t", r.minion(), Integer.toString(r.tier()), r.itemId(), r.itemName(),
                Long.toString(r.remaining()), Long.toString(r.seenAtMillis()));
    }

    static Optional<Requirement> requirement(String text) {
        String[] f = text.split("\t", -1);
        if (f.length != 6 || !valid(f[0])) return Optional.empty();
        try {
            int tier = Integer.parseInt(f[1]);
            long amount = Long.parseLong(f[4]);
            long seen = Long.parseLong(f[5]);
            if (tier < 2 || tier > 12 || amount < 0 || seen < 0 || (amount > 0 && !valid(f[3]))
                    || (!f[2].isEmpty() && !valid(f[2]))) return Optional.empty();
            return Optional.of(new Requirement(f[0], tier, f[2], f[3], amount, seen));
        } catch (NumberFormatException invalid) {
            return Optional.empty();
        }
    }

    static String encode(CraftedMinions.Icon icon) {
        return icon.name() + "\t" + mask(icon.crafted()) + "\t" + mask(icon.listed());
    }

    private static int mask(Set<Integer> tiers) {
        int bits = 0;
        for (int tier : tiers) bits |= 1 << (tier - 1);
        return bits;
    }

    private static TreeSet<Integer> tiers(int bits) {
        var result = new TreeSet<Integer>();
        for (int i = 1; i <= 12; i++) if ((bits & (1 << (i - 1))) != 0) result.add(i);
        return result;
    }

    static Optional<CraftedMinions.Icon> icon(String text) {
        String[] f = text.split("\t", -1);
        if (f.length != 3 || !valid(f[0])) return Optional.empty();
        try {
            int crafted = Integer.parseInt(f[1]);
            int listed = Integer.parseInt(f[2]);
            if (listed < 1 || listed > 4095 || (crafted & listed) != crafted) return Optional.empty();
            return Optional.of(new CraftedMinions.Icon(f[0], tiers(crafted), tiers(listed)));
        } catch (NumberFormatException invalid) {
            return Optional.empty();
        }
    }
}
