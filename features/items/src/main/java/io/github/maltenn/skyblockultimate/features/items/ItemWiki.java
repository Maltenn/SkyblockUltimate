package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.link.Links;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "items.wiki")
public final class ItemWiki implements Feature {
    public static final Setting<String> DESTINATION = Setting.choice("items.wiki.destination", "fandom",
            "fandom", "official", "custom");
    public static final Setting<String> CUSTOM_PAGE = Setting.text("items.wiki.custom_page", "").onlyIf(DESTINATION, "custom");
    public static final Setting<String> CUSTOM_SEARCH = Setting.text("items.wiki.custom_search", "").onlyIf(DESTINATION, "custom");
    /**
     * How a page opens. "auto" (default) asks to open it at once when the key is pressed in a menu,
     * where chat is hidden (the 2026-12-17 playtest: F4 looked like it did nothing), and offers the
     * links in chat for {@code /sbu wiki}.
     */
    public static final Setting<String> OPEN = Setting.choice("items.wiki.open", "auto", "auto", "chat", "confirm");
    public static final Setting<Boolean> MENUS = Setting.toggle("items.wiki.menus", true);

    private final Map<String, Long> recent = new HashMap<>();
    private boolean warned;

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var prices = context.service(Prices.class);
        var links = context.service(Links.class);
        var alerts = context.service(Alerts.class);
        var clock = context.service(InstantSource.class);
        context.on(ItemKeyPressed.class, event -> {
            if (!event.action().equals("wiki")) return;
            if (event.item().isEmpty() && event.menuTitle().isPresent() && !settings.get(MENUS)) return;
            var result = WikiTitles.resolve(event, prices::nameForId);
            if (result.isEmpty()) {
                if (event.menuTitle().isEmpty() && event.item().isEmpty() && WikiTitles.clean(event).isEmpty()) {
                    alerts.chat("Hold an item or type a name: /sbu wiki hyperion");
                }
                return;
            }
            var target = result.get();
            long now = clock.millis();
            recent.values().removeIf(time -> now - time >= 1000 || time > now);
            if (recent.putIfAbsent(target.title(), now) != null) return;

            var urls = WikiUrls.build(settings.get(DESTINATION), settings.get(CUSTOM_PAGE),
                    settings.get(CUSTOM_SEARCH), target);
            if (urls.fallback() && !warned) {
                warned = true;
                alerts.chat("Your own wiki address does not work, so Fandom opens. Both must start with https://, with {title} in the page and {query} in the search");
            }
            String open = settings.get(OPEN);
            if (open.equals("confirm") || open.equals("auto") && event.menuTitle().isPresent()) {
                links.confirm(urls.page());
            } else {
                links.offer("Wiki: " + target.title(), List.of(urls.page(), urls.search()));
            }
        });
    }
}
