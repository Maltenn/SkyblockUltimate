package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.core.custom.Expression;
import io.github.maltenn.skyblockultimate.core.studio.Names.Kind;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One comparison, the part of a condition that needs no typing: a value, how to compare it, and with what. */
record Condition(String value, Kind kind, String op, String to) {
    private static final String NAME = "[A-Za-z_][A-Za-z0-9_.]*";
    private static final Pattern SIMPLE = Pattern.compile("\\s*(" + NAME + ")\\s*(==|!=|<=|>=|<|>|\\bcontains\\b)\\s*"
            + "(\"(?:[^\"\\\\]|\\\\.)*\"|-?[0-9][0-9._]*|true|false)\\s*");
    private static final Pattern AMOUNT = Pattern.compile("(-?[0-9][0-9_,]*(?:\\.[0-9]+)?)\\s*([kmb]?)", Pattern.CASE_INSENSITIVE);

    private static final Pattern LENGTH = Pattern.compile("([0-9]+(?:\\.[0-9]+)?)\\s*([dhms])\\s*", Pattern.CASE_INSENSITIVE);

    /** Whether a condition can name it. The parts of a pattern that have only a number cannot be: 1 is the number. */
    static boolean nameable(String id) {
        try {
            var asked = new boolean[1];
            Expression.parse(id).test(name -> {
                asked[0] = name.equals(id);
                return null;
            });
            return asked[0];
        } catch (IllegalArgumentException wrong) {
            return false;
        }
    }

    static List<String> ops(Kind kind) {
        return switch (kind) {
            case YESNO -> List.of("==");
            case TEXT -> List.of("==", "!=", "contains");
            case NUMBER, TIME -> List.of(">", ">=", "<", "<=", "==", "!=");
        };
    }

    static String words(String op) {
        return switch (op) {
            case "==" -> "is";
            case "!=" -> "is not";
            case ">" -> "is above";
            case ">=" -> "is at least";
            case "<" -> "is below";
            case "<=" -> "is at most";
            default -> op;
        };
    }

    Condition op(String next) {
        return new Condition(value, kind, next, to);
    }

    Condition to(String next) {
        return new Condition(value, kind, op, next);
    }

    static Condition blank() {
        return new Condition("", Kind.TEXT, "==", "");
    }

    /** What a condition compares, or empty when it says more than one comparison. Then its text is edited as it is. */
    static Optional<Condition> read(String source, Function<String, Kind> kinds) {
        Matcher m = SIMPLE.matcher(source);
        if (!m.matches()) return Optional.empty();
        String to = m.group(3);
        boolean quoted = to.startsWith("\"");
        Kind kind = to.equals("true") || to.equals("false") ? Kind.YESNO : quoted ? Kind.TEXT
                : kinds.apply(m.group(1)) == Kind.TIME ? Kind.TIME : Kind.NUMBER;
        if (!ops(kind).contains(m.group(2))) return Optional.empty();
        String text = quoted ? to.substring(1, to.length() - 1).replaceAll("\\\\(.)", "$1") : to;
        return Optional.of(new Condition(m.group(1), kind, m.group(2), text));
    }

    /** The condition as it is saved. */
    String source() {
        return value + " " + op + " " + switch (kind) {
            case YESNO -> to.equals("false") ? "false" : "true";
            case TEXT -> "\"" + to.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
            case NUMBER -> amount(to).orElse("0");
            case TIME -> seconds(to).orElse("0");
        };
    }

    /** Why it cannot be saved yet, or empty. */
    String problem() {
        if (value.isEmpty()) return "Pick a value to compare";
        if (kind == Kind.TEXT && to.isBlank()) return "Write what to compare it with";
        if (kind == Kind.NUMBER && amount(to).isEmpty()) return "Compare with a number, such as 50 or 1.5m";
        if (kind == Kind.TIME && seconds(to).isEmpty()) return "Compare with a time, such as 90s or 5m";
        try {
            Expression.parse(source());
            return "";
        } catch (IllegalArgumentException wrong) {
            return "This cannot be compared";
        }
    }

    /** {@code 1h 30m} as seconds. A number alone is seconds too, as the value itself. */
    static Optional<String> seconds(String typed) {
        String text = typed.strip();
        if (text.matches("-?[0-9][0-9_,]*(\\.[0-9]+)?")) return amount(text);
        Matcher m = LENGTH.matcher(text);
        var sum = java.math.BigDecimal.ZERO;
        int at = 0;
        for (; m.lookingAt(); m.region(at, text.length())) {
            long unit = switch (m.group(2).toLowerCase(java.util.Locale.ROOT)) {
                case "d" -> 86_400;
                case "h" -> 3_600;
                case "m" -> 60;
                default -> 1;
            };
            sum = sum.add(new java.math.BigDecimal(m.group(1)).multiply(java.math.BigDecimal.valueOf(unit)));
            at = m.end();
            if (at == text.length()) return amount(sum.toPlainString());
        }
        return Optional.empty();
    }

    /** {@code 1.5m} and {@code 1,500,000} are the same number. */
    static Optional<String> amount(String typed) {
        Matcher m = AMOUNT.matcher(typed.strip());
        if (!m.matches()) return Optional.empty();
        var number = new java.math.BigDecimal(m.group(1).replace(",", "").replace("_", ""));
        int zeros = switch (m.group(2).toLowerCase(java.util.Locale.ROOT)) {
            case "k" -> 3;
            case "m" -> 6;
            case "b" -> 9;
            default -> 0;
        };
        number = number.movePointRight(zeros).stripTrailingZeros();
        return Optional.of(number.scale() < 0 ? number.setScale(0).toPlainString() : number.toPlainString());
    }
}
