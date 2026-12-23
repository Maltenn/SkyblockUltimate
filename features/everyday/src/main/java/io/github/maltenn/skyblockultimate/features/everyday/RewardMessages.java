package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.math.BigInteger;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import static io.github.maltenn.skyblockultimate.api.skyblock.PayoutPatterns.*;

/** Candidate rows stay on screen. Only an explicit end can produce a summary. */
abstract class RewardMessages {
    final boolean wrapped;
    final List<String> rows;
    final String kind;

    RewardMessages(List<String> prefix, String line, String kind) {
        wrapped = !prefix.isEmpty();
        rows = new ArrayList<>(prefix);
        rows.add(line);
        this.kind = kind;
    }

    final boolean read(String line) {
        if (!line.isBlank() && !accept(line)) return false;
        rows.add(line);
        return true;
    }

    abstract boolean accept(String line);
    abstract String summary(boolean border);

    static RewardMessages nucleus(List<String> prefix, String line) {
        if (prefix.isEmpty()) {
            if (!line.contains("You placed the ")) return null;
            var placed = NucleusPatterns.PLACED.compiled().matcher(line);
            if (!placed.matches() || !line.endsWith(" Crystal!")) return null;
            return new RewardMessages(prefix, line, "nucleus") {
                private boolean hint;
                boolean accept(String next) {
                    hint = NucleusPatterns.EXPLORE.compiled().matcher(next).matches();
                    return hint;
                }
                String summary(boolean border) {
                    return hint ? placed.group("gem") + " Crystal placed" : null;
                }
            };
        }
        var header = NucleusPatterns.HEADER.compiled().matcher(line);
        if (header.matches()) {
            return new RewardMessages(prefix, line, "nucleus") {
                private String name;
                boolean accept(String next) {
                    if (name != null || !NucleusPatterns.NAME.compiled().matcher(next).matches()) return false;
                    name = next.strip();
                    return true;
                }
                String summary(boolean border) {
                    return border && name != null ? name + " · " + header.group("count") + "/5" : null;
                }
            };
        }
        boolean pickup = NucleusPatterns.VAULT.compiled().matcher(line).matches();
        if (!pickup && !NucleusPatterns.BUNDLE.compiled().matcher(line).matches()) return null;
        return new RewardMessages(prefix, line, "nucleus") {
            private boolean vault = pickup;
            boolean accept(String next) {
                if (vault || !NucleusPatterns.VAULT.compiled().matcher(next).matches()) return false;
                vault = true;
                return true;
            }
            String summary(boolean border) {
                return border && vault ? "Nucleus run done" : null;
            }
        };
    }

    static final class Contest extends RewardMessages {
        private static final List<TextPattern> REWARDS = List.of(CLAIM_MEDAL, CLAIM_TICKET, CLAIM_BOOK,
                CLAIM_BITS, CLAIM_OVERCLOCKER);
        private final Map<String, BigInteger> amounts = new HashMap<>();
        private final List<String> extras = new ArrayList<>();
        private boolean dated;
        private boolean heading;
        private boolean bits;

        Contest(List<String> prefix, String line) {
            super(prefix, line, "contest");
        }

        @Override
        boolean accept(String line) {
            if (!heading) {
                if (CLAIM_REWARDS.compiled().matcher(line).matches()) {
                    heading = true;
                    return true;
                }
                if (!CLAIM_CONTEST.compiled().matcher(line).matches()) return false;
                dated = true;
                return true;
            }
            for (var pattern : REWARDS) {
                var match = pattern.compiled().matcher(line);
                if (!match.matches()) continue;
                String key;
                if (pattern == CLAIM_MEDAL) key = match.group("tier");
                else if (pattern == CLAIM_TICKET) key = match.group("type").equals("Carnival") ? "Carnival tickets" : "tickets";
                else if (pattern == CLAIM_BOOK) key = "Turbo books";
                else if (pattern == CLAIM_OVERCLOCKER) key = "Overclocker";
                else {
                    bits = true;
                    key = "Bits";
                }
                String amount = match.group("amount");
                amounts.merge(key, amount == null ? BigInteger.ONE : new BigInteger(amount.replace(",", "")), BigInteger::add);
                return true;
            }
            if (!line.startsWith("    ") || line.contains(":") || line.stripLeading().startsWith("[")) return false;
            extras.add(line.strip());
            return true;
        }

        @Override
        String summary(boolean border) {
            if (wrapped != border) return null;
            if (!heading || !wrapped && !bits || !dated && amounts.isEmpty()) return null;
            var parts = new ArrayList<String>();
            var format = NumberFormat.getIntegerInstance(Locale.US);
            for (String key : List.of("gold", "silver", "bronze", "tickets", "Carnival tickets", "Turbo books", "Bits", "Overclocker")) {
                var amount = amounts.get(key);
                if (amount == null || amount.signum() == 0) continue;
                String label = amount.equals(BigInteger.ONE) && (key.endsWith("tickets") || key.endsWith("books"))
                        ? key.substring(0, key.length() - 1) : key;
                parts.add(format.format(amount) + " " + label);
            }
            parts.addAll(extras);
            return parts.isEmpty() ? null : "Contest rewards · " + String.join(" · ", parts);
        }
    }
}
