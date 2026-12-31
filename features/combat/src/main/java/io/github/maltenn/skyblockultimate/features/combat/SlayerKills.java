package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Map;

/**
 * How many of each boss the player killed at each tier, per profile (Marc, 2026-12-30: "it should always track").
 * It counts while any slayer feature is on, and also while the player has paused the trackers. It fires the trigger
 * {@code slayer.boss_slain} (fields {@code boss}, {@code seconds}) for the collection log and the player's own rules,
 * so neither depends on the Slayer card.
 */
final class SlayerKills implements Feature {
    static final SharedReading<SlayerKills> READING = new SharedReading<>(SlayerKills::new);
    static final Id TRACKER = Id.of("slayer_kills");
    /** Kept on the disk: the "QUEST COMPLETE" line of a boss that is counted can come after a restart. */
    private static final String CLAIM = "claim";
    private static final String SEEDED = "seeded";
    /** The kill can be told after the sidebar let go of the quest, and a boss in its cocoon has none either. */
    private static final long GONE_MILLIS = 15_000;

    private static final class Quest {
        Instant start;
    }

    private static final WarpMemory<Quest> MEMORY = new WarpMemory<>(Quest::new, WarpMemory.TRANSFER_MILLIS);
    private Quest quest;
    private String name = "";
    private Tracker tracker;
    private Tier tier;
    private long goneAt;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        Values values = context.service(Values.class);
        Trackers trackers = context.service(Trackers.class);
        InstantSource clock = context.service(InstantSource.class);
        tracker = trackers.tracker(TRACKER);
        Triggers triggers = context.service(Triggers.class);
        quest = MEMORY.open(context, next -> quest = next, settings -> true);
        values.get(SlayerTracker.BOSS).ifPresent(boss -> seen(boss, clock));
        context.own(values.observe(SlayerTracker.BOSS, boss -> {
            if (boss.isPresent()) seen(boss.get(), clock);
            else goneAt = clock.millis();
        }));
        // Progress to a boss belongs to a new quest, so nothing is left to claim.
        context.own(values.observe(SlayerTracker.XP_CURRENT, xp -> {
            if (xp.isPresent()) claimed();
        }));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SlayerTracker.STARTED, m -> {
            claimed();
            quest.start = clock.instant();
        }));
        context.own(chat.on(context.featureId(), SlayerTracker.FAILED, m -> {
            claimed();
            quest.start = null;
        }));
        context.own(chat.on(context.featureId(), SlayerTracker.SLAIN, m -> {
            if (tracker.label(CLAIM).isPresent()) {
                claimed();
                if (m.group("slain") == null) return;
            }
            if (m.group("slain") != null) tracker.setLabel(CLAIM, "1");
            boolean known = values.get(SlayerTracker.BOSS).isPresent() || clock.millis() - goneAt <= GONE_MILLIS;
            if (tier != null && known) tracker.add(key(tier), 1);
            long seconds = quest.start == null ? 0 : Duration.between(quest.start, clock.instant()).toSeconds();
            quest.start = null;
            triggers.fire(Id.of("slayer.boss_slain"), Map.of("boss", known ? name : "", "seconds", seconds));
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            name = values.get(SlayerTracker.BOSS).orElse("");
            tier = name.isEmpty() ? null : Tier.parse(name);
            if (id.isPresent()) seed(trackers);
        }));
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) seed(trackers);
    }

    private void seen(String boss, InstantSource clock) {
        name = boss;
        tier = Tier.parse(boss);
        if (quest.start == null) quest.start = clock.instant();
    }

    private void claimed() {
        if (tracker.label(CLAIM).isPresent()) tracker.removeLabel(CLAIM);
    }

    /** Kills from before this count: slayer profit and the fight records each saw a part of them. */
    private void seed(Trackers trackers) {
        if (tracker.label(SEEDED).isPresent()) return;
        Tracker profit = trackers.tracker(SlayerTracker.TRACKER);
        FightRecords fights = new FightRecords(trackers.tracker(SlayerBest.TRACKER));
        for (var line : SlayerLevels.values()) {
            for (int n = 1; n <= line.maxTier(); n++) {
                Tier each = new Tier(line, n);
                double before = Math.max(profit.total("bosses_" + FightRecords.name(line) + "_" + n), fights.fights(each));
                if (before > tracker.total(key(each))) tracker.replace(key(each), before);
            }
        }
        tracker.setLabel(SEEDED, "1");
    }

    private static String key(Tier tier) {
        return tier.line().type + "_" + tier.number();
    }

    static long count(Tracker tracker, Tier tier) {
        return Math.round(tracker.total(key(tier)));
    }
}
