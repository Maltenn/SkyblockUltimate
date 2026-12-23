package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraProfitPatterns.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.*;

final class KuudraChest {
    private KuudraChest() {}

    record Drop(String name, long count, SkyblockItem stack, String essence, String shard, int stars) {}
    record Chest(String kind, KeyTier tier, List<Drop> drops, KeyTier key, boolean free,
                 boolean opened, boolean blocked) {
        Chest {
            drops = List.copyOf(drops);
        }
        boolean paid() { return kind.equals("Paid"); }
    }

    static boolean matches(TextPattern pattern, String line) {
        return pattern.compiled().matcher(line).matches();
    }

    static KeyTier tier(String name) {
        if (name == null) return KeyTier.BASIC;
        for (var tier : KeyTier.values()) if (tier.label.equals(name)) return tier;
        return null;
    }

    private static Drop drop(String raw, SkyblockItem stack, int count) {
        int stars = 0;
        String name = raw.strip();
        if (raw.indexOf('✪') >= 0 || raw.indexOf('§') >= 0) {
            var tokens = STAR_TOKEN.compiled().matcher(raw);
            int weight = -1;
            while (tokens.find()) {
                if (raw.charAt(tokens.start()) == '§') {
                    char code = Character.toLowerCase(raw.charAt(tokens.start() + 1));
                    weight = switch (code) {
                        case '6' -> 1;
                        case 'd' -> 2;
                        case 'k', 'l', 'm', 'n', 'o' -> weight;
                        default -> -1;
                    };
                } else if (weight < 0) {
                    stars = -1;
                    break;
                } else stars += weight * (tokens.end() - tokens.start());
            }
            name = tokens.replaceAll("").strip();
            if (name.indexOf('✪') >= 0) stars = -1;
        }
        if (stack != null && stack.stars() != 0) stars = stack.stars();
        var parts = DROP.compiled().matcher(name);
        long amount = count;
        if (parts.matches()) {
            name = parts.group(2).strip();
            String number = parts.group(1) != null ? parts.group(1) : parts.group(3);
            if (number != null) {
                try {
                    amount = Long.parseLong(number.replace(",", ""));
                } catch (NumberFormatException bad) {
                    amount = -1;
                }
            }
        }
        if (matches(REROLL, name) || matches(CHEST_ICON, name) || matches(CLICK, name)
                || matches(BUTTON, name)) return null;
        var essence = ESSENCE.compiled().matcher(name);
        var shard = SHARD.compiled().matcher(name);
        return new Drop(name, amount, stack, essence.matches() ? essence.group("type") : null,
                shard.matches() ? shard.group("name") : null, stars);
    }

    static Chest lore(String kind, KeyTier run, List<String> lines) {
        return read(kind, run, lines, false);
    }

    private static Chest read(String kind, KeyTier run, List<String> lines, boolean button) {
        var drops = new ArrayList<Drop>();
        boolean header = false;
        boolean contents = false, reading = false, opened = false, blocked = false, free = false;
        KeyTier key = null;
        for (String raw : lines) {
            String line = raw.strip();
            if (matches(CONTENTS, line)) {
                contents = reading = true;
                continue;
            }
            var cost = KEY.compiled().matcher(line);
            if (matches(COST, line)) header = true;
            else if (cost.matches()) key = tier(cost.group("tier"));
            else if (matches(FREE, line)) free = true;
            else if (matches(OPENED, line)) opened = true;
            else if (matches(BLOCKED, line)) blocked = true;
            else if (reading && !line.isEmpty() && !matches(CLICK, line)) {
                var drop = drop(line, null, 1);
                if (drop != null) drops.add(drop);
                continue;
            }
            reading = false;
        }
        if (!contents || button && !header) return null;
        if (run == null || button && key != null) run = key;
        return new Chest(kind, run, drops, key, free, opened, blocked);
    }

    static Chest button(Menu menu, String kind, KeyTier run) {
        for (var item : menu.items()) {
            var chest = read(kind, run, item.lore(), true);
            if (chest != null) return chest;
        }
        return null;
    }

    static Chest stacks(Chest button, MenuContents snapshot) {
        var drops = new ArrayList<Drop>();
        for (var item : snapshot.menu().orElseThrow().items()) {
            if (item.skyblockId().isPresent() || item.name().isBlank()) continue;
            var drop = drop(item.name(), null, item.count());
            if (drop != null && (drop.essence != null || drop.shard != null
                    || matches(TEETH, drop.name) || matches(PEARL, drop.name))) drops.add(drop);
        }
        for (var stack : snapshot.items()) {
            if (stack.lore().stream().anyMatch(line -> matches(CONTENTS, line.strip()))) continue;
            var drop = drop(stack.name(), stack, stack.count());
            if (drop != null) drops.add(drop);
        }
        // A partial stack update is not a cheaper chest. Use the button only to name missing
        // rewards, never to replace exact equipment prices with a base-id estimate.
        if (drops.size() < button.drops.size() && !button.opened) {
            var absent = new ArrayList<>(button.drops);
            for (var actual : drops) {
                for (int i = 0; i < absent.size(); i++) {
                    if (absent.get(i).name.equals(actual.name)) {
                        absent.remove(i);
                        break;
                    }
                }
            }
            for (var missing : absent) {
                if (drops.size() == button.drops.size()) break;
                drops.add(new Drop(missing.name, -1, null, missing.essence, missing.shard, missing.stars));
            }
        }
        return new Chest(button.kind, button.tier, drops, button.key, button.free, button.opened, button.blocked);
    }
}
