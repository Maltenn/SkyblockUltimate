package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Optional;
import java.util.regex.Pattern;

final class RagnarockLore {
    enum Source { LORE_FLAT, LORE_PERCENT, ESTIMATE }
    record Gain(long strength, Source source) {}

    // Keep the parsed numbers so changing the estimate never needs the axe back in hand.
    record Reading(double stat, Optional<Gain> stated) {
        Optional<Gain> gain(double fallbackPercent) {
            if (stated.isPresent() || fallbackPercent <= 0) return stated;
            return percent(stat, fallbackPercent, Source.ESTIMATE);
        }
    }

    private static final String NUMBER = "(\\d+(?:,\\d{3})*(?:\\.\\d+)?)";
    private static final Pattern STAT = Pattern.compile("(?i)^\\s*Strength:\\s*([+-]?)" + NUMBER);
    private static final Pattern HEADER = Pattern.compile("(?i)\\bAbility\\s*:\\s*(\\w+)");
    private static final Pattern GAIN = Pattern.compile("(?i)(\\+?)" + NUMBER
            + "\\s*(%?)[^\\d%.!?]{0,80}\\bStrength\\b");

    private RagnarockLore() {}

    static Optional<Gain> read(SkyblockItem item, double fallbackPercent) {
        return parse(item).gain(fallbackPercent);
    }

    static Reading parse(SkyblockItem item) {
        double stat = Double.NaN;
        boolean reading = false;
        var block = new StringBuilder();
        for (String line : item.lore()) {
            var attribute = STAT.matcher(line);
            if (Double.isNaN(stat) && attribute.find()) {
                stat = number(attribute.group(1) + attribute.group(2));
                continue;
            }
            var header = HEADER.matcher(line);
            if (header.find()) {
                if (reading) break;
                reading = header.group(1).equalsIgnoreCase("Ragnarok");
                if (reading) block.append(line.substring(header.end()));
            } else if (reading) {
                block.append(' ').append(line);
            }
        }
        var gain = GAIN.matcher(block);
        while (gain.find()) {
            if (!gain.group(3).isEmpty()) {
                return new Reading(stat, percent(stat, number(gain.group(2)), Source.LORE_PERCENT));
            }
            if (!gain.group(1).isEmpty()) {
                return new Reading(stat, Optional.of(new Gain((long) number(gain.group(2)), Source.LORE_FLAT)));
            }
        }
        return new Reading(stat, Optional.empty());
    }

    private static double number(String text) {
        return Double.parseDouble(text.replace(",", ""));
    }

    private static Optional<Gain> percent(double stat, double percent, Source source) {
        double result = stat * percent / 100;
        return Double.isFinite(result) ? Optional.of(new Gain((long) Math.floor(result), source)) : Optional.empty();
    }
}
