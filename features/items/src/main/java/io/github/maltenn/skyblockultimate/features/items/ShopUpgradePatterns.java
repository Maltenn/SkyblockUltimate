package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Account and profile upgrades in the Community Shop. The keys of time units are ours: no reference shows a full lore. */
final class ShopUpgradePatterns {
    /** Source: SkyHanni UpgradeReminder.kt fame.upgrades.account and .profile; OBSERVED */
    static final TextPattern KIND = TextPattern.of("items.shop_upgrade.kind", "(?<kind>Account|Profile) Upgrade",
            "Account Upgrade", "Profile Upgrade");
    /** Source: SkyHanni UpgradeReminder.kt fame.upgrades.duration; OBSERVED, its time format UNVERIFIED */
    static final TextPattern DURATION = TextPattern.of("items.shop_upgrade.duration", "Duration: (?<time>.+)",
            "Duration: 1d", "Duration: 4 Days", "Duration: Instant!");
    /** Source: SkyHanni UpgradeReminder.kt foundActiveUpgrade, Skyblocker CommunityShopAdder.java (with a way to pay for the rest); OBSERVED */
    static final TextPattern RUNNING = TextPattern.of("items.shop_upgrade.running",
            "Currently upgrading!|Click to instantly upgrade!", "Currently upgrading!", "Click to instantly upgrade!");
    /** Source: SkyHanni UpgradeReminder.kt fame.upgrades; OBSERVED */
    static final TextPattern STARTABLE = TextPattern.of("items.shop_upgrade.startable", "Click to start upgrade!",
            "Click to start upgrade!");
    /** Source: SkyHanni UpgradeReminder.kt foundActiveUpgrade; OBSERVED */
    static final TextPattern DONE = TextPattern.of("items.shop_upgrade.done", "Click to claim!", "Click to claim!");
    /** Source: SkyHanni UpgradeReminder.kt fame.upgrades.started; OBSERVED */
    static final TextPattern STARTED = TextPattern.anchored("chat.items.shop_upgrade_started", " upgrade!",
            "You started the (?<name>.+) upgrade!", "You started the Minion Slots V upgrade!");
    /** Source: SkyHanni UpgradeReminder.kt fame.upgrades.claimed; OBSERVED */
    static final TextPattern CLAIMED = TextPattern.anchored("chat.items.shop_upgrade_claimed", " upgrade!",
            "You claimed the (?<name>.+) upgrade!", "You claimed the Minion Slots V upgrade!");

    private static final Pattern UNIT = Pattern.compile("(\\d{1,4}) ?(d|h|m|s)[a-z]*");

    enum Status { IDLE, STARTABLE, RUNNING, DONE }

    /** One upgrade in the shop. {@code seconds} is zero when it is instant or its time is not known. */
    record Offer(String name, boolean account, long seconds, Status status) {
        boolean active() {
            return status == Status.RUNNING || status == Status.DONE;
        }
    }

    private ShopUpgradePatterns() {}

    static Optional<Offer> read(MenuItem item) {
        String kind = null;
        long seconds = 0;
        Status status = Status.IDLE;
        for (String raw : item.lore()) {
            String line = raw.strip();
            var type = KIND.compiled().matcher(line);
            var time = DURATION.compiled().matcher(line);
            if (type.matches()) kind = type.group("kind");
            else if (time.matches()) seconds = seconds(time.group("time"));
            else if (RUNNING.compiled().matcher(line).matches()) status = Status.RUNNING;
            else if (DONE.compiled().matcher(line).matches()) status = Status.DONE;
            else if (STARTABLE.compiled().matcher(line).matches()) status = Status.STARTABLE;
        }
        return kind == null || item.name().isBlank() ? Optional.empty()
                : Optional.of(new Offer(item.name().strip(), kind.equals("Account"), seconds, status));
    }

    static long seconds(String text) {
        long sum = 0;
        var part = UNIT.matcher(text.toLowerCase(Locale.ROOT));
        while (part.find()) {
            sum += Long.parseLong(part.group(1)) * switch (part.group(2)) {
                case "d" -> 86_400;
                case "h" -> 3_600;
                case "m" -> 60;
                default -> 1;
            };
        }
        return sum;
    }
}
