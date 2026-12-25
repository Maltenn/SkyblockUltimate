package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.MenuFocusRules.Group;
import io.github.maltenn.skyblockultimate.features.items.MenuFocusRules.PriceFacts;
import io.github.maltenn.skyblockultimate.features.items.MenuFocusRules.Reason;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

@RegisterFeature(id = "items.menu_focus")
public final class MenuFocus implements Feature {
    public static final Setting<Boolean> AUCTION = Setting.toggle("items.menu_focus.auction", true);
    public static final Setting<Boolean> BAZAAR = Setting.toggle("items.menu_focus.bazaar", true);
    public static final Setting<Boolean> TRADE = Setting.toggle("items.menu_focus.trade", true);
    public static final Setting<Boolean> ACCESSORY_BAG = Setting.toggle("items.menu_focus.accessory_bag", true);
    public static final Setting<Boolean> SACK_OF_SACKS = Setting.toggle("items.menu_focus.sack_of_sacks", true).more();
    public static final Setting<Boolean> NPC_SHOP = Setting.toggle("items.menu_focus.npc_shop", true);
    public static final Setting<Boolean> SALVAGE = Setting.toggle("items.menu_focus.salvage", true).more();
    public static final Setting<Boolean> STORAGE = Setting.toggle("items.menu_focus.storage", true);
    public static final Setting<Boolean> BAGS = Setting.toggle("items.menu_focus.bags", true).more();
    public static final Setting<Boolean> EQUIPMENT = Setting.toggle("items.menu_focus.equipment", true).more();
    public static final Setting<Boolean> RIFT = Setting.toggle("items.menu_focus.rift", true).more();
    public static final Setting<Boolean> STATIONS = Setting.toggle("items.menu_focus.stations", true).more();
    public static final Setting<Boolean> REASON = Setting.toggle("items.menu_focus.reason", true);
    public static final Setting<Long> STRENGTH = Setting.wholeNumber("items.menu_focus.strength", 55, 20, 85).main();
    private static final int BLACK = 0x000000;

    private final SkyblockItem[] items = new SkyblockItem[36];
    private final Reason[] reasons = new Reason[36];
    // Verdicts outlive a repaint of the same kind of menu: the game sends one for every ticking countdown.
    private final SkyblockItem[] judged = new SkyblockItem[36];
    private final Reason[] verdicts = new Reason[36];
    private Group judgedFor = Group.OTHER;
    private long judgedVersion;
    // Only player snapshots that actually received a tint, never equal copies in the menu.
    private final IdentityHashMap<SkyblockItem, Reason> dimmed = new IdentityHashMap<>();
    private final ShopCheck shops = new ShopCheck();
    private Settings settings;
    private SkyblockState state;
    private Values values;
    private PriceFacts prices;
    private Group active = Group.OTHER;
    private Menu current;
    private OptionalInt colour;
    private boolean showReason;

    public MenuFocus() {}

    MenuFocus(PriceFacts prices) {
        this.prices = prices;
    }

    /** @param upgrades null without an item list */
    record Market(Prices prices, ItemUpgrades upgrades) implements PriceFacts {
        @Override public boolean loaded() {
            return prices.bazaarUpdated().isPresent();
        }

        @Override public boolean product(String id) {
            return prices.bazaarSell(id).isPresent() || prices.bazaarBuy(id).isPresent();
        }

        @Override public String key(SkyblockItem item) {
            return prices.priceKey(item);
        }

        @Override public boolean listed(String id) {
            return prices.nameForId(id).isPresent();
        }

        @Override public long version() {
            // An NPC shop is judged differently once the profile turns out to be Ironman, some seconds after a warp.
            return prices.catalogVersion() * 8 + prices.valuation().ordinal();
        }

        @Override public OptionalDouble npc(String id) {
            return prices.npcSell(id);
        }

        @Override public Optional<Boolean> auctionable(String id) {
            return MenuFocusItems.auctionable(upgrades, id);
        }

        @Override public Optional<Boolean> tradeable(String id) {
            return upgrades == null ? Optional.empty() : upgrades.tradeable(id);
        }

        @Override public boolean salvages(String id) {
            return upgrades != null && upgrades.salvageable(id);
        }

        @Override public OptionalDouble motes(String id) {
            return prices.motesSell(id);
        }

