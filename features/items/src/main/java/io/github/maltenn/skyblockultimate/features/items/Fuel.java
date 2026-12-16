package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemBar;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A zero capacity means only the raw counter is known. Lore wording unverified pending a recording. */
record Fuel(long remaining, long capacity) {
    private static final String AMOUNT = "((?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?[kM]?)";
    private static final String RATIO = ":\\s*" + AMOUNT + "\\s*/\\s*" + AMOUNT;
    private static final Pattern DRILL = Pattern.compile("Fuel" + RATIO, Pattern.CASE_INSENSITIVE);
    private static final Pattern PICK = Pattern.compile("(?:Durability|Uses(?: Remaining)?)" + RATIO,
            Pattern.CASE_INSENSITIVE);

    static Optional<Fuel> read(SkyblockItem item, boolean drills, boolean picks) {
        boolean pick = item.id().equals("PICKONIMBUS");
        if (pick ? !picks : !drills || !isDrill(item)) {
            return Optional.empty();
        }
        long current = counter(item.attributes().get(pick ? "pickonimbus_durability" : "drill_fuel"));
        if (pick && current < 0) {
            return Optional.empty();
        }
        for (String line : item.lore()) {
            if (line.length() > 100) {
                continue;
            }
            Matcher match = (pick ? PICK : DRILL).matcher(line.strip());
            if (match.matches()) {
                long max = amount(match.group(2));
                long left = current >= 0 ? current : amount(match.group(1));
                if (max > 0 && left >= 0) {
                    return Optional.of(new Fuel(left, max));
                }
            }
        }
        return current < 0 ? Optional.empty() : Optional.of(new Fuel(current, pick ? 2000 : 0));
    }

    private static boolean isDrill(SkyblockItem item) {
        return item.attributes().containsKey("drill_fuel") || item.type().equals("DRILL")
                || item.id().contains("DRILL");
    }

    private static long counter(Object value) {
        if (value instanceof Number number) {
            double n = number.doubleValue();
            if (n >= 0 && n < 0x1p63 && n == Math.rint(n)) {
                return number.longValue();
            }
        } else if (value instanceof String text && text.length() <= 19 && text.matches("[0-9]+")) {
            return amount(text);
        }
        return -1;
    }

    private static long amount(String text) {
        int power = switch (Character.toLowerCase(text.charAt(text.length() - 1))) {
            case 'k' -> 3;
            case 'm' -> 6;
            default -> 0;
        };
        String digits = power == 0 ? text : text.substring(0, text.length() - 1);
        try {
            return new BigDecimal(digits.replace(",", "")).movePointRight(power).longValueExact();
        } catch (NumberFormatException | ArithmeticException ignored) {
            return -1;
        }
    }

    double percent() {
        return Math.min(100, 100.0 * remaining / capacity);
    }

    ItemBar bar() {
        float fill = (float) (percent() / 100);
        int green = Math.round(fill * 255);
        return new ItemBar(fill, ((255 - green) << 16) | (green << 8));
    }
}
