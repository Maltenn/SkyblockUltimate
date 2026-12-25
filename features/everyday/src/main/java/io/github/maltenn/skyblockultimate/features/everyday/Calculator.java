package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Hint;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Input;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Kind;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RegisterFeature(id = "everyday.calculator")
public final class Calculator implements Feature {
    public static final Setting<Boolean> CHAT = Setting.toggle("everyday.calculator.chat", true);
    public static final Setting<String> CHAT_PREFIX = Setting.text("everyday.calculator.chat_prefix", "=").onlyIf(CHAT);
    public static final Setting<Boolean> CHAT_AUTO = Setting.toggle("everyday.calculator.chat_auto", false).onlyIf(CHAT);
    public static final Setting<String> CHAT_REPLACE = Setting.choice("everyday.calculator.chat_replace",
            "result", "result", "equation", "off").onlyIf(CHAT);
    public static final Setting<Boolean> SIGNS = Setting.toggle("everyday.calculator.signs", true);
    public static final Setting<String> SIGN_ROUND = Setting.choice("everyday.calculator.sign_round",
            "down", "down", "nearest", "up").onlyIf(SIGNS);
    public static final Setting<Boolean> COMMANDS = Setting.toggle("everyday.calculator.commands", true);
    public static final Setting<Boolean> SHORT_FORM = Setting.toggle("everyday.calculator.short_form", true);
    public static final ValueKey<Double> LAST = ValueKey.of("calculator.last", Double.class);
    public static final ValueKey<String> LAST_TEXT = ValueKey.of("calculator.last_text", String.class);
    /** Commands that end in an amount, after at least one word for the item. */
    private static final Pattern AMOUNT = Pattern.compile("/(?:gfs|getfromsacks)\\s+\\S+\\s", Pattern.CASE_INSENSITIVE);
    private static final List<String> WORDS = List.of("ans", "purse", "sqrt", "floor", "ceil", "round", "abs",
            "log", "ln(", "sin", "cos", "tan");
    private static final Id APPLIED = Id.of("calculator.applied");

    private Settings settings;
    private Triggers triggers;
    private Values values;
    private ValuePublisher<Double> last;
    private ValuePublisher<String> lastText;
    private OptionalDouble ans = OptionalDouble.empty();
    private Offer pending;

