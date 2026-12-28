package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Stops the player's own first click when it refuses a visitor worth keeping or accepts an offer that loses coins.
 * One more click within 3 seconds goes through. Nothing is sent or clicked for the player.
 */
@RegisterFeature(id = "garden.visitor_guard", islands = {"garden"}, ownOnly = true, enabledByDefault = false)
public final class VisitorGuard implements Feature, ItemGuard.Guard {
    private static final String PREFIX = "garden.visitor_guard.";
    public static final Setting<Boolean> REFUSE = Setting.toggle(PREFIX + "refuse", true);
    public static final Setting<Boolean> NEW = Setting.toggle(PREFIX + "new_visitors", true).onlyIf(REFUSE);
    public static final Setting<Boolean> LOSS = Setting.toggle(PREFIX + "loss", true);
    public static final Setting<Long> LOSS_FROM = Setting.wholeNumber(PREFIX + "loss_from", 10_000, 1, 1_000_000_000L)
            .onlyIf(LOSS);
    static final Id STOPPED = Id.of("garden.visitor_stopped");

    private Values values;
    private Settings settings;
    private Prices prices;
    private SkyblockState state;
    private Triggers triggers;

    @Override
    public void activate(FeatureContext context) {
        GardenReadings.VISITORS.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        state = context.service(SkyblockState.class);
        triggers = context.service(Triggers.class);
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
    }

    @Override
    public Optional<String> reason(SkyblockItem item, Action action) {
        if (action != Action.MENU) return Optional.empty();
        String name = item.name().strip();
        boolean refuses = settings.get(REFUSE) && VisitorWorldPatterns.REFUSE.compiled().matcher(name).matches();
        boolean accepts = settings.get(LOSS) && VisitorOffer.ACCEPT.compiled().matcher(name).matches();
        if (!refuses && !accepts) return Optional.empty();
        var menu = state.menu();
        var offer = offer(menu);
        if (offer.isEmpty()) return Optional.empty();
        boolean fresh = VisitorWorld.firstVisit(menu);
        var rares = VisitorWorld.rares(offer.get(), settings, prices, values);
        if (refuses) {
            if (!rares.isEmpty()) return Optional.of("rare reward, " + rares.getFirst().item());
            return fresh && settings.get(NEW) ? Optional.of("this visitor is new to you") : Optional.empty();
        }
        // A rare reward or a first visit is worth more than its coins.
        if (fresh || !rares.isEmpty()) return Optional.empty();
        var fees = VisitorQuote.Fees.of(values);
        // Without a price for everything the profit is empty, and that is no loss.
        double profit = VisitorQuote.price(offer.get(), prices, settings.get(VisitorValue.PRICE_SOURCE).equals("order"),
                VisitorQuote.best(prices, fees), fees).profit().orElse(0);
        return -profit >= settings.get(LOSS_FROM)
                ? Optional.of("costs " + GardenHud.compact(Math.round(-profit)) + " coins more than it pays") : Optional.empty();
    }

    private Optional<VisitorOffer> offer(Optional<Menu> menu) {
        return menu.flatMap(open -> VisitorOffer.read(open, values.get(Visitors.NAMES).orElse("")));
    }

    @Override
    public Runnable blocked(List<SkyblockItem> items, Action action) {
        String button = items.getFirst().name();
        triggers.fire(STOPPED, Map.of("name", offer(state.menu()).map(VisitorOffer::name).orElse(""), "button", button));
        return () -> {};
    }
}
