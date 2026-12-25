package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.features.dungeons.ChestProfitLedger.Result;
import java.time.InstantSource;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Counts the profit of the dungeon chests you open. A chest counts once, when its rewards come in chat right after
 * its menu or when it shows as opened after it was seen closed. One with an item without a price does not count.
 */
final class ChestClaims {
    static final Id TRACKER = Id.of("dungeon_chests");
    private static final String BOOK = "Enchanted Book";
    private final Tracker tracker;
    private final InstantSource clock;
    private final FeatureContext context;
    private final RewardWindow window = new RewardWindow();
    private final Map<String, Result> closed = new HashMap<>();
    private final Set<String> claimed = new HashSet<>();
    /** After one reroll every chest of the run says so, but only one Kismet Feather was used. */
    private boolean featherPaid;
    /** Any indented line can be a reward, so chat is only read around an open chest. */
    private Subscription chat;

    ChestClaims(FeatureContext context) {
        this.context = context;
        tracker = context.service(Trackers.class).tracker(TRACKER);
        clock = context.service(InstantSource.class);
        context.own((Subscription) this::quiet);
        context.scheduler().every(60, () -> {
            if (chat != null && window.tier(clock.millis()).isEmpty()) quiet();
        });
    }

    void reset() {
        closed.clear();
        claimed.clear();
        featherPaid = false;
        window.reset();
        quiet();
    }

    private void quiet() {
        if (chat != null) chat.close();
        chat = null;
    }

    void menu(String title) {
        window.menu(title, clock.millis());
        if (chat != null || window.tier(clock.millis()).isEmpty()) return;
        var patterns = context.service(ChatPatterns.class);
        var plain = patterns.on(context.featureId(), RareRewardPatterns.PLAIN, m -> reward(m.group("item")));
        var rare = patterns.on(context.featureId(), RareRewardPatterns.OWN, m -> reward(m.group("item")));
        chat = () -> {
            plain.close();
            rare.close();
        };
    }

    private void reward(String line) {
        var result = closed.get(window.tier(clock.millis()));
        if (result == null) return;
        String item = ChestProfitReader.drop(line.strip()).name();
        // A book in the chest is only an "Enchanted Book"; chat names the enchantment as well.
        if (result.chest().drops().stream().anyMatch(drop -> drop.name().equals(item)
                || drop.name().equals(BOOK) && item.startsWith(BOOK + " ("))) claim(result);
    }

    void see(Collection<Result> rows) {
        for (var row : rows) {
            if (!row.chest().opened()) {
                if (row.complete()) closed.put(row.tier(), row);
                else closed.remove(row.tier());
            } else if (closed.containsKey(row.tier())) {
                claim(closed.get(row.tier()));
            }
        }
    }

    private void claim(Result result) {
        if (!claimed.add(result.tier())) return;
        long profit = result.profit() + (featherPaid ? Math.round(result.feather()) : 0);
        if (!tracker.count("profit", profit)) return;
        tracker.count("opened", 1);
        featherPaid |= result.feather() > 0;
    }
}