        @Override public OptionalDouble market(SkyblockItem item) {
            return prices.valuation() == Valuation.MARKET ? prices.bazaarSell(key(item)) : OptionalDouble.empty();
        }
    }

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        state = context.service(SkyblockState.class);
        values = context.service(Values.class);
        if (prices == null) prices = new Market(context.service(Prices.class), ItemValue.upgrades(context));
        for (var setting : List.of(AUCTION, BAZAAR, TRADE, ACCESSORY_BAG, SACK_OF_SACKS, NPC_SHOP, SALVAGE,
                STORAGE, BAGS, EQUIPMENT, RIFT, STATIONS, REASON)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(settings.onChange(STRENGTH, ignored -> refresh()));
        context.on(MenuChanged.class, event -> repaint());
        context.on(GameContextChanged.class, event -> refresh());
        context.own(values.observe(SkyblockValues.SERVER, ignored -> refresh()));
        context.on(PricesUpdated.class, event -> {
            if (event.source() != PricesUpdated.Source.LOWEST_BIN) refresh();
        });
        refresh();
        context.own(context.service(SlotOverlays.class).addPlayerSlotTints(context.featureId(), this::tint));
        context.own(context.service(Tooltips.class).add(context.featureId(), item -> {
            Reason reason = showReason ? dimmed.get(item) : null;
            return reason == null ? List.of() : List.of(new TooltipLine(reason.text, TooltipLine.GRAY));
        }));
    }

    private void refresh() {
        Arrays.fill(judged, null);
        Arrays.fill(verdicts, null);
        repaint();
    }

    private void forgetDrawn() {
        Arrays.fill(items, null);
        Arrays.fill(reasons, null);
        dimmed.clear();
    }

    private void repaint() {
        forgetDrawn();
        current = state.menu().orElse(null);
        if (current == null) shops.clear();
        Group group = current == null ? Group.OTHER : MenuFocusRules.group(current, island(), shops::test);
        boolean enabled = switch (group) {
            case AUCTION -> settings.get(AUCTION);
            case BAZAAR -> settings.get(BAZAAR);
            case TRADE -> settings.get(TRADE);
            case ACCESSORY_BAG -> settings.get(ACCESSORY_BAG);
            case SACK_OF_SACKS -> settings.get(SACK_OF_SACKS);
            case NPC_SHOP -> settings.get(NPC_SHOP);
            case SALVAGE -> settings.get(SALVAGE);
            case STORAGE, ISLAND_CHEST -> settings.get(STORAGE);
            case POTION_BAG, SEED_BASKET, WART_POUCH, CANDY_BAG -> settings.get(BAGS);
            case EQUIPMENT -> settings.get(EQUIPMENT);
            case MOTES, RIFT_CHEST -> settings.get(RIFT);
            case FUSION, COMPOSTER, EXCAVATOR, RESEARCH, BIRDFEEDER -> settings.get(STATIONS);
            case OTHER -> false;
        };
        active = enabled ? group : Group.OTHER;
        showReason = settings.get(REASON);
        int alpha = (int) ((settings.get(STRENGTH) * 255 + 50) / 100);
        colour = OptionalInt.of((alpha << 24) | BLACK);
    }

    private String island() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
    }

    private OptionalInt tint(int slot, SkyblockItem item, Menu menu) {
        if (active == Group.OTHER) return OptionalInt.empty();
        if (menu != current && (!current.type().equals(menu.type()) || !current.title().equals(menu.title()))) {
            return OptionalInt.empty();
        }
        long version = prices.version();
        if (judgedVersion != version) {
            // The item list can arrive while the menu stays open, and nothing repaints it.
            judgedVersion = version;
            Arrays.fill(judged, null);
            forgetDrawn();
        }
        if (items[slot] != item) {
            Reason reason = reason(slot, item);
            SkyblockItem previous = items[slot];
            items[slot] = item;
            // A moved stack may already have been drawn in its new slot this frame.
            if (reasons[slot] != null && !stillPresent(previous)) dimmed.remove(previous);
            reasons[slot] = reason;
            if (reason != null) dimmed.put(item, reason);
        }
        return reasons[slot] == null ? OptionalInt.empty() : colour;
    }

    private Reason reason(int slot, SkyblockItem item) {
        if (judgedFor != active) {
            Arrays.fill(judged, null);
            judgedFor = active;
        }
        if (judged[slot] != item) {
            judged[slot] = item;
            verdicts[slot] = MenuFocusRules.reason(item, active, prices).orElse(null);
        }
        return verdicts[slot];
    }

    private boolean stillPresent(SkyblockItem previous) {
        for (SkyblockItem item : items) {
            if (item == previous) return true;
        }
        return false;
    }
}
