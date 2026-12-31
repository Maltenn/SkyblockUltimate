package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * Value of what a storage menu holds (chests, backpacks, Ender Chest and storage pages, sacks,
 * the Personal Vault, minions, the Accessory Bag, wardrobe and pets): a panel beside the menu with
 * the total and the most valuable entries, the same item merged into one line with its count.
 * Sacks count what the lore says is stored, not the one item shown. Upgraded items count with
 * their upgrades ({@link ItemValue}).
 */
@RegisterFeature(id = "items.menu_value")
public final class MenuValue implements Feature {
    public static final Setting<Long> ROWS = Setting.wholeNumber("items.menu_value.rows", 5, 0, 15);
    public static final Setting<Long> MIN_TOTAL = Setting.wholeNumber("items.menu_value.min_total", 0, 0, 1_000_000_000L);
    public static final Setting<Boolean> EVERY_MENU = Setting.toggle("items.menu_value.every_menu", false);

    // Settings of the profit panels in the dungeon and combat modules.
    private static final Setting<Boolean> DUNGEON_PANEL = Setting.toggle("dungeons.chest_profit.panel", true);
    private static final Setting<Boolean> KUUDRA_PANEL = Setting.toggle("combat.kuudra_profit.panel", true);

    static final Set<String> STORAGE_TYPES = Set.of("minion", "accessory_bag", "wardrobe", "pets");

    /** One line of the panel: an item with its merged count and total value. */
    record Line(String icon, String name, long count, double value, boolean unknown) {
    }

