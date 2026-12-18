package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;

final class RewardScreen {
    record Reading(ExperimentTask task, SuperpairsTier tier, List<RewardLine> rewards) {}

    static Optional<MenuItem> item(Menu menu) {
        if (!SuperpairsPatterns.OVER.compiled().matcher(menu.title()).matches()) return Optional.empty();
        return menu.items().stream().filter(i -> ExperimentPatterns.OVER_TASK.compiled().matcher(i.name()).matches())
                .min(Comparator.comparingInt(i -> i.slot() == 13 ? 0 : i.slot() == 11 ? 1 : 2));
    }

    static Optional<Reading> read(Menu menu) {
        return item(menu).flatMap(item -> {
            var tier = SuperpairsTier.UNKNOWN;
            var rewards = new ArrayList<RewardLine>();
            boolean started = false;
            for (String line : item.lore()) {
                var stakes = ExperimentPatterns.STAKES.compiled().matcher(line);
                if (stakes.matches()) tier = SuperpairsTier.of(stakes.group("tier"));
                if (ExperimentPatterns.REWARDS_START.compiled().matcher(line).matches()) started = true;
                if (!started) continue;
                if (ExperimentPatterns.REWARDS_END.compiled().matcher(line).matches()) {
                    return Optional.of(new Reading(ExperimentTask.of(item.name()), tier, List.copyOf(rewards)));
                }
                var match = ExperimentPatterns.REWARD.compiled().matcher(line);
                if (match.matches()) {
                    var reward = RewardLine.parse(match.group("reward"), Optional.ofNullable(match.group("source")));
                    if (!(reward instanceof RewardLine.Clicks)) rewards.add(reward);
                }
            }
            return Optional.empty();
        });
    }

    static Reading fromChat(ExperimentTask task, List<String> drops) {
        return new Reading(task, SuperpairsTier.UNKNOWN, drops.stream()
                .map(s -> RewardLine.parse(s, Optional.empty())).filter(r -> !(r instanceof RewardLine.Clicks)).toList());
    }
}
