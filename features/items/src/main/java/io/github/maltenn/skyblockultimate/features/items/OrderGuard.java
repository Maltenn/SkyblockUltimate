package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;

/**
 * One more click before a Bazaar order that is worse than trading at once: a buy order above the instant
 * buy price, a sell offer below the instant sell price. Nothing is sent or changed for the player.
 */
@RegisterFeature(id = "items.order_guard")
public final class OrderGuard implements Feature, ItemGuard.Guard {
    private static final String ID = "items.order_guard";
    public static final Setting<Long> PERCENT = Setting.wholeNumber(ID + ".percent", 10, 1, 90);
    public static final Setting<Long> MIN_LOSS = Setting.wholeNumber(ID + ".min_loss", 100_000, 0, 1_000_000_000);

    private Settings settings;
    private Prices prices;
    private SkyblockState state;
    private InstantSource clock;
    private MenuItem shown;
    private List<Tooltips.MenuLine> lines = List.of();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        state = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        shown = null;
        context.on(PricesUpdated.class, ignored -> shown = null);
        context.on(MenuChanged.class, ignored -> shown = null);
        context.own(settings.onChange(PERCENT, ignored -> shown = null));
        context.own(settings.onChange(MIN_LOSS, ignored -> shown = null));
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), (menu, item) -> {
            if (!OrderCheck.confirming(menu.title())) return List.of();
            if (!item.equals(shown)) {
                shown = item;
                lines = verdict(item.skyblockId().orElse(""), item.name(), item.lore()).map(found -> List.of(new Tooltips.MenuLine(found.line(),
                        new TooltipLine(sentence(found.verdict().text()), TooltipLine.RED)))).orElse(List.of());
            }
            return lines;
        }));
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
    }

    private record Found(int line, OrderCheck.Verdict verdict) {}

    private Optional<Found> verdict(String id, String name, List<String> lore) {
        return OrderCheck.read(id, name, lore).flatMap(order -> OrderCheck.judge(order, prices, settings.get(PERCENT),
                settings.get(MIN_LOSS), clock.instant()).map(verdict -> new Found(order.line(), verdict)));
    }

    private static String sentence(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    @Override
    public Optional<String> reason(SkyblockItem item, Action action) {
        if (action != Action.MENU || state.menu().filter(menu -> OrderCheck.confirming(menu.title())).isEmpty()) {
            return Optional.empty();
        }
        return verdict(prices.priceKey(item), item.name(), item.lore()).map(found -> found.verdict().text());
    }
}
