package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.util.Optional;
import java.util.OptionalLong;

/** A fee read from this listing. Estimates are only for comparisons and /sbu fee. */
record ListingTime(int hours, long coins) {
    /** Source: live recording 2026-12-17; VERIFIED for 6 Hours on BIN. Days, singular, mixed and classic assumed. */
    static final TextPattern DURATION = TextPattern.of("menu.items.listing_duration",
            "Duration: (?=[0-9])(?:(?<days>[0-9]{1,2}) Days?(?:,? (?=[0-9])|$))?(?:(?<hours>[0-9]{1,3}) Hours?)?",
            "Duration: 6 Hours");
    /** Source: live recording 2026-12-17; VERIFIED for +45 coins. Commas and singular assumed. */
    static final TextPattern FEE = TextPattern.of("menu.items.listing_time_fee",
            "Extra fee: \\+(?<coins>[0-9]{1,3}(?:,[0-9]{3}){1,5}|[0-9]{1,18}) coins?",
            "Extra fee: +45 coins");

    static Optional<ListingTime> read(Menu menu) {
        for (var item : menu.items()) {
            if (!item.itemId().equals("minecraft:clock")) continue;
            var match = DURATION.compiled().matcher(item.name().strip());
            if (!match.matches()) continue;
            int days = match.group("days") == null ? 0 : Integer.parseInt(match.group("days"));
            String rest = match.group("hours");
            int hours = days * 24 + (rest == null ? 0 : Integer.parseInt(rest));
            if (hours <= 0) continue;
            for (String line : item.lore()) {
                var fee = FEE.compiled().matcher(line.strip());
                if (fee.matches()) {
                    long coins = AuctionListing.coins(fee);
                    if (coins > 0) return Optional.of(new ListingTime(hours, coins));
                }
            }
        }
        return Optional.empty();
    }

    /** Player reports in docs/game/guides/trading.md. No interpolation between known times. */
    static OptionalLong estimate(int hours) {
        return switch (hours) {
            case 1 -> OptionalLong.of(20);
            case 6 -> OptionalLong.of(45);
            case 12 -> OptionalLong.of(100);
            case 24 -> OptionalLong.of(350);
            case 48 -> OptionalLong.of(1_200);
            default -> hours >= 84 && hours <= 14 * 24
                    ? OptionalLong.of(200L * hours - 12_000) : OptionalLong.empty();
        };
    }

    static String label(int hours) {
        int days = hours / 24;
        int rest = hours % 24;
        if (days == 0) return hours + (hours == 1 ? " hour" : " hours");
        if (rest == 0) return days + (days == 1 ? " day" : " days");
        return SkyblockCalendar.countdown(hours * 3_600L);
    }

    Optional<String> comparison(long price) {
        if (coins < 1_000 || coins < price * .02) return Optional.empty();
        for (int shorter : new int[] {48, 24, 12, 6, 1}) {
            if (shorter >= hours) continue;
            long cost = estimate(shorter).orElseThrow();
            if (cost < coins) return Optional.of(label(shorter) + " ~" + ListingFees.exact(cost)
                    + ", " + label(hours) + " " + ListingFees.exact(coins));
        }
        return Optional.empty();
    }
}
