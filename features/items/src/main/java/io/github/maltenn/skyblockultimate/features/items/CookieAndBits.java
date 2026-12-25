package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.regex.Matcher;


/**
 * Booster Cookie and Bits (roadmap M2, economy 6): a HUD line with the Bits on hand and the time
 * left on the Cookie Buff (from the tab list's Cookie Buff widget, else the tab footer), and in the Bits shop a tooltip
 * line with coins per Bit, so the best thing to buy with Bits is easy to see.
 *
 * <p>Whole months in tab text use a 30-day estimate.
 */
@RegisterFeature(id = "items.cookie_bits")
public final class CookieAndBits implements Feature {
    /** Seconds left on the Cookie Buff; 0 when it is not active. */
    public static final ValueKey<Long> COOKIE_SECONDS = ValueKey.of("cookie.seconds_left", Long.class);
    static final String WIDGET = "Cookie Buff";

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        ValuePublisher<Long> cookie = context.own(values.publish(COOKIE_SECONDS));
        SkyblockState sky = context.service(SkyblockState.class);
        boolean[] widget = {false};
        // Hypixel always shows the buff in the tab footer ("Cookie Buff" then "12 days, 10 hours", live recording
        // 2026-12-14-menus.jsonl.gz; Skyblocker EffectWidget and SkyHanni TabListReader read it there); the widget
        // only exists when the player adds it in /tab, so it wins when present.
        Runnable footer = () -> {
            if (widget[0]) return;
            OptionalLong seconds = footerSeconds(sky.tabList().footer());
            if (seconds.isPresent()) cookie.set(seconds.getAsLong());
            else cookie.clear();
        };
        context.scheduler().every(20, footer);
        context.on(TabWidgetChanged.class, e -> {
            if (WIDGET.equals(e.name())) {
                widget[0] = e.widget().isPresent();
                if (e.widget().isEmpty()) {
                    footer.run();
                } else {
                    OptionalLong seconds = cookieSeconds(e.widget().get().headerValue(), e.widget().get().lines());
                    if (seconds.isPresent()) {
                        cookie.set(seconds.getAsLong());
                    } else {
                        cookie.clear();
                    }
                }
            }
        });
        Prices prices = context.service(Prices.class);
        context.own(context.service(Tooltips.class).add(context.featureId(), item -> coinsPerBit(item, prices)));
        context.own(context.service(Hud.class).add(HudWidget.builder("items.cookie_bits")
                .name("hud.items.cookie_bits")
                .placement(Placement.below(Id.of("everyday.coin_tracker"), 4))
                .content(CookieAndBits::content)
                .hiddenByDefault() // density first: the player adds it in the editor
                .rows(1) // the buff; Bits (on the sidebar) wait for the details key
                .preview(SkyblockValues.BITS, 12_500L)
                .preview(COOKIE_SECONDS, 3L * 86_400 + 4 * 3_600)
                .build()));
    }

    /** The Booster Cookie's symbol: the catalog's cookie, else the vanilla one. */
    static final String COOKIE_ICON = "cookie";
    /** Bits' symbol: the diamond the Booster Cookie menu shows them with. */
    static final String BITS_ICON = "diamond";

    static Element content(ValueReader values) {
        Optional<Long> bits = values.get(SkyblockValues.BITS);
        Optional<Long> cookie = values.get(COOKIE_SECONDS);
        if (bits.isEmpty() && cookie.isEmpty()) {
            return Element.EMPTY;
        }
        // One row; Bits are on the sidebar already, so they wait for the details key (density first).
        // Round 5: symbols instead of words, the cookie and the diamond the Booster Cookie menu shows Bits with.
        Element buff = cookie.map(s -> s <= 0 ? Ui.itemRow(COOKIE_ICON, "Booster Cookie", "Off", Tone.WARNING)
                : Ui.itemRow(COOKIE_ICON, "Booster Cookie", duration(s) + " left", Tone.NEUTRAL)).orElse(Element.EMPTY);
        return Ui.card(Element.EMPTY, List.of(buff,
                Ui.itemRow(BITS_ICON, "Bits", bits.map(Format::shortNumber).orElse("Not read yet"), Tone.NEUTRAL)));
    }

    /**
     * The widget shows the time left as {@code 3d 4h 12m} (on the header line or the line below)
     * or says the buff is not active.
     */
    static OptionalLong cookieSeconds(String headerValue, List<String> lines) {
        for (String text : prepend(headerValue, lines)) {
            if (ItemPatterns.INACTIVE.compiled().matcher(text).matches()) {
                return OptionalLong.of(0);
            }
            Matcher part = ItemPatterns.DURATION_PART.compiled().matcher(text);
            long seconds = 0;
            boolean any = false;
            while (part.find()) {
                any = true;
                long amount = Long.parseLong(part.group(1));
                seconds += switch (part.group(2).toLowerCase(java.util.Locale.ROOT)) {
                    case "month", "months" -> amount * 30 * 86_400;
                    case "y", "year", "years" -> amount * 365 * 86_400;
                    case "d", "day", "days" -> amount * 86_400;
                    case "h", "hour", "hours" -> amount * 3_600;
                    case "m", "minute", "minutes" -> amount * 60;
                    default -> amount;
                };
            }
            if (any) {
                return OptionalLong.of(seconds);
            }
        }
        return OptionalLong.empty();
    }

    /** The buff in the tab footer: the lines after "Cookie Buff" up to the next blank line. */
    static OptionalLong footerSeconds(List<String> footer) {
        for (int i = 0; i < footer.size(); i++) {
            if (!WIDGET.equals(footer.get(i).strip())) continue;
            int end = i + 1;
            while (end < footer.size() && !footer.get(end).isBlank()) end++;
            return end == i + 1 ? OptionalLong.empty() : cookieSeconds("", footer.subList(i + 1, end));
        }
        return OptionalLong.empty();
    }

    private static List<String> prepend(String first, List<String> rest) {
        java.util.ArrayList<String> all = new java.util.ArrayList<>();
        all.add(first);
        all.addAll(rest);
        return all;
    }

    static List<TooltipLine> coinsPerBit(SkyblockItem item, Prices prices) {
        List<String> lore = item.lore();
        for (int i = 0; i + 1 < lore.size(); i++) {
            if (!ItemMatches.matches(EssencePatterns.LABEL, lore.get(i).strip(), "Cost")) {
                continue;
            }
            Matcher cost = ItemPatterns.BITS_COST.compiled().matcher(lore.get(i + 1).strip());
            if (!cost.matches()) {
                return List.of();
            }
            long bits = Long.parseLong(cost.group(1).replace(",", ""));
            OptionalDouble value = prices.value(item);
            if (bits <= 0 || value.isEmpty()) {
                return List.of();
            }
            double stack = value.getAsDouble() * Math.max(1, item.count());
            return List.of(new TooltipLine("Coins per Bit: " + Format.coins(stack / bits),
                    TooltipLine.AQUA));
        }
        return List.of();
    }

    static String duration(long seconds) {
        long days = seconds / 86_400;
        long hours = seconds % 86_400 / 3_600;
        long minutes = seconds % 3_600 / 60;
        if (days > 0) {
            return days + "d " + hours + "h";
        }
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        return minutes + "m";
    }
}
