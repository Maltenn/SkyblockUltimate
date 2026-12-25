package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.link.Links;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import java.net.URI;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "items.price_history")
public final class PriceHistory implements Feature {
    public static final Setting<String> OPEN = Setting.choice("items.price_history.open", "confirm", "confirm", "chat");

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var prices = context.service(Prices.class);
        var links = context.service(Links.class);
        var alerts = context.service(Alerts.class);
        var clock = context.service(InstantSource.class);
        var triggers = context.service(Triggers.class);
        var recent = new HashMap<URI, Long>();
        context.on(ItemKeyPressed.class, event -> {
            if (!event.action().equals("history")) return;
            var result = HistoryUrls.resolve(event, event.item().map(prices::priceKey).orElse(""));
            if (result.isEmpty()) {
                if (event.menuTitle().isEmpty() && event.item().isEmpty()) {
                    alerts.chat("Hold an item or type a name: /sbu history hyperion");
                }
                return;
            }
            var target = result.get();
            var link = target.link();
            long now = clock.millis();
            recent.values().removeIf(time -> now - time >= 1000 || time > now);
            if (recent.putIfAbsent(link.uri(), now) != null) return;
            if (settings.get(OPEN).equals("chat")) {
                links.offer("Price history: " + target.name(), List.of(link));
            } else {
                links.confirm(link);
            }
            triggers.fire(Id.of("items.price_history_opened"), Map.of("name", target.name(), "id", target.id()));
        });
    }
}
