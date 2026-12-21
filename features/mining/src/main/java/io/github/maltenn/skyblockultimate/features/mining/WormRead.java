package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.Set;

final class WormRead {
    record Sight(int id, WormKind kind) {}

    static Optional<WormKind> kind(String text) {
        var match = ScathaPatterns.WORM.compiled().matcher(text);
        if (!match.matches()) return Optional.empty();
        return Optional.of(match.group("kind").equals("Scatha") ? WormKind.SCATHA : WormKind.WORM);
    }

    static Optional<WormKind> nearest(List<Mob> mobs, List<NameTag> tags, Vec3 player, double range,
            Set<Integer> known) {
        return sight(mobs, tags, player, range, known).map(Sight::kind);
    }

    // Keep the id alongside the result so the caller can deduplicate without a second scan.
    static Optional<Sight> sight(List<Mob> mobs, List<NameTag> tags, Vec3 player, double range,
            Set<Integer> known) {
        Sight best = null;
        for (Mob mob : mobs) {
            double distance = player.distanceTo(mob.position());
            if (distance > range || known.contains(mob.id())) continue;
            var kind = kind(mob.name());
            if (kind.isPresent()) {
                best = new Sight(mob.id(), kind.get());
                range = distance;
            }
        }
        for (NameTag tag : tags) {
            double distance = player.distanceTo(tag.position());
            if (distance > range || known.contains(tag.id())) continue;
            var kind = kind(tag.text());
            if (kind.isEmpty() || mobs.stream().anyMatch(m -> m.id() == tag.id()
                    || m.lines().contains(tag.text()) && m.position().distanceTo(tag.position()) < 3)) continue;
            best = new Sight(tag.id(), kind.get());
            range = distance;
        }
        return Optional.ofNullable(best);
    }

    // PriceService's internal pet key stores a rarity ordinal. This isn't game text.
    static Optional<Rarity> petRarity(String priceKey) {
        if (!priceKey.startsWith("SCATHA;")) return Optional.empty();
        try {
            int tier = Integer.parseInt(priceKey.substring("SCATHA;".length()));
            Rarity[] tiers = Rarity.values();
            return tier >= 0 && tier < tiers.length ? Optional.of(tiers[tier]) : Optional.empty();
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }
}
