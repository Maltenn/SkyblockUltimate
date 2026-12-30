package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotCorner;
import io.github.maltenn.skyblockultimate.api.item.SlotLabelKey;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.Optional;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.Map;
import java.util.List;
import java.util.regex.Matcher;

/**
 * A short number on item slots in menus (roadmap M2, items 2): dungeon stars, pet level, the level
 * of a single-enchantment book, minion tier, potion level and the year of a New Year Cake. Each kind
 * has its own switch. The top left corner names a single-enchantment book and marks Hunting Toolkit tools.
 * A Brewing Stand at work also gets a narrow panel with the names that do not fit a slot.
 */
@RegisterFeature(id = "items.slot_text")
public final class SlotText implements Feature {
    public static final Setting<Boolean> STARS = Setting.toggle("items.slot_text.stars", true);
    public static final Setting<Boolean> PET_ITEM = Setting.toggle("items.slot_text.pet_item", false).more();
    public static final Setting<Boolean> POCKET_SACKS = Setting.toggle("items.slot_text.pocket_sacks", true).more();
    public static final Setting<Boolean> PET_LEVEL = Setting.toggle("items.slot_text.pet_level", true);
    public static final Setting<Boolean> BOOK_LEVEL = Setting.toggle("items.slot_text.book_level", true);
    public static final Setting<Boolean> MINION_TIER = Setting.toggle("items.slot_text.minion_tier", true);
    public static final Setting<Boolean> POTION_LEVEL = Setting.toggle("items.slot_text.potion_level", true);
    public static final Setting<Boolean> CAKE_YEAR = Setting.toggle("items.slot_text.cake_year", true).more();
    public static final Setting<Boolean> RUNE_LEVEL = Setting.toggle("items.slot_text.rune_level", true).more();
    public static final Setting<Boolean> SACK_FILL = Setting.toggle("items.slot_text.sack_fill", true);
    public static final Setting<Boolean> SKILL_LEVEL = Setting.toggle("items.slot_text.skill_level", true);
    public static final Setting<Boolean> COLLECTION_TIER = Setting.toggle("items.slot_text.collection_tier", true);
    public static final Setting<Boolean> MASTER_STAR = Setting.toggle("items.slot_text.master_star", true).more();
    public static final Setting<Boolean> MASTER_SKULL = Setting.toggle("items.slot_text.master_skull", true).more();
    public static final Setting<Boolean> KUUDRA_KEY = Setting.toggle("items.slot_text.kuudra_key", true).more();
    public static final Setting<Boolean> DUNGEON_POTION = Setting.toggle("items.slot_text.dungeon_potion", true).more();
    public static final Setting<Boolean> RANCHERS_SPEED = Setting.toggle("items.slot_text.ranchers_speed", true).more();
    public static final Setting<Long> RANCHERS_CAP = Setting.wholeNumber("items.slot_text.ranchers_cap", 400, 100, 1000).more()
            .onlyIf(RANCHERS_SPEED);
    public static final Setting<Boolean> EVOLVING = Setting.toggle("items.slot_text.evolving", true).more();
    public static final Setting<Boolean> PREHISTORIC_EGG = Setting.toggle("items.slot_text.prehistoric_egg", true).more();
    public static final Setting<Boolean> LARVA_HOOK = Setting.toggle("items.slot_text.larva_hook", true).more();
    public static final Setting<Boolean> VACUUM_PESTS = Setting.toggle("items.slot_text.vacuum_pests", true).more();
    public static final Setting<Boolean> SKYBLOCK_LEVEL = Setting.toggle("items.slot_text.skyblock_level", true).more();
    public static final Setting<Boolean> BESTIARY_TIER = Setting.toggle("items.slot_text.bestiary_tier", true).more();
    public static final Setting<Boolean> UPGRADE_TIER = Setting.toggle("items.slot_text.upgrade_tier", true).more();
    public static final Setting<Boolean> STATS_TUNING = Setting.toggle("items.slot_text.stats_tuning", true).more();
    public static final Setting<Boolean> GUIDE_MARKS = Setting.toggle("items.slot_text.guide_marks", true).more();
    public static final Setting<Boolean> COMMUNITY_UPGRADES = Setting.toggle("items.slot_text.community_upgrades", false).more();
    public static final Setting<Boolean> DUNGEON_LEVELS = Setting.toggle("items.slot_text.dungeon_levels", true).more();
    public static final Setting<Boolean> CHIP_LEVELS = Setting.toggle("items.slot_text.chip_level", true).more();
    public static final Setting<Boolean> ESSENCE_PERKS = Setting.toggle("items.slot_text.essence_shop", true).more();
    public static final Setting<Boolean> ESSENCE_AMOUNT = Setting.toggle("items.slot_text.essence_owned", true).more();
    public static final Setting<Boolean> AUTOPET_LEVEL = Setting.toggle("items.slot_text.autopet_level", true).more();
    public static final Setting<Boolean> DUNGEON_HEAD = Setting.toggle("items.slot_text.dungeon_head", true).more();
    public static final Setting<Boolean> EDITION = Setting.toggle("items.slot_text.edition", true).more();
    public static final Setting<Boolean> BINGO_PLACE = Setting.toggle("items.slot_text.bingo_rank", true).more();
    public static final Setting<Boolean> BOOK_NAME = Setting.toggle("items.slot_text.book_name", true);
    public static final Setting<Boolean> TOOLKIT_MARK = Setting.toggle("items.slot_text.toolkit", true).more();
    public static final Setting<Boolean> COUNTERS = Setting.toggle("items.slot_text.counters", true).more();
    public static final Setting<Boolean> BREWING = Setting.toggle("items.slot_text.brewing", true).more();

