package io.github.maltenn.skyblockultimate.features.items;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** The price alerts that went off, newest first, as one line of text: {@code 1798200000~BOOSTER_COOKIE<8900000}. */
final class AlertLog {
    static final int LIMIT = 20;
    private static final Pattern ENTRY = Pattern.compile(
            "(?<at>[0-9]{1,11})~(?<id>[^<>,]{1,80})(?<side>[<>])(?<price>[0-9]{1,14}(?:[.][0-9]{1,2})?)");

    /** @param at in seconds since 1970 */
    record Fired(long at, String id, boolean below, double price) {
        String ago(long now) {
            long minutes = Math.max(0, now - at) / 60;
            if (minutes < 1) return "just now";
            if (minutes < 60) return minutes + "m ago";
            return minutes < 48 * 60 ? minutes / 60 + "h ago" : minutes / 1440 + "d ago";
        }
    }

    private AlertLog() {}

    static List<Fired> parse(String text) {
        var found = new ArrayList<Fired>();
        for (String part : text.split(",")) {
            var match = ENTRY.matcher(part.strip());
            if (!match.matches() || found.size() >= LIMIT) continue;
            found.add(new Fired(Long.parseLong(match.group("at")), match.group("id"), match.group("side").equals("<"),
                    Double.parseDouble(match.group("price"))));
        }
        return List.copyOf(found);
    }

    static String save(List<Fired> log) {
        return log.stream().limit(LIMIT).map(fired -> fired.at() + "~" + fired.id() + (fired.below() ? "<" : ">")
                + BigDecimal.valueOf(Math.round(fired.price() * 100), 2).stripTrailingZeros().toPlainString())
                .collect(Collectors.joining(","));
    }

    static Optional<Fired> last(List<Fired> log, AlertList.Alert alert) {
        return log.stream().filter(fired -> fired.id().equals(alert.id()) && fired.below() == alert.below()).findFirst();
    }
}
