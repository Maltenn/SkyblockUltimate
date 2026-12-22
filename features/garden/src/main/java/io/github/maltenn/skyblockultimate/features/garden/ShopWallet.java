package io.github.maltenn.skyblockultimate.features.garden;

import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.ShopRead.*;

final class ShopWallet {
    private final Map<Unit, Long> balances = new EnumMap<>(Unit.class);

    Optional<Long> get(Unit unit) { return Optional.ofNullable(balances.get(unit)); }

    boolean set(Unit unit, Optional<Long> balance) {
        if (get(unit).equals(balance)) return false;
        balance.ifPresentOrElse(n -> balances.put(unit, n), () -> balances.remove(unit));
        return true;
    }

    boolean medals(List<String> lines) {
        boolean changed = false;
        var pattern = ShopPatterns.TOTAL.compiled();
        boolean builtIn = pattern.pattern().equals(ShopPatterns.TOTAL.regex());
        for (String line : lines) {
            if (builtIn && !line.contains("medals:")) continue;
            var match = pattern.matcher(line.strip());
            if (!match.matches()) continue;
            try {
                changed |= set(Unit.valueOf(match.group("tier")), Optional.of(number(match.group("amount"))));
            } catch (NumberFormatException overflow) {
                // Keep the last observation.
            }
        }
        return changed;
    }

    String encode() {
        var data = new StringJoiner(",");
        for (Unit u : Unit.values()) {
            if (u.shop == Kind.ANITA) data.add(get(u).map(Object::toString).orElse("-"));
        }
        return data.toString();
    }

    void restore(String label) {
        var data = new StringTokenizer(label, ",");
        if (data.countTokens() != 3) return;
        for (Unit u : Unit.values()) {
            if (u.shop != Kind.ANITA) continue;
            String token = data.nextToken();
            if (token.equals("-") || get(u).isPresent()) continue;
            try {
                set(u, Optional.of(Long.parseLong(token)).filter(n -> n >= 0));
            } catch (NumberFormatException invalid) {
                // Ignore corrupt balances independently.
            }
        }
    }
}