    /** Where every label goes. A stack keeps its count bottom right, so a label for that corner moves top left. */
    public static final Setting<String> CORNER = Setting.choice("items.slot_text.corner", "bottom_right",
            "bottom_right", "top_left", "top_right", "bottom_left").more();

    /** What the key named "Slot labels" does. No key is set at first, so the labels just show. */
    public static final Setting<String> KEY = Setting.choice("items.slot_text.key", "hold_to_hide",
            "hold_to_hide", "hold_to_show", "press_to_switch").more();
    public static final Setting<Boolean> TAB_WIDGETS = Setting.toggle("items.slot_text.tab_widgets", true).more();
    public static final Setting<Boolean> SACK_NAME = Setting.toggle("items.slot_text.sack_name", true).more();

    private static final TitleMatch SACK_TITLE = new TitleMatch(SackContentPatterns.SACK);

    static SlotCorner corner(String choice) {
        return SlotCorner.valueOf(choice.toUpperCase(java.util.Locale.ROOT));
    }

    static final int GOLD = 0xFFAA00;
    static final int RED = 0xFF5555;
    static final int WHITE = 0xFFFFFF;
    static final int AQUA = 0x55FFFF;
    static final int GREEN = 0x55FF55;
    static final int PINK = 0xFF55FF;

    @Override
    public void activate(FeatureContext context) {
        Prices prices = context.service(Prices.class);
        Settings settings = context.service(Settings.class);
        SlotOverlays overlays = context.service(SlotOverlays.class);
        context.own(overlays.add(context.featureId(), (item, menu) -> {
            if (settings.get(SACK_FILL) && menu.isPresent() && ItemMatches.matches(
                    SackContentPatterns.SACK, menu.get().title(), SackContentPatterns.SACK.anchor().orElseThrow())) {
                Optional<SlotDecoration> fill = sackFill(item.lore());
                if (fill.isPresent()) {
                    return fill;
                }
            }
            // Icons of item collections carry the item's id (live recording 2026-12-14), so they come here.
            if (menu.isPresent() && menu.get().type().equals("collection_category")) {
                Optional<SlotDecoration> tier = icon(item.name(), item.lore(), menu.get(), settings);
                if (tier.isPresent()) {
                    return tier;
                }
            }
            return decorate(item, settings, prices);
        }));
        context.own(overlays.addIcons(context.featureId(), (name, lore, menu) -> icon(name, lore, menu, settings)));
        var labels = context.own(new SlotLabelRegistration(() -> overlays.addMenuSlots(context.featureId(),
                (slot, menu) -> SlotLabels.menu(slot, menu, settings))));
        labels.watch(context, settings);
        overlays.textCorner(corner(settings.get(CORNER)));
        context.own(settings.onChange(CORNER, ignored -> overlays.textCorner(corner(settings.get(CORNER)))));
        context.own(() -> overlays.textCorner(SlotCorner.BOTTOM_RIGHT));
        followKey(overlays, context, settings.get(KEY));
        context.own(settings.onChange(KEY, choice -> followKey(overlays, context, choice)));
        context.own(() -> keyMode.close());
        MenuPanels panels = context.service(MenuPanels.class);
        context.own(panels.add(context.featureId(), contents -> settings.get(BREWING)
                ? contents.menu().map(BrewingStand::panel).orElse(Element.EMPTY) : Element.EMPTY));
        context.own(settings.onChange(BREWING, ignored -> panels.refresh()));
    }