    private record Offer(Input original, String expression, double value, String replacement) {
        boolean matches(Input input) {
            return input.kind() == original.kind() && input.line() == original.line()
                    && replacement.equals(input.text()) && !replacement.equals(original.text())
                    && (input.kind() == Kind.CHAT || (input.lines().size() == 4
                    && original.lines().subList(1, 4).equals(input.lines().subList(1, 4))));
        }
    }

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        last = context.own(values.publish(LAST));
        lastText = context.own(values.publish(LAST_TEXT));
        for (Setting<?> setting : List.of(CHAT, CHAT_PREFIX, CHAT_AUTO, CHAT_REPLACE, SIGNS, SIGN_ROUND, COMMANDS, SHORT_FORM)) {
            context.own(settings.onChange(setting, ignored -> pending = null));
        }
        context.own(context.service(TextInputs.class).add(context.featureId(), this::hint));
        context.own(context.service(ModCommands.class).add(context.featureId(), "calc", this::command));
    }

    /** {@code /sbu calc 2.5m/4}: works with nothing on the line but the sum, and keeps the answer for {@code ans}. */
    private String command(String input) {
        if (input.isEmpty()) throw new IllegalArgumentException("Type a sum, such as /sbu calc 2.5m / 4");
        Expression.Result result = Expression.evaluate(input, ans, purse());
        if (result instanceof Expression.Failure failure) throw new IllegalArgumentException(CalcFormat.place(input, failure));
        double value = ((Expression.Value) result).value();
        done("command", input, value);
        String text = CalcFormat.equation(input, value);
        return settings.get(SHORT_FORM) && Math.abs(value) >= 10_000 ? text + " (" + Format.shortNumber(value) + ")" : text;
    }

    private OptionalDouble purse() {
        return values.get(SkyblockValues.PURSE).map(coins -> OptionalDouble.of(coins)).orElse(OptionalDouble.empty());
    }

    private void done(String where, String expression, double value) {
        ans = OptionalDouble.of(value);
        last.set(value);
        lastText.set(CalcFormat.equation(expression, value));
        triggers.fire(APPLIED, Map.of("where", where, "expression", expression, "result", value));
    }

    private Optional<Hint> hint(Input input) {
        Offer previous = pending;
        pending = null;
        if (previous != null && previous.matches(input)) {
            done(previous.original().kind() != Kind.CHAT ? "sign"
                    : previous.original().text().startsWith("/") ? "command" : "chat", previous.expression(), previous.value());
            return Optional.empty();
        }

        String expression = input.text();
        if (expression.startsWith("/")) return input.kind() == Kind.CHAT ? amount(input) : Optional.empty();
        boolean auto = false;
        if (input.kind() == Kind.CHAT) {
            if (!settings.get(CHAT)) return Optional.empty();
            String prefix = settings.get(CHAT_PREFIX);
            if (prefix.isEmpty() || prefix.length() > 3) prefix = "=";
            if (expression.startsWith(prefix)) {
                expression = expression.substring(prefix.length());
            } else {
                if (!settings.get(CHAT_AUTO) || !looksLikeMath(expression)
                        || expression.chars().noneMatch(Character::isDigit)) return Optional.empty();
                auto = true;
            }
        } else if (!settings.get(SIGNS) || input.line() != 0 || !looksLikeMath(expression)
                || !CalcSigns.isNumberSign(input.lines())) {
            return Optional.empty();
        }

        Expression.Result result = Expression.evaluate(expression, ans, purse());
        if (result instanceof Expression.Failure failure) {
            return auto ? Optional.empty()
                    : Optional.of(CalcFormat.warning(failure.reason() + place(input.text(), expression, failure.position())));
        }
        double value = ((Expression.Value) result).value();
        boolean abbreviated = settings.get(SHORT_FORM);
        Hint hint = input.kind() == Kind.CHAT
                ? CalcFormat.chat(expression, value, settings.get(CHAT_REPLACE), abbreviated)
                : CalcFormat.sign(value, settings.get(SIGN_ROUND), abbreviated);
        if (hint.replacement().isPresent()) {
            pending = new Offer(input, expression, value, hint.replacement().get());
        }
        return Optional.of(hint);
    }

    /** Counts from 1 in what the player typed, prefix included. Nothing where the text just stops too early. */
    private static String place(String typed, String expression, int position) {
        if (position >= expression.length()) return "";
        return " (character " + (typed.lastIndexOf(expression) + position + 1) + ")";
    }

    /** The sum at the end of {@code /gfs enchanted coal 3*64}, written back as the whole number the server takes. */
    private Optional<Hint> amount(Input input) {
        if (!settings.get(COMMANDS)) return Optional.empty();
        String text = input.text();
        Matcher item = AMOUNT.matcher(text);
        // The first word after the item from which on the rest is one sum. The name itself may hold spaces and numbers.
        for (int at = item.lookingAt() ? item.end() : -1; at > 0; at = text.indexOf(' ', at) + 1) {
            String sum = text.substring(at);
            if (sum.isBlank() || sum.startsWith(" ") || sum.startsWith("-") || !looksLikeMath(sum)) continue;
            if (!(Expression.evaluate(sum, ans, purse()) instanceof Expression.Value result)) continue;
            Hint hint = CalcFormat.sign(result.value(), settings.get(SIGN_ROUND), settings.get(SHORT_FORM));
            String amount = hint.replacement().orElse("0");
            if (amount.equals("0") || at + amount.length() > 256) return Optional.empty();
            pending = new Offer(input, sum, result.value(), text.substring(0, at) + amount);
            return Optional.of(new Hint(hint.label(), hint.tone(), Optional.of(pending.replacement())));
        }
        return Optional.empty();
    }

    private static boolean looksLikeMath(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        if (WORDS.stream().anyMatch(lower::contains)) return true;
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if ("+-*/×÷^%()".indexOf(c) >= 0 || (c == 'x' && i > 0)
                    || (i > 0 && Character.isDigit(lower.charAt(i - 1)) && "kmbtse".indexOf(c) >= 0)) return true;
        }
        return false;
    }
}
