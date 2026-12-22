package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class PerkPicks {
    private final boolean supplies, stun, extras;
    private final List<String> keep, alsoDim;

    PerkPicks(boolean supplies, boolean stun, boolean extras, String keep, String alsoDim) {
        this.supplies = supplies;
        this.stun = stun;
        this.extras = extras;
        this.keep = names(keep);
        this.alsoDim = names(alsoDim);
    }

    boolean dim(String name) {
        if (name.isBlank()) return false;
        if (!keep.isEmpty() || !alsoDim.isEmpty()) {
            String lower = name.strip().toLowerCase(Locale.ROOT);
            if (listed(keep, lower)) return false;
            if (listed(alsoDim, lower)) return true;
        }
        var match = KuudraPerkPatterns.PERK.compiled().matcher(name);
        return match.matches() && switch (match.group("perk")) {
            case "Steady Hands", "Elle's Lava Rod" -> supplies;
            case "Human Cannonball", "Mining Frenzy", "Elle's Pickaxe" -> stun;
            case "Bomberman", "Auto Revive" -> extras;
            default -> false;
        };
    }

    private static List<String> names(String input) {
        var result = new ArrayList<String>();
        for (int start = 0; start < input.length() && result.size() < 32;) {
            int end = input.indexOf(',', start);
            if (end < 0) end = input.length();
            String name = input.substring(start, end).strip();
            if (!name.isEmpty()) result.add(name.toLowerCase(Locale.ROOT));
            start = end + 1;
        }
        return result;
    }

    private static boolean listed(List<String> names, String item) {
        for (String name : names) {
            if (item.equals(name)) return true;
            int end = name.length();
            if (item.startsWith(name) && item.charAt(end) == ' ') {
                String tier = item.substring(end + 1).strip();
                if (!tier.isEmpty() && (tier.chars().allMatch(Character::isDigit)
                        || tier.chars().allMatch(c -> "ivxlcdm".indexOf(c) >= 0))) return true;
            }
        }
        return false;
    }
}
