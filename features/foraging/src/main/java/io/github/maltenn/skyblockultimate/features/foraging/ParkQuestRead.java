package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import java.util.Locale;
import java.util.Optional;

record ParkQuestRead(String text, String progress, long have, long need) {
    // The domain reader already matched sidebar.objective (including its arrow variants).
    static Optional<ParkQuestRead> read(Sidebar sidebar, Optional<String> objective, ParkQuestChain quest) {
        if (objective.isEmpty()) return Optional.empty();
        String text = objective.get();
        String lower = text.toLowerCase(Locale.ROOT);
        if (!lower.contains(quest.wood().toLowerCase(Locale.ROOT))
                && quest.givers().stream().noneMatch(n -> lower.contains(n.toLowerCase(Locale.ROOT)))) {
            return Optional.empty();
        }
        for (var section : sidebar.sections()) {
            // The domain keeps its previous value through flicker. Reject an unrelated
            // unparsed section even if its second line happens to repeat that value.
            if (section.size() < 2 || !section.get(1).equals(text)
                    || sidebar.unparsed().contains(section.getFirst())) continue;
            for (int i = 2; i < section.size(); i++) {
                String line = section.get(i);
                var match = ParkQuestPatterns.PROGRESS.compiled().matcher(line);
                if (!match.matches()) continue;
                long have = number(match.group("have"));
                long need = number(match.group("need"));
                if (have >= 0 && need > 0) return Optional.of(new ParkQuestRead(text, line.strip(), have, need));
            }
            return Optional.of(new ParkQuestRead(text, "", 0, 0));
        }
        return Optional.empty();
    }

    boolean disagrees(ParkQuestChain quest) {
        return need > 0 && quest.asks().isPresent() && quest.asks().getAsLong() != need;
    }

    private static long number(String raw) {
        int factor = switch (raw.charAt(raw.length() - 1)) {
            case 'k', 'K' -> 1000;
            case 'm', 'M' -> 1000000;
            default -> 1;
        };
        String digits = factor == 1 ? raw : raw.substring(0, raw.length() - 1);
        try {
            double count = Double.parseDouble(digits.replace(",", "")) * factor;
            return count < Long.MAX_VALUE ? Math.round(count) : -1;
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }
}
