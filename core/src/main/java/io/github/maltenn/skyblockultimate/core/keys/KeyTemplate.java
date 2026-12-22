package io.github.maltenn.skyblockultimate.core.keys;

import java.math.BigDecimal;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Single-pass substitution. Values can supply arguments only. */
public final class KeyTemplate {
    private static final Pattern SLOT = Pattern.compile("\\{([a-z][a-z0-9_]*(?:\\.[a-z0-9_]+)*)}");
    private static final Pattern SAFE = Pattern.compile("[\\p{L}\\p{N} ._'-]{1,48}");

    private KeyTemplate() {}

    public record Result(String command, String missing) {}

    static boolean hasValue(String text) {
        return SLOT.matcher(text).find();
    }

    private static String argument(Object value) {
        return switch (value) {
            case Double d when Double.isFinite(d) -> BigDecimal.valueOf(d).stripTrailingZeros().toPlainString();
            case String s -> s.strip();
            case Boolean b -> b.toString();
            case Long l -> l.toString();
            case Integer i -> i.toString();
            case null, default -> "";
        };
    }

    public static Result fill(String command, Function<String, Object> lookup) {
        var slots = SLOT.matcher(KeyVariant.checked(command));
        var out = new StringBuilder();
        String last = null;
        while (slots.find()) {
            last = slots.group(1);
            String text = argument(lookup.apply(last));
            if (!SAFE.matcher(text).matches()) return new Result(null, last);
            slots.appendReplacement(out, text);
        }
        try {
            return new Result(KeyVariant.checked(slots.appendTail(out).toString()), null);
        } catch (IllegalArgumentException tooLong) {
            return new Result(null, last);
        }
    }

    public static String preview(String command, Function<String, Object> lookup) {
        Result result = fill(command, lookup);
        return result.missing() == null ? result.command() : command + " (no value now)";
    }
}
