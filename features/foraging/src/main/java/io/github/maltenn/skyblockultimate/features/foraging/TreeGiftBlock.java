package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import java.math.BigDecimal;
import java.util.*;
import static io.github.maltenn.skyblockultimate.api.skyblock.TreeGiftPatterns.*;

/** Display and facts each own a reader. Only the facts reader sees loot. */
final class TreeGiftBlock {
    static final class Gift {
        final List<String> lines = new ArrayList<>();
        final Map<String, Integer> amounts = new LinkedHashMap<>();
        final Map<String, Integer> ranges = new LinkedHashMap<>();
        final List<String> bonuses = new ArrayList<>();
        String tree;
        double share;
        int rewards = -1;
        boolean header, bonus, pending, unsafe;

        String type() {
            return tree.toLowerCase(Locale.ROOT).replace(' ', '_');
        }

        String bonusText() {
            return String.join(", ", bonuses);
        }

        Decision fold(Runnable displayed) {
            if (unsafe || rewards < 0 || pending) return Decision.KEEP;
            String percent = BigDecimal.valueOf(share).stripTrailingZeros().toPlainString();
            String summary = tree + " Tree · " + percent + "% · " + rewards + (rewards == 1 ? " reward" : " rewards");
            if (!bonuses.isEmpty()) summary += " · Bonus: " + bonusText();
            return Decision.compact(lines, summary, displayed);
        }

        private void loot(String line) {
            if (line.isEmpty() || CHANCE.compiled().matcher(line).matches()) return;
            var match = (line.startsWith("Desert Whispers") ? DESERT : LOOT).compiled().matcher(line);
            if (!match.matches()) return;
            String name = name(match.group("item"));
            int count = number(match.group("count"));
            if (count <= 0) return;
            if (match.group("min") != null) ranges.put(name, count);
            else amounts.merge(name, count, Math::max);
        }

        private boolean read(String line, List<String> hover) {
            if (line.isEmpty()) return true;
            if (!header) {
                header = TreeProgress.GIFT.compiled().matcher(line).matches();
                return header;
            }
            if (tree == null) {
                var m = TreeProgress.HELPED.compiled().matcher(line);
                if (!m.matches()) return false;
                if (m.group("type").equals("Helix") && !HELIX.compiled().matcher(line).matches()) return false;
                double percent = Double.parseDouble(m.group("percent"));
                if (percent > 100 || m.group("type").isBlank()) return false;
                share = percent;
                tree = m.group("type").strip();
                return true;
            }
            if (rewards < 0) {
                var m = REWARDS.compiled().matcher(line);
                if (!m.matches()) return false;
                rewards = number(m.group("count"));
                if (rewards > 0) for (String part : hover) part.lines().map(String::strip).forEach(this::loot);
                return true;
            }
            if (PHANTOM.compiled().matcher(line).matches()) {
                pending = false;
                return true;
            }
            if (BONUS.compiled().matcher(line).matches() || MULTIPLE.compiled().matcher(line).matches()) {
                if (pending) unsafe = true;
                bonus = pending = true;
                return true;
            }
            if (!bonus) return false;
            var m = DROP.compiled().matcher(line);
            if (!m.matches()) m = VARIANT.compiled().matcher(line);
            if (!m.matches()) return false;
            bonuses.add(name(m.group("item")));
            pending = false;
            return true;
        }
    }

    private static String name(String raw) {
        String item = raw.strip();
        var book = BOOK.compiled().matcher(item);
        if (book.matches()) return book.group("title");
        var rune = RUNE.compiled().matcher(item);
        return rune.matches() ? rune.group("name") : item;
    }

    private static int number(String raw) {
        String text = raw.replace(",", "");
        int power = switch (text.charAt(text.length() - 1)) {
            case 'k', 'K' -> 3;
            case 'M', 'm' -> 6;
            default -> 0;
        };
        if (power > 0) text = text.substring(0, text.length() - 1);
        return new BigDecimal(text).movePointRight(power).intValueExact();
    }

    private Gift current;
    private long deadline;

    boolean open() {
        return current != null && current.header;
    }

    Gift finish() {
        Gift gift = current;
        current = null;
        return gift != null && gift.tree != null ? gift : null;
    }

    Gift expire(long now) {
        return current != null && now >= deadline ? finish() : null;
    }

    Gift accept(String raw, List<String> hover, long now) {
        if (raw.indexOf('▬') >= 0 && BORDER.compiled().matcher(raw).matches()) {
            Gift previous = finish();
            current = new Gift();
            current.lines.add(raw);
            deadline = now + 4000;
            return previous;
        }
        if (current == null) return null;
        if (current.lines.size() < Decision.MAX_HOVER_LINES) current.lines.add(raw);
        else current.unsafe = true;
        try {
            if (current.read(raw.strip(), hover)) return null;
        } catch (ArithmeticException | NumberFormatException malformed) {
            // Preserve the original chat and any already confirmed amounts.
        }
        if (!current.header) current = null;
        else current.unsafe = true;
        return null;
    }
}
