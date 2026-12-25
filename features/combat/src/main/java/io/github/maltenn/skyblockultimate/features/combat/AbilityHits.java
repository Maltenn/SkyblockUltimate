package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Your last ability hit from the chat line, beside the average and best of that ability this session. */
final class AbilityHits {
    /** Source: Skyblocker ImplosionFilterTest.java, SpiritSceptreFilterTest.java; OBSERVED */
    static final TextPattern HIT = TextPattern.anchored("chat.combat.ability_hit", "Your ",
            "Your (?<ability>\\S.{0,39}?) hit (?<mobs>\\d{1,3}(?:,\\d{3})*|\\d{1,6}) enem(?:y|ies) for"
                    + " (?<damage>\\d[\\d,]{0,24})(?:\\.\\d+)? damage\\.",
            "Your Implosion hit 7 enemies for 4,452,817.4 damage.",
            "Your Spirit Sceptre hit 1 enemy for 47,253.4 damage.");
    static final ValueKey<String> ABILITY = ValueKey.of("combat.ability_hit", String.class);
    static final ValueKey<Long> MOBS = ValueKey.of("combat.ability_hit_mobs", Long.class);
    static final ValueKey<Long> DAMAGE = ValueKey.of("combat.ability_hit_damage", Long.class);
    static final ValueKey<Long> AVERAGE = ValueKey.of("combat.ability_hit_average", Long.class);
    static final ValueKey<Long> BEST = ValueKey.of("combat.ability_hit_best", Long.class);
    /** As long as the damage card itself stays, in ticks. */
    private static final int SHOWN = 100;

    private static final class Total {
        long hits, best;
        double damage;
    }

    private static final WarpMemory<Map<String, Total>> MEMORY = new WarpMemory<>(HashMap::new, WarpMemory.SESSION);

    private final Scheduler scheduler;
    private final ValuePublisher<String> ability;
    private final ValuePublisher<Long> mobs, damage, average, best;
    private Map<String, Total> totals;
    private Subscription hide;

    AbilityHits(FeatureContext context) {
        scheduler = context.scheduler();
        Values values = context.service(Values.class);
        ability = context.own(values.publish(ABILITY));
        mobs = context.own(values.publish(MOBS));
        damage = context.own(values.publish(DAMAGE));
        average = context.own(values.publish(AVERAGE));
        best = context.own(values.publish(BEST));
        totals = MEMORY.open(context, fresh -> {
            totals = fresh;
            clear();
        });
        context.own(context.service(Trackers.class).tracker(Id.of("combat_damage")).onReset(() -> {
            totals.clear();
            clear();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> clear()));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), HIT, match -> hit(match.group("ability"),
                number(match.group("mobs")), number(match.group("damage")))));
    }

    private static long number(String text) {
        try {
            return Long.parseLong(text.replace(",", ""));
        } catch (NumberFormatException tooLong) {
            return 0;
        }
    }

    private void hit(String name, long count, long amount) {
        if (count == 0 || amount == 0) return;
        Total total = totals.computeIfAbsent(name, ignored -> new Total());
        total.hits++;
        total.damage += amount;
        total.best = Math.max(total.best, amount);
        ability.set(name);
        mobs.set(count);
        damage.set(amount);
        // One hit is its own average and best.
        if (total.hits > 1) {
            average.set(Math.round(total.damage / total.hits));
            best.set(total.best);
        } else {
            average.clear();
            best.clear();
        }
        if (hide != null) hide.close();
        hide = scheduler.after(SHOWN, this::clear);
    }

    private void clear() {
        if (hide != null) hide.close();
        hide = null;
        ability.clear();
        mobs.clear();
        damage.clear();
        average.clear();
        best.clear();
    }

    static void rows(List<Element> rows, ValueReader values) {
        var name = values.get(ABILITY);
        if (name.isEmpty()) return;
        long count = values.get(MOBS).orElse(0L);
        rows.add(Ui.row(name.get(), HealthLabel.number(values.get(DAMAGE).orElse(0L)) + " · " + count
                + (count == 1 ? " mob" : " mobs"), Tone.NEUTRAL));
        values.get(AVERAGE).ifPresent(n -> rows.add(Ui.row("Average / best", HealthLabel.number(n) + " / "
                + HealthLabel.number(values.get(BEST).orElse(n)), Tone.NEUTRAL)));
    }
}
