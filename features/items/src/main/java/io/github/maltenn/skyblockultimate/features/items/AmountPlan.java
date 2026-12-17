package io.github.maltenn.skyblockultimate.features.items;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/** Space already includes room in partially carried stacks. Orders can be collected in batches. */
record AmountPlan(Mode mode, long affordable, long space, long max, String limit, double unitPrice,
                  long costAtMax, long purseAfter, int stackSize, long carried) {
    enum Mode { INSTANT, ORDER }
    record Choice(String label, long amount, long cost) {}

    static Optional<AmountPlan> plan(Mode mode, long purse, long reserve, OptionalDouble unitPrice,
                                     double marginPercent, int stackSize, long space, long cap, long carried) {
        double base = unitPrice.orElse(0);
        if (purse < 0 || !Double.isFinite(base) || base <= 0) {
            return Optional.empty();
        }
        // Decimal arithmetic keeps an exact multiple of a fractional price affordable.
        double price = mode == Mode.ORDER ? base : BigDecimal.valueOf(base)
                .multiply(BigDecimal.ONE.add(BigDecimal.valueOf(marginPercent).movePointLeft(2))).doubleValue();
        if (!Double.isFinite(price) || price <= 0) {
            return Optional.empty();
        }
        long affordable = units(Math.max(0, purse - Math.max(0, reserve)), price);
        long bound = mode == Mode.INSTANT ? space : cap;
        long max = Math.min(affordable, Math.max(0, bound));
        String limit = affordable < bound ? "purse" : mode == Mode.INSTANT ? "space" : "cap";
        long cost = cost(max, price);
        return Optional.of(new AmountPlan(mode, affordable, space, max, limit, price, cost, purse - cost,
                stackSize, carried));
    }

    private static long units(long coins, double price) {
        return BigDecimal.valueOf(coins).divide(BigDecimal.valueOf(price), 0, RoundingMode.DOWN)
                .min(BigDecimal.valueOf(Long.MAX_VALUE)).longValue();
    }

    private static long cost(long amount, double price) {
        return BigDecimal.valueOf(price).multiply(BigDecimal.valueOf(amount)).setScale(0, RoundingMode.UP).longValue();
    }

    List<Choice> choices(String presets, long budget) {
        Map<Long, Choice> choices = new LinkedHashMap<>();
        for (String raw : (presets + ",budget").split(",")) {
            if (choices.size() == 6) {
                break;
            }
            String token = raw.strip().toLowerCase(Locale.ROOT);
            switch (token) {
                case "max" -> add(choices, "Max ", max);
                case "space" -> {
                    if (mode == Mode.INSTANT) {
                        add(choices, "Fill ", space);
                    }
                }
                case "half" -> add(choices, "Half ", max / 2);
                case "stack" -> add(choices, "1 stack ", stackSize);
                case "budget" -> {
                    if (budget > 0) {
                        add(choices, "Budget " + Format.shortNumber(budget) + " → ", units(budget, unitPrice));
                    }
                }
                default -> {
                    try {
                        add(choices, "", Long.parseLong(token));
                    } catch (NumberFormatException ignored) {
                        // Ignore incomplete or overflowing custom presets.
                    }
                }
            }
        }
        return List.copyOf(choices.values());
    }

    private void add(Map<Long, Choice> choices, String label, long requested) {
        long amount = Math.min(max, requested);
        if (amount > 0 && amount < 1_000_000_000_000_000L && !choices.containsKey(amount)) {
            choices.put(amount, new Choice(label + number(amount), amount, cost(amount, unitPrice)));
        }
    }

    static String number(long amount) {
        return String.format(Locale.US, "%,d", amount);
    }
}