    private Subscription registration;

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        Prices prices = context.service(Prices.class);
        ItemUpgrades upgrades = ItemValue.upgrades(context);
        var panels = context.service(MenuPanels.class);
        MenuPanels.Provider provider = contents -> panel(contents, prices, settings, ItemValue.counted(upgrades, settings.get(ItemValue.STARS)));
        registration = panels.add(context.featureId(), provider);
        context.own(() -> registration.close());
        context.on(PricesUpdated.class, event -> {
            registration.close();
            registration = panels.add(context.featureId(), provider);
        });
    }

    static Element panel(MenuContents contents, Prices prices, Settings settings, ItemUpgrades upgrades) {
        if (contents.menu().filter(menu -> rewardChest(menu, settings)).isPresent()) {
            return Element.EMPTY;
        }
        if (!settings.get(EVERY_MENU) && (!isStorage(contents.menu()) || hasItsOwnCard(contents.menu(), settings))) {
            return Element.EMPTY;
        }
        List<Line> lines = lines(contents.items(), prices, upgrades);
        contents.menu().filter(m -> m.type().equals("minion")).map(MinionHoppers::held).ifPresent(held -> held.ifPresent(coins -> {
            if (coins == 0) return;
            lines.add(new Line("gold_ingot", "Hopper coins", 1, coins, false));
            lines.sort(Comparator.comparingDouble(Line::value).reversed());
        }));
        double total = lines.stream().mapToDouble(Line::value).sum();
        if (lines.isEmpty() || total <= 0 || total < settings.get(MIN_TOTAL)) {
            return Element.EMPTY;
        }
        List<Element> rows = new ArrayList<>();
        int shown = (int) Math.min(settings.get(ROWS), lines.size());
        for (Line line : lines.subList(0, shown)) {
            String label = label(line);
            rows.add(Ui.itemRow(line.icon(), label, Format.coins(line.value()) + (line.unknown() ? "+" : "")));
        }
        if (lines.size() > shown && shown > 0) {
            var hidden = lines.subList(shown, lines.size());
            double rest = hidden.stream().mapToDouble(Line::value).sum();
            rows.add(Ui.row("+" + (lines.size() - shown) + " more", Span.of(Format.coins(rest)
                    + (hidden.stream().anyMatch(Line::unknown) ? "+" : ""), ThemeTokens.TEXT_MUTED)));
        }
        String label = Format.coins(total) + (lines.stream().anyMatch(Line::unknown) ? "+" : "");
        String title = prices.valuation() == Valuation.NPC ? "NPC value" : "Value";
        // One item: its own row is the total.
        if (lines.size() == 1 && shown == 1) return Ui.card(Ui.header(title), rows);
        return Ui.card(Ui.header(null, title, Ui.flat(Span.of(label, ThemeTokens.TEXT))), rows);
    }

    /** The whole name with its count: a long one takes a second line. */
    static String label(Line line) {
        String count = line.count() > 1 ? " \u00D7" + Format.shortNumber(line.count()) : "";
        return line.name() + count;
    }

    /** One card per menu: the bag, wardrobe and minion cards know more than a sum of prices. */
    private static boolean hasItsOwnCard(Optional<Menu> menu, Settings settings) {
        return switch (menu.map(Menu::type).orElse("")) {
            case "accessory_bag" -> on(settings, "items.accessories", Accessories.PANEL);
            case "wardrobe" -> on(settings, "items.wardrobe", Wardrobe.PANEL);
            case "minion" -> on(settings, "items.minion_storage", MinionStorage.PANEL);
            default -> false;
        };
    }

    /** A reward chest has its own profit panel, with the key and the cost counted: never two totals for one chest. */
    private static boolean rewardChest(Menu menu, Settings settings) {
        var title = ItemPatterns.REWARD_CHEST_TITLE.compiled().matcher(menu.title().strip());
        if (!title.matches() || menu.items().stream().noneMatch(item ->
                ItemPatterns.REWARD_CHEST_BUTTON.compiled().matcher(item.name().strip()).matches())) {
            return false;
        }
        boolean kuudra = title.group("kuudra") != null;
        return on(settings, kuudra ? "combat.kuudra_profit" : "dungeons.chest_profit",
                kuudra ? KUUDRA_PANEL : DUNGEON_PANEL);
    }

    private static boolean on(Settings settings, String feature, Setting<Boolean> panel) {
        return settings.get(Setting.toggle(feature + ".enabled", true)) && settings.get(panel);
    }

    static boolean isStorage(Optional<Menu> menu) {
        if (menu.isEmpty()) {
            return false;
        }
        return STORAGE_TYPES.contains(menu.get().type()) || ItemPatterns.STORAGE_TITLE.compiled().matcher(menu.get().title()).matches();
    }

    /** Priced items merged by price key, most valuable first. */
    static List<Line> lines(List<SkyblockItem> items, Prices prices) {
        return lines(items, prices, null);
    }

    static List<Line> lines(List<SkyblockItem> items, Prices prices, ItemUpgrades upgrades) {
        Map<String, Line> merged = new LinkedHashMap<>();
        for (SkyblockItem item : items) {
            if (potionIcon(item)) {
                continue;
            }
            boolean npc = prices.valuation() == Valuation.NPC;
            boolean unknown = !npc && ItemValue.partial(item, prices, upgrades);
            OptionalDouble each = npc ? prices.worth(item) : ItemValue.estimate(item, prices, upgrades);
            if (each.isEmpty() || each.getAsDouble() <= 0) {
                continue;
            }
            long count = count(item);
            // A level 1 and a level 100 pet of one kind are two lines.
            String key = prices.copyKey(item);
            Line before = merged.get(key);
            double value = each.getAsDouble() * count;
            merged.put(key, before == null ? new Line(item.iconId(), item.name(), count, value, unknown)
                    : new Line(before.icon(), before.name(), before.count() + count, before.value() + value, before.unknown() || unknown));
        }
        List<Line> lines = new ArrayList<>(merged.values());
        lines.sort(Comparator.comparingDouble(Line::value).reversed());
        return lines;
    }

    /** Menu icons such as the Healer class carry the id of a potion without saying which. */
    private static boolean potionIcon(SkyblockItem item) {
        return item.id().equals("POTION") && item.attribute("potion").isEmpty() && !item.name().contains("Potion");
    }

    /** The stack count, or for a sack entry the amount its lore says is stored. */
    static long count(SkyblockItem item) {
        var stored = SackReading.stored(item.lore());
        return stored.isPresent() ? stored.get().amount() : Math.max(1, item.count());
    }
}
