package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SlotBackground.Shape;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.Locale;

/** Rarity under the stack, independent of slot text, warnings and durability. */
@RegisterFeature(id = "items.rarity_background")
public final class RarityBackground implements Feature {
    private static final String PREFIX = "items.rarity_background.";
    public static final Setting<String> SHAPE = Setting.choice(PREFIX + "shape", "circle",
            "square", "circle", "outline", "floor");
    public static final Setting<Long> OPACITY = Setting.wholeNumber(PREFIX + "opacity", 45, 10, 100).main();
    public static final Setting<String> MIN_RARITY = Setting.choice(PREFIX + "min_rarity", "uncommon",
            "common", "uncommon", "rare", "epic", "legendary", "mythic");
    public static final Setting<String> COLORS = Setting.choice(PREFIX + "colors", "theme", "theme", "game");
    public static final Setting<Boolean> MENUS = Setting.toggle(PREFIX + "menus", true);
    public static final Setting<Boolean> INVENTORY = Setting.toggle(PREFIX + "inventory", true);
    public static final Setting<Boolean> HOTBAR = Setting.toggle(PREFIX + "hotbar", true);
    public static final Setting<Boolean> PETS = Setting.toggle(PREFIX + "pets", true).more();
    public static final Setting<Boolean> RECOMB_MARK = Setting.toggle(PREFIX + "recomb_mark", true).more();
    // The platform knows which slots already have the menu look.
    public static final Setting<Boolean> OVER_MENU_LOOK = Setting.toggle(PREFIX + "over_menu_look", false).more();

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        SlotOverlays overlays = context.service(SlotOverlays.class);
        context.own(overlays.addBackground(context.featureId(),
                (item, surface) -> RarityRules.background(item, surface, options(settings))));
    }

    static RarityRules.Options options(Settings settings) {
        return new RarityRules.Options(Shape.valueOf(settings.get(SHAPE).toUpperCase(Locale.ROOT)),
                settings.get(OPACITY), Rarity.parse(settings.get(MIN_RARITY)).orElseThrow(),
                settings.get(COLORS).equals("theme"), settings.get(MENUS), settings.get(INVENTORY),
                settings.get(HOTBAR), settings.get(PETS), settings.get(RECOMB_MARK));
    }
}
