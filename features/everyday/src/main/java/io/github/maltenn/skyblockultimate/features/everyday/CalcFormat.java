package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextInputs.Hint;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Optional;

final class CalcFormat {
    private CalcFormat() {}

    static String number(double value) {
        return new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(rounded(value));
    }

    private static BigDecimal rounded(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
    }

    static String equation(String expression, double value) {
        return expression + " = " + number(value);
    }

    /** What is wrong and the part it is about, for a chat line where nothing can point at it. */
    static String place(String expression, Expression.Failure failure) {
        String rest = expression.substring(Math.min(failure.position(), expression.length()));
        return failure.reason() + (rest.isEmpty() ? " at the end" : " at \"" + (rest.length() > 12 ? rest.substring(0, 12) + "..." : rest) + "\"");
    }

    static Hint chat(String expression, double value, String mode, boolean abbreviated) {
        String replacement = switch (mode) {
            case "result" -> rounded(value).toPlainString();
            case "equation" -> equation(expression, value);
            default -> "";
        };
        return success(value, replacement, abbreviated);
    }

    static Hint sign(double value, String mode, boolean abbreviated) {
        if (value < 0 || value > 999_999_999_999_999L) return warning("signs take 0 to 999 trillion");
        // 4.35 * 100 is 434.99999999999994 in binary: a whole number that close is what was meant.
        double near = Math.rint(value);
        double exact = Math.abs(value - near) <= Math.min(1e-6, 4 * Math.ulp(value)) ? near : value;
        long whole = switch (mode) {
            case "up" -> (long) Math.ceil(exact);
            case "nearest" -> Math.round(exact);
            default -> (long) Math.floor(exact);
        };
        return success(value, Long.toString(whole), abbreviated);
    }

    static Hint warning(String reason) {
        return new Hint("Cannot work it out: " + reason.replace('§', '?').replace('\n', ' ').replace('\r', ' '),
                Tone.WARNING, Optional.empty());
    }

    private static Hint success(double value, String replacement, boolean abbreviated) {
        String label = "= " + number(value).replace('-', '−');
        if (abbreviated && Math.abs(value) >= 10_000) label += " (" + Format.shortNumber(value) + ")";
        Optional<String> edit = Optional.of(replacement).filter(s -> !s.isEmpty() && s.length() <= 256
                && s.indexOf('§') < 0 && s.indexOf('\n') < 0 && s.indexOf('\r') < 0);
        if (edit.isPresent()) label += " · Enter fills it in";
        if (label.length() > 80) return warning("the number is too large");
        return new Hint(label, Tone.SUCCESS, edit);
    }
}
