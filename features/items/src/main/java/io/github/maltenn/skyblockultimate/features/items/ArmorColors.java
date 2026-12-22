package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;

@RegisterFeature(id = "items.armor_color")
public final class ArmorColors implements Feature {
    public static final Setting<Boolean> UNUSUAL = Setting.toggle("items.armor_color.unusual", true);
    public static final Setting<String> HEX = Setting.choice("items.armor_color.hex", "shift", "shift", "always", "off");

    private Settings settings;
    private InstantSource clock;
    private Function<String, OptionalInt> lookup;
    private SkyblockItem last;
    private int lastRgb;
    private boolean lastShift;
    private Optional<LoreEdit> cached;

    @Override
    public void activate(FeatureContext context) {
        last = null;
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        var upgrades = ItemValue.upgrades(context);
        lookup = upgrades == null ? ignored -> OptionalInt.empty() : upgrades::defaultColor;
        context.own(settings.onChange(UNUSUAL, ignored -> last = null));
        context.own(settings.onChange(HEX, ignored -> last = null));
        context.own(context.service(Tooltips.class).rewriteColored(context.featureId(), this::edit));
    }

    private Optional<LoreEdit> edit(SkyblockItem item, int rgb, boolean shift) {
        if (last == item && lastRgb == rgb && lastShift == shift) return cached;
        var original = lookup.apply(item.id());
        var result = analyze(item, rgb, shift, original);
        last = original.isPresent() ? item : null;
        lastRgb = rgb;
        lastShift = shift;
        cached = last == null ? Optional.empty() : result;
        return result;
    }

    private Optional<LoreEdit> analyze(SkyblockItem item, int rgb, boolean shift, OptionalInt original) {
        boolean dyed = item.attribute("dye_item").filter(v -> !v.toString().isBlank()).isPresent();
        Optional<LocalDate> obtained = Optional.empty();
        if (rgb == 0 && item.id().contains("WITHER_")) {
            var today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
            obtained = ObtainedDate.read(item, today, ZoneOffset.UTC).map(ObtainedDate::date);
        }
        var verdict = ColorVerdict.classify(item.id(), rgb, dyed, original, obtained, lookup);
        if (verdict.unusual() && !settings.get(UNUSUAL)) verdict = ColorVerdict.ORIGINAL;
        if (!verdict.unusual()) {
            String mode = settings.get(HEX);
            if (mode.equals("off") || (!shift && mode.equals("shift"))) return Optional.empty();
        }
        String text = " #" + hex(rgb);
        if (shift && original.isPresent() && (verdict.unusual() || dyed)) {
            text += " · original #" + hex(original.getAsInt());
        }
        var line = LoreLine.of(new LoreSpan("■", rgb, false),
                new LoreSpan(" " + verdict.label, verdict.unusual() ? TooltipLine.GOLD : TooltipLine.GRAY, false),
                new LoreSpan(text, TooltipLine.GRAY, false));
        var lore = item.lore();
        int at = lore.size();
        for (int i = at - 1; i >= 0; i--) {
            if (MenuItemPatterns.RARITY_LINE.compiled().matcher(lore.get(i).strip()).matches()) {
                at = i;
                break;
            }
        }
        return Optional.of(new LoreEdit(at, at, List.of(line)));
    }

    private static String hex(int rgb) {
        return HexFormat.of().withUpperCase().toHexDigits(rgb, 6);
    }
}
