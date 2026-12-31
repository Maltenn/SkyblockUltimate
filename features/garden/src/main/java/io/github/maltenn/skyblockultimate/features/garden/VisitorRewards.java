package io.github.maltenn.skyblockultimate.features.garden;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class VisitorRewards {
    record Reward(String name, String id, boolean enabled) {}

    static final List<Reward> ALL = load();
    /** Names before patch 0.28, which a saved list still holds. */
    private static final Map<String, String> RENAMED = Map.of("copper dye", "Brass Dye",
            "farming exp boost", "Epic Farming Growth Boost");

    private VisitorRewards() {}

    private static List<Reward> load() {
        try (var reader = new BufferedReader(new InputStreamReader(
                VisitorRewards.class.getResourceAsStream("/data/garden/visitor_rewards.csv"), StandardCharsets.UTF_8))) {
            return reader.lines().filter(line -> !line.startsWith("#")).skip(1).map(line -> {
                String[] fields = line.split(",");
                return new Reward(fields[0], fields[1], fields[2].equals("1"));
            }).toList();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    static List<String> defaults() {
        return ALL.stream().filter(Reward::enabled).map(Reward::name).toList();
    }

    static Set<String> parse(String text) {
        Set<String> names = new LinkedHashSet<>();
        for (String part : text.split(",")) {
            if (!part.isBlank()) names.add(now(part.strip()));
        }
        return names;
    }

    private static String now(String name) {
        return RENAMED.getOrDefault(name.toLowerCase(Locale.ROOT), name);
    }

    static Optional<String> match(String reward, Set<String> wanted) {
        reward = now(reward);
        var exact = named(reward, wanted);
        if (exact.isPresent()) return exact;
        var rune = VisitorWorldPatterns.RUNE.compiled().matcher(reward);
        if (rune.matches()) {
            reward = rune.group("name");
            exact = named(reward, wanted);
            if (exact.isPresent()) return exact;
        }
        var tier = VisitorWorldPatterns.REWARD_TIER.compiled().matcher(reward.toUpperCase(Locale.ROOT));
        if (!tier.matches()) return Optional.empty();
        String base = tier.group("name");
        return VisitorWorldPatterns.REWARD_TIER.compiled().matcher(base).matches()
                ? Optional.empty() : named(base, wanted);
    }

    private static Optional<String> named(String item, Set<String> wanted) {
        return wanted.stream().filter(item::equalsIgnoreCase).findFirst();
    }
}
