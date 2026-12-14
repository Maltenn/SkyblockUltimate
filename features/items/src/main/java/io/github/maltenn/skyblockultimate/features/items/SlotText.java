package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A short number on item slots in menus (roadmap M2, items 2): dungeon stars, pet level, the level
 * of a single-enchantment book, minion tier, potion level and the year of a New Year Cake. Each kind
 * has its own switch.
 */
@RegisterFeature(id = "items.slot_text")
public final class SlotText implements Feature {
    public static final Setting<Boolean> STARS = Setting.toggle("items.slot_text.stars", true);
    public static final Setting<Boolean> PET_LEVEL = Setting.toggle("items.slot_text.pet_level", true);
    public static final Setting<Boolean> BOOK_LEVEL = Setting.toggle("items.slot_text.book_level", true);
    public static final Setting<Boolean> MINION_TIER = Setting.toggle("items.slot_text.minion_tier", true);
    public static final Setting<Boolean> POTION_LEVEL = Setting.toggle("items.slot_text.potion_level", true);
    public static final Setting<Boolean> CAKE_YEAR = Setting.toggle("items.slot_text.cake_year", true);

    static final int GOLD = 0xFFAA00;
    static final int RED = 0xFF5555;
    static final int WHITE = 0xFFFFFF;
    static final int AQUA = 0x55FFFF;
    private static final Pattern MINION = Pattern.compile("_GENERATOR_(\\d+)$");

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        context.own(context.service(SlotOverlays.class).add(context.featureId(),
                (item, menu) -> decorate(item, settings)));
    }

    static Optional<SlotDecoration> decorate(SkyblockItem item, Settings settings) {
        if (item.pet().isPresent() && settings.get(PET_LEVEL)) {
            PetInfo pet = item.pet().get();
            if (pet.level().isPresent()) {
                int level = pet.level().getAsInt();
                return Optional.of(SlotDecoration.text(Integer.toString(level), level >= 100 ? GOLD : WHITE));
            }
        }
        if (item.stars() > 0 && settings.get(STARS)) {
            // Above five are master stars: shown in red, counted from one again as the game does.
            return Optional.of(item.stars() > 5
                    ? SlotDecoration.text(Integer.toString(item.stars() - 5), RED)
                    : SlotDecoration.text(Integer.toString(item.stars()), GOLD));
        }
        if (item.id().equals("ENCHANTED_BOOK") && item.enchantments().size() == 1 && settings.get(BOOK_LEVEL)) {
            int level = item.enchantments().values().iterator().next();
            return Optional.of(SlotDecoration.text(Format.roman(level), AQUA));
        }
        Matcher minion = MINION.matcher(item.id());
        if (minion.find() && settings.get(MINION_TIER)) {
            return Optional.of(SlotDecoration.text(Format.roman(Integer.parseInt(minion.group(1))), WHITE));
        }
        if (item.id().equals("POTION") && settings.get(POTION_LEVEL)) {
            Optional<Number> level = item.number("potion_level");
            if (level.isPresent() && level.get().intValue() > 0) {
                return Optional.of(SlotDecoration.text(Integer.toString(level.get().intValue()), WHITE));
            }
        }
        if (item.id().equals("NEW_YEAR_CAKE") && settings.get(CAKE_YEAR)) {
            Optional<Number> year = item.number("new_years_cake");
            if (year.isPresent()) {
                return Optional.of(SlotDecoration.text(Integer.toString(year.get().intValue()), WHITE));
            }
        }
        return Optional.empty();
    }
}
