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
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.Map;
import java.util.List;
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
    public static final Setting<Boolean> RUNE_LEVEL = Setting.toggle("items.slot_text.rune_level", true);
    public static final Setting<Boolean> SACK_FILL = Setting.toggle("items.slot_text.sack_fill", true);
    public static final Setting<Boolean> SKILL_LEVEL = Setting.toggle("items.slot_text.skill_level", true);
    public static final Setting<Boolean> COLLECTION_TIER = Setting.toggle("items.slot_text.collection_tier", true);
    public static final Setting<Boolean> MASTER_STAR = Setting.toggle("items.slot_text.master_star", true);
    public static final Setting<Boolean> MASTER_SKULL = Setting.toggle("items.slot_text.master_skull", true);
    public static final Setting<Boolean> KUUDRA_KEY = Setting.toggle("items.slot_text.kuudra_key", true);
    public static final Setting<Boolean> DUNGEON_POTION = Setting.toggle("items.slot_text.dungeon_potion", true);
    public static final Setting<Boolean> RANCHERS_SPEED = Setting.toggle("items.slot_text.ranchers_speed", true);
    public static final Setting<Long> RANCHERS_CAP = Setting.wholeNumber("items.slot_text.ranchers_cap", 400, 100, 1000);
    public static final Setting<Boolean> EVOLVING = Setting.toggle("items.slot_text.evolving", true);
    public static final Setting<Boolean> PREHISTORIC_EGG = Setting.toggle("items.slot_text.prehistoric_egg", true);
    public static final Setting<Boolean> LARVA_HOOK = Setting.toggle("items.slot_text.larva_hook", true);
    public static final Setting<Boolean> VACUUM_PESTS = Setting.toggle("items.slot_text.vacuum_pests", true);
    public static final Setting<Boolean> SKYBLOCK_LEVEL = Setting.toggle("items.slot_text.skyblock_level", true);
    public static final Setting<Boolean> BESTIARY_TIER = Setting.toggle("items.slot_text.bestiary_tier", true);
    public static final Setting<Boolean> UPGRADE_TIER = Setting.toggle("items.slot_text.upgrade_tier", true);
    public static final Setting<Boolean> STATS_TUNING = Setting.toggle("items.slot_text.stats_tuning", true);
    public static final Setting<Boolean> GUIDE_MARKS = Setting.toggle("items.slot_text.guide_marks", true);
    public static final Setting<Boolean> COMMUNITY_UPGRADES = Setting.toggle("items.slot_text.community_upgrades", false);
    public static final Setting<Boolean> DUNGEON_LEVELS = Setting.toggle("items.slot_text.dungeon_levels", true);

    static final int GOLD = 0xFFAA00;
    static final int RED = 0xFF5555;
    static final int WHITE = 0xFFFFFF;
    static final int AQUA = 0x55FFFF;
    private static final Pattern MINION = Pattern.compile("_GENERATOR_(\\d+)$");
    /** {@code Farming L}, {@code Wheat IX}, {@code Combat 60}: a name ending in a level. */
    private static final Pattern LEVELLED = Pattern.compile("^(?<name>[A-Za-z' ]+?) (?<level>[IVXLC]+|\\d{1,3})$");
    /** Sack lore, {@code Stored: 1,234/20.1k}. Unverified wording. */
    private static final Pattern STORED = Pattern.compile("^Stored: (?<have>[\\d,]+)/(?<max>[\\d.,]+)(?<unit>[kM]?)$");
    static final int GREEN = 0x55FF55;

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        SlotOverlays overlays = context.service(SlotOverlays.class);
        context.own(overlays.add(context.featureId(), (item, menu) -> {
            if (settings.get(SACK_FILL) && menu.isPresent() && menu.get().title().contains("Sack")) {
                Optional<SlotDecoration> fill = sackFill(item.lore());
                if (fill.isPresent()) {
                    return fill;
                }
            }
            return decorate(item, settings);
        }));
        context.own(overlays.addIcons(context.featureId(), (name, lore, menu) -> icon(name, lore, menu, settings)));
        var labels = context.own(new SlotLabelRegistration(() -> overlays.addMenuSlots(context.featureId(),
                (slot, menu) -> SlotLabels.menu(slot, menu, settings))));
        labels.watch(context, settings);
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
        if (settings.get(RUNE_LEVEL) && item.attribute("runes").orElse(null) instanceof Map<?, ?> runes && runes.size() == 1
                && runes.values().iterator().next() instanceof Number level) {
            return Optional.of(SlotDecoration.text(Integer.toString(level.intValue()), AQUA));
        }
        if (item.id().equals("NEW_YEAR_CAKE") && settings.get(CAKE_YEAR)) {
            Optional<Number> year = item.number("new_years_cake");
            if (year.isPresent()) {
                return Optional.of(SlotDecoration.text(Integer.toString(year.get().intValue()), WHITE));
            }
        }
        return SlotLabels.item(item, settings);
    }

    /** Skill levels in Your Skills, collection tiers in a collection category, sack fill. */
    static Optional<SlotDecoration> icon(String name, List<String> lore, Menu menu, Settings settings) {
        boolean skills = menu.type().equals("your_skills") && settings.get(SKILL_LEVEL);
        boolean collections = menu.type().equals("collection_category") && settings.get(COLLECTION_TIER);
        if (skills || collections) {
            Matcher m = LEVELLED.matcher(name.strip());
            if (m.matches()) {
                int level = level(m.group("level"));
                if (level > 0) {
                    return Optional.of(SlotDecoration.text(Integer.toString(level), skills && level >= 50 ? GOLD : WHITE));
                }
            }
        }
        if (settings.get(SACK_FILL) && menu.title().contains("Sack")) {
            return sackFill(lore);
        }
        return Optional.empty();
    }

    /** How full one sack entry is, as a percent: green when full. */
    static Optional<SlotDecoration> sackFill(List<String> lore) {
        for (String line : lore) {
            Matcher m = STORED.matcher(line.strip());
            if (!m.matches()) {
                continue;
            }
            double have = Double.parseDouble(m.group("have").replace(",", ""));
            double max = Double.parseDouble(m.group("max").replace(",", ""))
                    * (m.group("unit").equals("k") ? 1e3 : m.group("unit").equals("M") ? 1e6 : 1);
            if (max <= 0) {
                return Optional.empty();
            }
            int percent = (int) Math.min(100, Math.floor(have * 100 / max));
            return Optional.of(SlotDecoration.text(percent + "%", percent >= 100 ? GREEN : WHITE));
        }
        return Optional.empty();
    }

    /** {@code L} or {@code 50} as 50; 0 when it is neither. */
    static int level(String text) {
        if (Character.isDigit(text.charAt(0))) {
            return Integer.parseInt(text);
        }
        int total = 0;
        int previous = 0;
        for (int i = text.length() - 1; i >= 0; i--) {
            int value = switch (text.charAt(i)) {
                case 'I' -> 1;
                case 'V' -> 5;
                case 'X' -> 10;
                case 'L' -> 50;
                case 'C' -> 100;
                default -> 0;
            };
            total += value < previous ? -value : value;
            previous = Math.max(previous, value);
        }
        return total;
    }
}
