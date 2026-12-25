package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** A new header also closes an unterminated block. */
final class ChestReward {
    record Reward(boolean loot, Map<String, Long> powder, List<CorpseLoot.Item> items) {}

    private final Map<String, Long> powder = new LinkedHashMap<>();
    private final List<CorpseLoot.Item> items = new ArrayList<>();
    private boolean loot;
    private long deadline;

    Optional<Reward> accept(TextMatch line, long now) {
        var key = line.pattern().key();
        if (key.equals(ChestPatterns.OPENED.key()) || key.equals(ChestPatterns.LOOT.key())) {
            var previous = finish();
            loot = key.equals(ChestPatterns.LOOT.key());
            deadline = now + 3000;
            return previous;
        }
        if (deadline == 0) return Optional.empty();
        if (now >= deadline || key.equals(ChestPatterns.END.key())) return finish();
        if (key.equals(ChestPatterns.REWARD.key())) {
            String name = line.group("item").strip();
            long count = line.group("amount") == null ? 1 : MiningTab.number(line.group("amount")).orElse(0);
            if (count > 0 && count <= Integer.MAX_VALUE && !name.isEmpty()) {
                String[] words = name.toLowerCase(Locale.ROOT).split("\\s+");
                if (words.length >= 2 && words[words.length - 1].equals("powder")) {
                    powder.merge(words[words.length - 2], count, Long::sum);
                } else {
                    items.add(new CorpseLoot.Item(name, count));
                }
            }
        }
        return Optional.empty();
    }

    Optional<Reward> expire(long now) {
        return now >= deadline ? finish() : Optional.empty();
    }

    private Optional<Reward> finish() {
        if (deadline == 0) return Optional.empty();
        var reward = new Reward(loot, Collections.unmodifiableMap(new LinkedHashMap<>(powder)), List.copyOf(items));
        deadline = 0;
        powder.clear();
        items.clear();
        return Optional.of(reward);
    }
}
