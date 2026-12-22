package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.features.items.EnchantBlock.Entry;
import io.github.maltenn.skyblockultimate.features.items.EnchantTable.Grade;
import java.util.*;

final class EnchantLayout {
    record Options(boolean colors, boolean boldMax, String layout, int perLine, String descriptions,
                   String sort, boolean progress) { }

    private static final int DARK = 0x555555;
    private static final int GRAY = 0xAAAAAA;
    private static final int BLUE = 0x5555FF;
    private final List<LoreLine> lines = new ArrayList<>();
    private final List<LoreSpan> row = new ArrayList<>();
    private int length;
    private int size;

    static Optional<LoreEdit> edit(EnchantBlock block, SkyblockItem item, Map<String, Grade> grades, Options options) {
        boolean game = options.layout.equals("game");
        if (game && !options.colors) return Optional.empty();
        boolean keep = game || options.descriptions.equals("always")
                || options.descriptions.equals("books") && item.id().equals("ENCHANTED_BOOK");
        var ordered = new ArrayList<>(block.entries());
        if (!game && !options.sort.equals("game")) {
            ordered.sort(Comparator.comparingInt((Entry e) -> {
                Grade grade = grades.getOrDefault(e.id(), Grade.UNKNOWN);
                return options.sort.equals("a_z") ? (grade == Grade.ULTIMATE ? 0 : 1) : grade.ordinal();
            }).thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER));
        }
        var layout = new EnchantLayout();
        int limit = options.layout.equals("list") ? 1 : options.perLine;
        for (int i = 0; i < ordered.size(); i++) {
            Entry entry = ordered.get(i);
            boolean stacking = EnchantTable.MILESTONES.containsKey(entry.id());
            String count = entry.count();
            if (stacking && !game && count.isEmpty()) count = attribute(item, entry.id());
            boolean solo = stacking && !count.isEmpty();
            int width = entry.label().length() + (count.isEmpty() ? 0 : 1 + count.length());
            if (!game && (solo || layout.size >= limit || layout.length + 2 + width > 34)) layout.flush();
            if (layout.size > 0) layout.append(", ", DARK, false);
            Grade grade = grades.getOrDefault(entry.id(), Grade.UNKNOWN);
            if (!options.colors && grade != Grade.ULTIMATE) grade = Grade.UNKNOWN;
            int color = switch (grade) {
                case ULTIMATE -> 0xFF55FF;
                case MAX -> 0xFFAA00;
                case HIGH -> 0x55FF55;
                case LOW -> GRAY;
                case TABLE, UNKNOWN -> BLUE;
            };
            // Hypixel's own layout stays as the game draws it, so our tooltip gets no roles to rearrange.
            layout.append(entry.label(), color, grade == Grade.ULTIMATE || grade == Grade.MAX && options.boldMax,
                    game ? LoreSpan.Role.TEXT : grade == Grade.ULTIMATE ? LoreSpan.Role.ENCHANT_ULTIMATE
                            : grade == Grade.MAX ? LoreSpan.Role.ENCHANT_MAX : LoreSpan.Role.ENCHANT);
            if (!count.isEmpty()) {
                layout.append(" " + count, DARK, false, game ? LoreSpan.Role.TEXT : LoreSpan.Role.ENCHANT_COUNT);
            }
            layout.size++;
            if (game && (i + 1 == ordered.size() || ordered.get(i + 1).line() != entry.line())) {
                if (item.lore().get(entry.line()).endsWith(",")) layout.append(",", DARK, false);
                layout.flush();
            }
            if (!game && solo) {
                layout.flush();
                if (options.progress) layout.progress(entry.id(), item.enchantments().get(entry.id()), count);
            }
            if (keep && !entry.descriptions().isEmpty()) {
                layout.flush();
                for (int index : entry.descriptions()) layout.lines.add(LoreLine.original(index));
            }
        }
        layout.flush();
        return Optional.of(new LoreEdit(block.from(), block.to(), layout.lines));
    }

    private void append(String text, int rgb, boolean bold) {
        append(text, rgb, bold, LoreSpan.Role.TEXT);
    }

    private void append(String text, int rgb, boolean bold, LoreSpan.Role role) {
        row.add(new LoreSpan(text, rgb, bold, role));
        length += text.length();
    }

    private void flush() {
        if (row.isEmpty()) return;
        lines.add(new LoreLine(row, -1));
        row.clear();
        length = size = 0;
    }

    private static String attribute(SkyblockItem item, String id) {
        var numbers = item.attributes().keySet().stream().filter(key -> key.contains(id))
                .flatMap(key -> item.number(key).stream()).limit(2).toList();
        if (numbers.size() != 1) return "";
        double value = numbers.getFirst().doubleValue();
        return Double.isFinite(value) && value >= 0 ? String.format(Locale.ROOT, "%,d", (long) value) : "";
    }

    private void progress(String id, int level, String count) {
        if (level < 1 || level >= 10) return;
        int multiplier = switch (count.charAt(count.length() - 1)) {
            case 'k', 'K' -> 1000;
            case 'm', 'M' -> 1000000;
            case 'b', 'B' -> 1000000000;
            default -> 1;
        };
        String digits = multiplier == 1 ? count : count.substring(0, count.length() - 1);
        double value = Double.parseDouble(digits.replace(",", "")) * multiplier;
        // A displayed level can lag the count. Show the first unmet milestone (Compact VII 152,004).
        var targets = EnchantTable.MILESTONES.get(id);
        for (int i = level - 1; i < targets.size(); i++) {
            if (value >= targets.get(i)) continue;
            lines.add(LoreLine.of(new LoreSpan("  " + Format.shortNumber(value) + " / ", DARK, false, LoreSpan.Role.ENCHANT_COUNT),
                    new LoreSpan(Format.shortNumber(targets.get(i)) + " to " + Format.roman(level + 1), GRAY, false,
                            LoreSpan.Role.ENCHANT_COUNT)));
            break;
        }
    }
}
