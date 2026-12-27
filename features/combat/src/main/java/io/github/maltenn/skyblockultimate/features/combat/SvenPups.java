package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Sven's pups in tiers I to IV. Since Hypixel 0.28 each living pup gives the boss 25% damage resistance (its boss
 * menu says so), so the card counts yours. Tier V calls no pups.
 */
@RegisterFeature(id = "combat.sven_pups", islands = {"hub", "the_park", "foraging_1"})
public final class SvenPups implements Feature {
    /** One line when the last pup is gone and the boss takes full damage again. */
    public static final Setting<Boolean> ALERT = Setting.toggle("combat.sven_pups.alert", true);
    public static final ValueKey<Long> COUNT = ValueKey.of("slayer.sven_pups", Long.class);
    public static final ValueKey<Long> RESISTANCE = ValueKey.of("slayer.sven_resistance", Long.class);

    /** The name before 0.28 is Skyblocker's; the new ones follow the boss menu. no reference; UNVERIFIED */
    static final TextPattern PUP = TextPattern.of("mob.combat.sven_pups", "(?:Sven|Alpha Chief|Alpha) Pup",
            "Sven Pup", "Alpha Chief Pup", "Alpha Pup");
    /** A tag can miss a read or two: only a second without pups means they are dead. */
    static final long GONE_MILLIS = 1_000;

    private Subscription demand;
    private SpawnOwners owners;
    private ValuePublisher<Long> count, resistance;
    private long shown;
    private Instant lastSeen;

    @Override
    public void activate(FeatureContext context) {
        InstantSource clock = context.service(InstantSource.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        Mobs mobs = context.service(Mobs.class);
        Values values = context.service(Values.class);
        count = context.own(values.publish(COUNT));
        resistance = context.own(values.publish(RESISTANCE));
        shown = 0;
        lastSeen = null;
        owners = new SpawnOwners(12);
        demand = null;
        context.own(() -> {
            if (demand != null) demand.close();
        });
        quest(mobs, values.get(SlayerTracker.BOSS));
        context.own(values.observe(SlayerTracker.BOSS, boss -> quest(mobs, boss)));
        context.on(MobsUpdated.class, event -> {
            if (demand == null) return;
            Instant now = clock.instant();
            boolean boss = false;
            owners.forget(now);
            for (Mob mob : event.mobs()) {
                if (mob.boss() && SlayerLevels.fromBoss(mob.name()) == SlayerLevels.WOLF) {
                    owners.boss(mob, now);
                    boss |= mob.ownedByPlayer() && mob.health().orElse(1) > 0; // A killed boss stays a second.
                }
            }
            long pups = 0;
            for (Mob mob : event.mobs()) {
                if (PUP.compiled().matcher(mob.name()).matches() && mob.health().orElse(1) > 0
                        && owners.own(mob, now)) {
                    pups++;
                }
            }
            if (pups > 0) {
                lastSeen = now;
                show(pups);
            } else if (shown > 0 && !boss) {
                show(0); // The boss died, or both are out of sight: no news.
            } else if (shown > 0 && !now.isBefore(lastSeen.plusMillis(GONE_MILLIS))) {
                show(0);
                triggers.fire(Id.of("slayer.sven_pups_dead"), Map.of());
                if (settings.get(ALERT)) alerts.urgent("Pups dead · hit the boss", 2);
            }
        });
    }

    private void quest(Mobs mobs, Optional<String> line) {
        var tier = line.map(SlayerLevels.Tier::parse).orElse(null);
        boolean pups = tier != null && tier.line() == SlayerLevels.WOLF && tier.number() < 5;
        if (pups && demand == null) {
            demand = mobs.need();
        } else if (!pups && demand != null) {
            demand.close();
            demand = null;
            show(0);
        }
    }

    private void show(long pups) {
        if (pups == shown) return;
        shown = pups;
        if (pups == 0) {
            count.clear();
            resistance.clear();
        } else {
            count.set(pups);
            resistance.set(Math.min(100, pups * 25));
        }
    }

    static void rows(List<Element> rows, ValueReader values) {
        values.get(COUNT).ifPresent(n -> rows.add(Ui.row("Pups", n + " · boss resists "
                + values.get(RESISTANCE).orElse(0L) + "%", Tone.WARNING)));
    }
}
