package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.PetSkills;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@RegisterFeature(id = "items.pet_xp")
public final class PetXp implements Feature {
    public static final Setting<Boolean> SHIFT_ONLY = Setting.toggle("items.pet_xp.shift_only", false);
    public static final Setting<Boolean> SHOW_OVERFLOW = Setting.toggle("items.pet_xp.show_overflow", true);

    // Optional values published by the active pet panel alongside PetHistory.
    private static final ValueKey<Long> RATE = ValueKey.of("pet.xp_per_hour", Long.class);
    private static final ValueKey<String> NAME = ValueKey.of("pet.name", String.class);
    private static final ValueKey<Long> LEVEL = ValueKey.of("pet.level", Long.class);
    private static final ValueKey<String> RARITY = ValueKey.of("pet.rarity", String.class);

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        Values values = context.service(Values.class);
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(),
                (item, shift) -> lines(item, shift, settings, values)));
    }

    static List<TooltipLine> lines(SkyblockItem item, boolean shift, Settings settings, ValueReader values) {
        if (item.pet().isEmpty() || !shift && settings.get(SHIFT_ONLY)) {
            return List.of();
        }
        PetInfo pet = item.pet().orElseThrow();
        if (!Double.isFinite(pet.exp()) || pet.exp() < 0) {
            return List.of();
        }
        PetLeveling curve = new PetLeveling(pet.type(), pet.tier());
        PetLeveling.Progress progress = curve.levelAt(pet.exp());
        int level = progress.level();
        if (level == curve.cap()) {
            if (progress.overflow() <= 0 || !settings.get(SHOW_OVERFLOW)) {
                return List.of(new TooltipLine("Max level " + level, TooltipLine.AQUA));
            }
            var max = new TooltipLine("Max +" + xp(progress.overflow()) + " XP", TooltipLine.AQUA);
            int uncapped = curve.uncapped(pet.exp());
            return uncapped == level ? List.of(max)
                    : List.of(max, new TooltipLine("Level " + uncapped + " without the limit", TooltipLine.GRAY));
        }

        List<TooltipLine> lines = new ArrayList<>();
        int percent = Math.min(99, (int) (100 * progress.xpInto() / progress.xpForNext()));
        lines.add(new TooltipLine("Level " + level + " → " + (level + 1) + "  " + percent + "%  "
                + xp(progress.xpInto()) + "/" + xp(progress.xpForNext()) + " XP", TooltipLine.AQUA).asDetail());
        double remaining = progress.xpForNext() - progress.xpInto();
        long rate = values.get(RATE).orElse(0L);
        if (rate > 0 && values.get(LEVEL).orElse(0L) == level
                && PetSkills.typeOf(values.get(NAME).orElse("")).equals(pet.type())
                && values.get(RARITY).orElse(pet.tier().name()).equals(pet.tier().name())) {
            long seconds = (long) Math.ceil(remaining * 3600 / rate);
            // The game's own bar says how much is left, so only the time is news.
            lines.add(new TooltipLine("Next level: " + SkyblockCalendar.countdown(Duration.ofSeconds(seconds)) + " · "
                    + Format.shortNumber(rate) + " XP/h", TooltipLine.GRAY));
        }
        String target = "To max: " + xp(progress.xpToMax()) + " XP";
        if (curve.cap() == 200) {
            String hatch = level < 100 ? "To 100: " + xp(curve.totalFor(100) - pet.exp()) + " · " : "";
            target = hatch + "To 200: " + xp(progress.xpToMax()) + " XP";
        }
        lines.add(new TooltipLine(target, TooltipLine.GRAY));
        return lines;
    }

    private static String xp(double amount) {
        return amount > 0 && amount < 0.1 ? "<0.1" : Format.shortNumber(amount);
    }
}