    private Subscription keyMode = () -> { };

    private void followKey(SlotOverlays overlays, FeatureContext context, String choice) {
        keyMode.close();
        keyMode = overlays.followLabelKey(context.featureId(),
                SlotLabelKey.valueOf(choice.toUpperCase(java.util.Locale.ROOT)));
    }

    static Optional<SlotDecoration> decorate(SkyblockItem item, Settings settings) {
        return decorate(item, settings, null);
    }

    static Optional<SlotDecoration> decorate(SkyblockItem item, Settings settings, Prices prices) {
        Optional<SlotDecoration> label = label(item, settings);
        if (item.pet().isPresent() && settings.get(PET_ITEM)) {
            if (item.count() > 1 && label.isPresent()) return label;
            String id = item.pet().get().heldItem().orElse("");
            if (!id.isBlank()) {
                String letters = PetItemLabel.of(id, prices);
                if (!letters.isEmpty()) {
                    return Optional.of(label.isPresent() ? label.get().withCorner(letters, AQUA)
                            : SlotDecoration.corner(letters, AQUA));
                }
            }
        }
        Optional<SlotDecoration> corner = SlotLabels.corner(item, settings);
        if (label.isEmpty() || corner.isEmpty()) {
            return label.isEmpty() ? corner : label;
        }
        return Optional.of(label.get().withCorner(corner.get().corner().orElseThrow(), corner.get().cornerRgb()));
    }

    private static Optional<SlotDecoration> label(SkyblockItem item, Settings settings) {
        if (item.pet().isPresent() && settings.get(PET_LEVEL)) {
            PetInfo pet = item.pet().get();
            if (pet.level().isPresent()) {
                return petLevel(pet.type(), pet.level().getAsInt());
            }
        }
        if (item.id().endsWith("_SACK") && !item.id().endsWith("INK_SACK")
                && !item.id().equals("POCKET_SACK_IN_A_SACK") && settings.get(POCKET_SACKS)
                && item.attributes().get("sack_pss") instanceof Number stitches) {
            int count = stitches.intValue();
            if (count >= 1 && count <= 3 && stitches.doubleValue() == count) {
                return Optional.of(SlotDecoration.text(Integer.toString(count), GREEN));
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
        var pattern = ItemPatterns.MINION_ID;
        var compiled = pattern.compiled();
        if (!compiled.pattern().equals(pattern.regex()) || item.id().contains("_GENERATOR_")) {
            Matcher minion = compiled.matcher(item.id());
            if (minion.matches() && settings.get(MINION_TIER)) {
                return Optional.of(SlotDecoration.text(Format.roman(Integer.parseInt(minion.group(1))), WHITE));
            }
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

    /** Small, so that the pet stays visible, and nothing on a pet that is done. */
    static Optional<SlotDecoration> petLevel(String type, int level) {
        int cap = new PetLeveling(type, Rarity.LEGENDARY).cap();
        return level < 1 || level >= cap ? Optional.empty()
                : Optional.of(SlotDecoration.small(Integer.toString(level), level >= 100 ? GOLD : WHITE));
    }

    /** Skill levels in Your Skills, collection tiers in a collection category, sack fill. */
    static Optional<SlotDecoration> icon(String name, List<String> lore, Menu menu, Settings settings) {
        boolean skills = menu.type().equals("your_skills") && settings.get(SKILL_LEVEL);
        boolean collections = menu.type().equals("collection_category") && settings.get(COLLECTION_TIER);
        if (skills || collections) {
            Matcher m = ItemPatterns.LEVELLED.compiled().matcher(name.strip());
            if (m.matches()) {
                int level = level(m.group("level"));
                if (level > 0) {
                    return Optional.of(SlotDecoration.text(Integer.toString(level), skills && level >= 50 ? GOLD : WHITE));
                }
            }
        }
        if (settings.get(SACK_FILL) && SACK_TITLE.test(menu.title())) {
            return sackFill(lore);
        }
        return Optional.empty();
    }

    /** How full one sack entry is, as a percent: green when full. */
    static Optional<SlotDecoration> sackFill(List<String> lore) {
        return SackReading.stored(lore).map(stored -> {
            int percent = (int) Math.min(100, Math.floor(stored.amount() * 100.0 / stored.limit()));
            return SlotDecoration.text(percent + "%", percent >= 100 ? GREEN : WHITE);
        });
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
                case 'D' -> 500;
                case 'M' -> 1000;
                default -> 0;
            };
            total += value < previous ? -value : value;
            previous = Math.max(previous, value);
        }
        return total;
    }
}
