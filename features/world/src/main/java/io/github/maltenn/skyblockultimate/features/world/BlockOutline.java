package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.CatalogFacts;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.render.BlockOutlines;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Set;

@RegisterFeature(id = "world.block_outline", enabledByDefault = false)
public final class BlockOutline implements Feature {
    private static final String PREFIX = "world.block_outline.";
    public static final Setting<String> COLOR = Setting.text(PREFIX + "color", "62D6FF");
    public static final Setting<String> FILL_COLOR = Setting.text(PREFIX + "fill_color", "408AFF");
    public static final Setting<Long> STRENGTH = Setting.wholeNumber(PREFIX + "strength", 100, 0, 100);
    public static final Setting<Long> FILL = Setting.wholeNumber(PREFIX + "fill_strength", 0, 0, 100);
    public static final Setting<Double> WIDTH = Setting.number(PREFIX + "width", 3, .5, 8);
    public static final Setting<Boolean> SMOOTH = Setting.toggle(PREFIX + "smooth", true);
    public static final Setting<String> WHEN = Setting.choice(PREFIX + "when", "always", "always", "tools");
    public static final Setting<String> IDS = Setting.text(PREFIX + "ids", "");
    public static final Setting<String> NOT_IDS = Setting.text(PREFIX + "not_ids", "");
    private static final Set<String> TOOLS = Set.of("PICKAXE", "DRILL", "GAUNTLET", "AXE", "HOE",
            "SHOVEL", "SHEARS", "FISHING_ROD", "FISHING_WEAPON", "TOOL");

    private Settings settings;
    private Values values;
    private ItemUpgrades catalog;
    private BlockOutlines outlines;
    private BlockOutlines.Handle handle;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        outlines = context.service(BlockOutlines.class);
        try {
            catalog = context.service(ItemUpgrades.class);
        } catch (IllegalStateException unavailable) {
            catalog = null; // The held item's own type also works without a catalogue.
        }
        context.own(this::withdraw);
        for (var key : List.of(COLOR, FILL_COLOR, STRENGTH, FILL, WIDTH, SMOOTH, WHEN, IDS, NOT_IDS)) {
            context.own(settings.onChange(key, ignored -> refresh()));
        }
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> {
            if (settings.get(WHEN).equals("tools") || !settings.get(IDS).isBlank() || !settings.get(NOT_IDS).isBlank()) refresh();
        }));
        refresh();
    }

    private void withdraw() {
        if (handle != null) handle.close();
        handle = null;
    }

    private boolean matches() {
        boolean tools = settings.get(WHEN).equals("tools");
        String ids = settings.get(IDS);
        var held = values.get(SkyblockValues.HELD_ITEM).orElse(null);
        if (held != null && lists(settings.get(NOT_IDS), held.id())) return false;
        if (!tools && ids.isBlank()) return true;
        if (held == null) return false;
        if (tools) {
            String category = catalog == null ? held.type()
                    : catalog.facts(held.id()).map(CatalogFacts::category).orElse(held.type());
            if (!TOOLS.contains(category.replace(' ', '_'))) return false;
        }
        return ids.isBlank() || lists(ids, held.id());
    }

    private static boolean lists(String ids, String held) {
        for (String id : ids.split("[,\\s]+")) {
            if (!id.isEmpty() && id.equalsIgnoreCase(held)) return true;
        }
        return false;
    }

    private void refresh() {
        if (!matches()) {
            withdraw();
            return;
        }
        var look = new BlockOutlines.Look(rgb(COLOR), rgb(FILL_COLOR), settings.get(STRENGTH).intValue(),
                settings.get(FILL).intValue(), settings.get(WIDTH), settings.get(SMOOTH));
        if (handle == null) handle = outlines.show(look);
        else handle.set(look);
    }

    private int rgb(Setting<String> key) {
        String text = settings.get(key).strip();
        if (text.startsWith("#")) text = text.substring(1);
        if ((text.length() == 6 || text.length() == 8) && text.chars().allMatch(c -> Character.digit(c, 16) >= 0)) {
            return Integer.parseUnsignedInt(text, 16) & 0xffffff;
        }
        return Integer.parseInt(key.defaultValue(), 16);
    }
}
