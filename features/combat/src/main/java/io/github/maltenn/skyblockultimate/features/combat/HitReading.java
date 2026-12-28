package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedListener;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.DamageSplash;
import io.github.maltenn.skyblockultimate.api.world.DamageSplash.Splash;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.time.InstantSource;
import java.util.Map;

/**
 * Damage counted from the numbers that appear near the player, for {@link DamageNumbers} and {@link BestHit}. The
 * game never says whose number it is: one that first shows within {@link DamageNumbers#DPS_RANGE} blocks counts as
 * the player's, so a teammate's hit on the same mob can count too.
 */
final class HitReading implements Feature {
    static final SharedReading<HitReading> READING = new SharedReading<>(HitReading::new);
    /** Hears of a new best hit of this profile, with the hit it beat. */
    static final SharedListener<Best> BEST = new SharedListener<>();
    private static final WarpMemory<DamageLedger> MEMORY = new WarpMemory<>(DamageLedger::new, WarpMemory.SESSION);

    private static final Setting<Boolean> DAMAGE = Setting.toggle("combat.damage.enabled", true);
    private static final Setting<Boolean> BEST_HIT = Setting.toggle("combat.best_hit.enabled", true);

    /** A live hit that beats the profile's best. */
    interface Best {
        void beaten(long amount, long previous);
    }

    private ValuePublisher<Long> dps;
    private ValuePublisher<Long> hits;
    private ValuePublisher<Long> crit;
    private ValuePublisher<Long> last;
    private ValuePublisher<Long> biggest;
    private ValuePublisher<Long> session;
    private ValuePublisher<Long> best;
    private Values values;
    private Mobs mobs;
    private Settings settings;
    private InstantSource clock;
    private Triggers triggers;
    private Tracker tracker;
    private DamageLedger ledger;
    private boolean identified;
    private long record;
    private long pending = -1;

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("combat_damage"));
        values = context.service(Values.class);
        dps = context.own(values.publish(DamageNumbers.DPS));
        hits = context.own(values.publish(DamageNumbers.HITS));
        crit = context.own(values.publish(DamageNumbers.CRIT_PERCENT));
        last = context.own(values.publish(DamageNumbers.LAST));
        biggest = context.own(values.publish(DamageNumbers.BIGGEST));
        session = context.own(values.publish(DamageNumbers.SESSION));
        best = context.own(values.publish(DamageNumbers.BEST));
        ledger = MEMORY.open(context, fresh -> {
            ledger = fresh;
            biggest.clear();
            session.clear();
        }, on -> on.get(DAMAGE) || on.get(BEST_HIT));
        ledger.clearWindow();
        if (ledger.biggest() >= 0) {
            biggest.set(ledger.biggest());
            session.set(ledger.total());
        }
        profile(values.get(SkyblockValues.PROFILE_ID).isPresent());
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (identified) {
                resetWindow();
            }
            profile(id.isPresent());
        }));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) {
                pending = -1;
                resetWindow();
            }
        });
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> resetWindow()));
        context.on(MobsUpdated.class, ignored -> read());
    }

    private void profile(boolean known) {
        identified = known;
        record = -1;
        best.clear();
        if (known) {
            try {
                record = Long.parseLong(tracker.label("best").orElse("-1"));
            } catch (NumberFormatException ignored) {
                // A damaged label can be replaced by the next hit.
            }
            if (record >= 0) {
                best.set(record);
            }
            if (pending >= 0) {
                save(pending, false);
            }
            pending = -1;
        }
    }

    private void save(long amount, boolean live) {
        if (!identified) {
            pending = Math.max(amount, pending);
        } else if (amount > record) {
            long previous = record;
            record = amount;
            tracker.setLabel("best", Long.toString(amount));
            best.set(amount);
            if (live && previous >= 0) {
                triggers.fire(Id.of("combat.damage_best"), Map.of("amount", amount, "previous", previous));
                BEST.of(values).ifPresent(listener -> listener.beaten(amount, previous));
            }
        }
    }

    private void resetWindow() {
        ledger.clearWindow();
        dps.clear();
        hits.clear();
        crit.clear();
        last.clear();
    }

    private void read() {
        var player = mobs.player().orElse(null);
        if (player == null) {
            resetWindow();
            return;
        }
        var now = clock.instant();
        ledger.begin(now);
        long range = settings.get(DamageNumbers.DPS_RANGE);
        long threshold = settings.get(DamageNumbers.BIG_HIT);
        for (var tag : mobs.nameTags()) {
            Splash splash = DamageSplash.parse(tag.text()).orElse(null);
            if (splash != null
                    && ledger.count(tag.id(), splash, player.distanceTo(tag.position()), range, now)) {
                if (threshold > 0 && splash.amount() >= threshold) {
                    triggers.fire(Id.of("combat.damage_big_hit"), Map.of("amount", splash.amount(), "crit", splash.crit()));
                }
                save(splash.amount(), true);
            }
        }
        ledger.dps(now).ifPresentOrElse(dps::set, dps::clear);
        ledger.critPercent().ifPresentOrElse(crit::set, crit::clear);
        if (ledger.hits() > 0) {
            hits.set(ledger.hits());
        } else {
            hits.clear();
        }
        if (ledger.last() >= 0) {
            last.set(ledger.last());
            biggest.set(ledger.biggest());
            session.set(ledger.total());
        } else {
            last.clear();
        }
    }
}
