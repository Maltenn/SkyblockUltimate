package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.DropOdds;
import io.github.maltenn.skyblockultimate.api.skyblock.DropOdds.Luck;
import io.github.maltenn.skyblockultimate.api.skyblock.MagicFind;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.ItemSources.Drop;
import io.github.maltenn.skyblockultimate.features.items.ItemSources.Mob;
import java.util.List;
import java.util.Optional;

/** The drop chances of the recipe book with the player's own Magic Find (docs/drop-chances.md). */
record RecipeBookOdds(Settings settings, Values values, Trackers trackers) {
    private static final int WHAT_IF = 25;

    /** Empty while it is unknown, or the player wants the plain chances. */
    private Optional<Double> magicFind() {
        return settings.get(DropOdds.SHOWN) ? values.get(MagicFind.TOTAL) : Optional.empty();
    }

    private static boolean counts(Mob mob, Drop drop) {
        var luck = DropOdds.luck(mob.name(), mob.place(), drop.key());
        return luck == Luck.MAGIC_FIND || luck == Luck.METER;
    }

    /** How many more drop than the table says, 1 where Magic Find is unknown or does not count. */
    double factor(Mob mob, Drop drop) {
        return counts(mob, drop) ? magicFind().map(DropOdds::factor).orElse(1.0) : 1;
    }

    /** @param all also what it means in kills and time, for the mob's own page */
    void chance(Mob mob, Drop drop, String name, List<String> lore, boolean all) {
        double base = drop.perKill().orElse(0);
        var find = magicFind();
        boolean mine = base > 0 && find.isPresent() && counts(mob, drop);
        if (mine) lore.add(DropOdds.yours(base, base, find.get()));
        String plain = base > 0 && base < 0.5 ? "1 in " + Format.shortNumber(Math.round(1 / base)) : "";
        if (mine) lore.add("Base " + drop.chance() + (plain.isEmpty() ? "" : ", " + plain));
        else if (!drop.chance().isEmpty()) lore.add(drop.chance());
        if (drop.count() > 1) lore.add("Amount " + drop.count());
        if (!mine && !plain.isEmpty()) lore.add("About " + plain);
        if (!settings.get(DropOdds.SHOWN)) return;
        var meter = DropOdds.meter(values, mob.name(), drop.key(), name);
        var luck = DropOdds.luck(mob.name(), mob.place(), drop.key());
        if (all && base > 0 && luck == Luck.IGNORED) lore.add("Magic Find does not help here");
        if (!all || !mine) {
            meter.ifPresent(lore::add);
            return;
        }
        double chance = DropOdds.chance(base, find.get());
        for (String line : List.of(DropOdds.milestones(chance, "kills"), DropOdds.more(base, find.get(), WHAT_IF),
                trackers == null ? "" : DropOdds.time(chance, DropOdds.pace(trackers, mob.name())))) {
            if (!line.isEmpty()) lore.add(line);
        }
        if (meter.isPresent()) lore.add(meter.get());
        else if (luck == Luck.METER && chance < .2) lore.add(DropOdds.METER_EXCLUDED);
    }

    private PlayerProgress progress() { return values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE); }

    /** The Slayer level a tier asks for, empty for other mobs and once the player has it. */
    String needs(Mob mob) { return DropOdds.needs(mob.name(), progress()); }

    /** For the page of a slayer boss: our tables do not say which drop asks for which level. */
    String heldBack(Mob mob) {
        return needs(mob).isEmpty() && DropOdds.heldBack(mob.name(), progress()) ? "Some drops need a Slayer level" : "";
    }

    /** What the numbers of a mob's page rest on, empty where Magic Find changes none of them. */
    String basis(Mob mob) {
        if (!settings.get(DropOdds.SHOWN) || mob.drops().stream().noneMatch(d -> d.perKill().isPresent() && counts(mob, d))) return "";
        return magicFind().map(find -> DropOdds.with(find).strip().replaceFirst("w", "W"))
                .orElse("Open your stats once for your own chances");
    }
}
