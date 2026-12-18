package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class BloodfiendRead {
    // Block and item ids are structured data. Head texture ids come from settings.
    static final String GREEN = "minecraft:green_terracotta";
    private static final long[] MAX = {0, 625, 1100, 1800, 2400, 3000};

    // Mobs are nearest first. MobReader strips the tier and HP, but the name can lack the boss skull.
    static Optional<Mob> own(List<Mob> mobs) {
        return mobs.stream().filter(Mob::ownedByPlayer).filter(m -> m.name().equalsIgnoreCase("Bloodfiend")
                || m.name().equalsIgnoreCase("Riftstalker Bloodfiend")).findFirst();
    }

    static List<String> tags(Mob boss, List<NameTag> tags) {
        var lines = new LinkedHashSet<>(boss.lines());
        var p = boss.position();
        for (var tag : tags) {
            var q = tag.position();
            double dy = q.y() - p.y();
            if (dy >= -1 && dy <= 4.5 && Math.abs(q.x() - p.x()) <= 1.5 && Math.abs(q.z() - p.z()) <= 1.5) {
                lines.add(tag.text());
            }
        }
        return List.copyOf(lines);
    }

    record Twinclaws(boolean shown, OptionalDouble seconds) {}

    static Twinclaws twinclaws(List<String> tags) {
        boolean shown = false;
        for (String line : tags) {
            var match = BloodfiendPatterns.TWINCLAWS.compiled().matcher(line);
            if (!match.find()) continue;
            shown = true;
            if (match.group("seconds") != null) {
                return new Twinclaws(true, OptionalDouble.of(Double.parseDouble(match.group("seconds"))));
            }
        }
        return new Twinclaws(shown, OptionalDouble.empty());
    }

    static boolean mania(List<String> tags) {
        return tags.stream().anyMatch(line -> BloodfiendPatterns.MANIA.compiled().matcher(line).find());
    }

    static boolean steak(List<String> tags) {
        return tags.stream().anyMatch(line -> BloodfiendPatterns.STEAK.compiled().matcher(line).matches());
    }

    // The sidebar reader already canonicalized the quest name.
    static int tier(String bossValue) {
        return switch (bossValue.substring(bossValue.lastIndexOf(' ') + 1)) {
            case "I" -> 1;
            case "II" -> 2;
            case "III" -> 3;
            case "IV" -> 4;
            case "V" -> 5;
            default -> 0;
        };
    }

    static long maxHealth(int tier) {
        return tier > 0 && tier < MAX.length ? MAX[tier] : 0;
    }

    static long steakThreshold(long max) {
        return Math.round(max * .2);
    }

    static OptionalDouble maniaLeft(Optional<Ride> ride, long rideSeconds) {
        if (ride.isEmpty() || ride.get().ageTicks() <= 40) return OptionalDouble.empty();
        // Count completed tenths only (41 ticks leaves 23.9 displayed seconds).
        return OptionalDouble.of(Math.max(0, rideSeconds * 20 - ride.get().ageTicks()) / 2 / 10.0);
    }

    static boolean onGreen(List<BlockSeen> blocks, Vec3 feet) {
        for (var block : blocks) {
            if (block.holder() != BlockSeen.Holder.PLACED || !GREEN.equals(block.block())) continue;
            var p = block.position();
            double depth = Math.floor(feet.y()) - p.y();
            if (depth >= 1 && depth <= 2 && p.x() >= Math.floor(feet.x() - .3)
                    && p.x() <= Math.floor(feet.x() + .3) && p.z() >= Math.floor(feet.z() - .3)
                    && p.z() <= Math.floor(feet.z() + .3)) return true;
        }
        return false;
    }

    static boolean holdsIce(InventoryQuery inventory) {
        return inventory.contains(item -> "HOLY_ICE".equals(item.id()));
    }
}
