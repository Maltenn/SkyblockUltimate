package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Matcher;

/**
 * The time left on the Cookie Buff as {@code cookie.seconds_left}, from the tab list. Bits, the coins a death takes
 * and the cookie card read it, in two modules: each joins {@link #READING}, so none depends on another's switch.
 */
@Experimental
public final class CookieBuff implements Feature {
    /** Seconds left on the Cookie Buff; 0 when it is not active. */
    public static final ValueKey<Long> SECONDS = ValueKey.of("cookie.seconds_left", Long.class);
    public static final SharedReading<CookieBuff> READING = new SharedReading<>(CookieBuff::new);
    /** Source: SkyHanni TextHelperTest.kt; OBSERVED */
    public static final TextPattern DURATION_PART = TextPattern.of("items.cookie.duration_part",
            "(?i)(?<![0-9])([0-9]{1,9}) *(months?|years?|days?|hours?|minutes?|seconds?|[ydhms])(?![a-z])",
            "10 months", "19 days", "140d", "8h", "35m", "36s");
    /** Source: SkyHanni BitsApi.kt (sbmenunocookieactive, cookiemenucookieactive); OBSERVED */
    public static final TextPattern INACTIVE = TextPattern.of("items.cookie.inactive",
            "(?i).*(?:not active|do not currently have a).*", "Status: Not active!", "You do not currently have a");
    /** Source: Skyblocker BitsHelper.java; OBSERVED */
    public static final TextPattern BITS_COST = TextPattern.of("items.cookie.bits_cost",
            "([0-9][0-9,]{0,17}) Bits", "5,000 Bits", "10 Bits");
    private static final String WIDGET = "Cookie Buff";

    private CookieBuff() {}

    @Override
    public void activate(FeatureContext context) {
        ValuePublisher<Long> cookie = context.own(context.service(Values.class).publish(SECONDS));
        SkyblockState sky = context.service(SkyblockState.class);
        boolean[] widget = {false};
        // Hypixel always shows the buff in the tab footer ("Cookie Buff" then "12 days, 10 hours", live recording
        // 2026-12-14-menus.jsonl.gz; Skyblocker EffectWidget and SkyHanni TabListReader read it there); the widget
        // only exists when the player adds it in /tab, so it wins when present.
        Runnable footer = () -> {
            if (!widget[0]) set(cookie, footer(sky.tabList().footer()));
        };
        context.scheduler().every(20, footer);
        context.on(TabWidgetChanged.class, e -> {
            if (!WIDGET.equals(e.name())) return;
            widget[0] = e.widget().isPresent();
            if (e.widget().isEmpty()) footer.run();
            else set(cookie, time(e.widget().get().headerValue(), e.widget().get().lines()));
        });
    }

    private static void set(ValuePublisher<Long> cookie, OptionalLong seconds) {
        if (seconds.isPresent()) cookie.set(seconds.getAsLong());
        else cookie.clear();
    }

    /**
     * The widget shows the time left as {@code 3d 4h 12m} (on the header line or the line below)
     * or says the buff is not active.
     */
    public static OptionalLong time(String headerValue, List<String> lines) {
        var all = new ArrayList<String>();
        all.add(headerValue);
        all.addAll(lines);
        for (String text : all) {
            if (INACTIVE.compiled().matcher(text).matches()) return OptionalLong.of(0);
            Matcher part = DURATION_PART.compiled().matcher(text);
            long seconds = 0;
            boolean any = false;
            while (part.find()) {
                any = true;
                long amount = Long.parseLong(part.group(1));
                seconds += switch (part.group(2).toLowerCase(Locale.ROOT)) {
                    case "month", "months" -> amount * 30 * 86_400;
                    case "y", "year", "years" -> amount * 365 * 86_400;
                    case "d", "day", "days" -> amount * 86_400;
                    case "h", "hour", "hours" -> amount * 3_600;
                    case "m", "minute", "minutes" -> amount * 60;
                    default -> amount;
                };
            }
            if (any) return OptionalLong.of(seconds);
        }
        return OptionalLong.empty();
    }

    /** The buff in the tab footer: the lines after "Cookie Buff" up to the next blank line. */
    public static OptionalLong footer(List<String> footer) {
        for (int i = 0; i < footer.size(); i++) {
            if (!WIDGET.equals(footer.get(i).strip())) continue;
            int end = i + 1;
            while (end < footer.size() && !footer.get(end).isBlank()) end++;
            return end == i + 1 ? OptionalLong.empty() : time("", footer.subList(i + 1, end));
        }
        return OptionalLong.empty();
    }
}
