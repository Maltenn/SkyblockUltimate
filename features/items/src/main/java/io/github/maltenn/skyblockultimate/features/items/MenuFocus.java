package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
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
import java.util.OptionalInt;

@RegisterFeature(id = "items.menu_focus")
public final class MenuFocus implements Feature {
    public static final Setting<Boolean> AUCTION = Setting.toggle("items.menu_focus.auction", true);
    public static final Setting<Boolean> BAZAAR = Setting.toggle("items.menu_focus.bazaar", true);
    public static final Setting<Boolean> TRADE = Setting.toggle("items.menu_focus.trade", true);
    public static final Setting<Boolean> ACCESSORY_BAG = Setting.toggle("items.menu_focus.accessory_bag", true);
    public static final Setting<Boolean> SACK_OF_SACKS = Setting.toggle("items.menu_focus.sack_of_sacks", true);
    public static final Setting<Boolean> REASON = Setting.toggle("items.menu_focus.reason", true);
    public static final Setting<Long> STRENGTH = Setting.wholeNumber("items.menu_focus.strength", 55, 20, 85);
    private static final int BLACK = 0x000000;

    private final SkyblockItem[] items = new SkyblockItem[36];
    private final Reason[] reasons = new Reason[36];
    // Only player snapshots that actually received a tint, never equal copies in the menu.
    private final IdentityHashMap<SkyblockItem, Reason> dimmed = new IdentityHashMap<>();
    private Settings settings;
    private SkyblockState state;
    private PriceFacts prices;
    private Group active = Group.OTHER;
    private Menu current;
    private OptionalInt colour;
    private boolean showReason;

    public MenuFocus() {}

    MenuFocus(PriceFacts prices) {
        this.prices = prices;
    }

    record Market(Prices prices) implements PriceFacts {
        @Override public boolean loaded() {
            return prices.bazaarUpdated().isPresent();
        }

        @Override public boolean product(String id) {
            return prices.bazaarSell(id).isPresent() || prices.bazaarBuy(id).isPresent();
        }

        @Override public String key(SkyblockItem item) {
            return prices.priceKey(item);
        }
    }

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        state = context.service(SkyblockState.class);
        if (prices == null) prices = new Market(context.service(Prices.class));
        for (var setting : List.of(AUCTION, BAZAAR, TRADE, ACCESSORY_BAG, SACK_OF_SACKS, REASON)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(settings.onChange(STRENGTH, ignored -> refresh()));
        context.on(MenuChanged.class, event -> refresh());
        context.on(GameContextChanged.class, event -> refresh());
        context.own(context.service(Values.class).observe(SkyblockValues.SERVER, ignored -> refresh()));
        context.on(PricesUpdated.class, event -> {
            if (event.source() == PricesUpdated.Source.BAZAAR) refresh();
        });
        refresh();
        context.own(context.service(SlotOverlays.class).addPlayerSlotTints(context.featureId(), this::tint));
        context.own(context.service(Tooltips.class).add(context.featureId(), item -> {
            Reason reason = showReason ? dimmed.get(item) : null;
            return reason == null ? List.of() : List.of(new TooltipLine(reason.text, TooltipLine.GRAY));
        }));
    }

    private void refresh() {
        Arrays.fill(items, null);
        Arrays.fill(reasons, null);
        dimmed.clear();
        current = state.menu().orElse(null);
        Group group = current == null ? Group.OTHER : MenuFocusRules.group(current.type(), current.title());
        boolean enabled = switch (group) {
            case AUCTION -> settings.get(AUCTION);
            case BAZAAR -> settings.get(BAZAAR);
            case TRADE -> settings.get(TRADE);
            case ACCESSORY_BAG -> settings.get(ACCESSORY_BAG);
            case SACK_OF_SACKS -> settings.get(SACK_OF_SACKS);
            case OTHER -> false;
        };
        active = enabled ? group : Group.OTHER;
        showReason = settings.get(REASON);
        int alpha = (int) ((settings.get(STRENGTH) * 255 + 50) / 100);
        colour = OptionalInt.of((alpha << 24) | BLACK);
    }

    private OptionalInt tint(int slot, SkyblockItem item, Menu menu) {
        if (active == Group.OTHER) return OptionalInt.empty();
        if (menu != current && (!current.type().equals(menu.type()) || !current.title().equals(menu.title()))) {
            return OptionalInt.empty();
        }
        if (items[slot] != item) {
            Reason reason = MenuFocusRules.reason(item, active, prices).orElse(null);
            SkyblockItem previous = items[slot];
            items[slot] = item;
            // A moved stack may already have been drawn in its new slot this frame.
            if (reasons[slot] != null && !stillPresent(previous)) dimmed.remove(previous);
            reasons[slot] = reason;
            if (reason != null) dimmed.put(item, reason);
        }
        return reasons[slot] == null ? OptionalInt.empty() : colour;
    }

    private boolean stillPresent(SkyblockItem previous) {
        for (SkyblockItem item : items) {
            if (item == previous) return true;
        }
        return false;
    }
}
