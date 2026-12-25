package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.DamageSplash.Splash;
import io.github.maltenn.skyblockultimate.api.world.DamageSplash;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Edit;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import io.github.maltenn.skyblockultimate.api.world.NameTagText;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "combat.damage")
public final class DamageNumbers implements Feature {
    private static final String PREFIX = "combat.damage.";
    /** {@code fight}: near your own Slayer boss and in the Ashfang fight. Counting goes on either way. */
    public static final Setting<String> HIDE = Setting.choice(PREFIX + "hide", "never", "never", "fight", "always");
    private static final double FIGHT_RANGE = 12;
    public static final Setting<Boolean> COMPACT = Setting.toggle(PREFIX + "compact", true);
    public static final Setting<Long> DIGITS = Setting.wholeNumber(PREFIX + "digits", 3, 2, 5);
    public static final Setting<Long> MIN = Setting.wholeNumber(PREFIX + "min", 1000, 0, 1_000_000);
    public static final Setting<String> CRIT_STYLE = Setting.choice(PREFIX + "crit_style", "game", "game", "plain");
    public static final Setting<Boolean> MERGE = Setting.toggle(PREFIX + "merge", false);
    public static final Setting<Long> DPS_RANGE = Setting.wholeNumber(PREFIX + "dps_range", 8, 2, 32);
    public static final Setting<Long> BIG_HIT = Setting.wholeNumber(PREFIX + "big_hit", 0, 0, 1_000_000_000_000L);

    public static final ValueKey<Long> DPS = ValueKey.of("combat.damage_dps", Long.class);
    public static final ValueKey<Long> HITS = ValueKey.of("combat.damage_hits", Long.class);
    public static final ValueKey<Long> CRIT_PERCENT = ValueKey.of("combat.damage_crit_percent", Long.class);
    public static final ValueKey<Long> LAST = ValueKey.of("combat.damage_last", Long.class);
    public static final ValueKey<Long> BIGGEST = ValueKey.of("combat.damage_biggest", Long.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("combat.damage_session", Long.class);
    public static final ValueKey<Long> BEST = ValueKey.of("combat.damage_best", Long.class);

    private ValuePublisher<Long> dps;
    private ValuePublisher<Long> hits;
    private ValuePublisher<Long> crit;
    private ValuePublisher<Long> last;
    private ValuePublisher<Long> biggest;
    private ValuePublisher<Long> session;
    private ValuePublisher<Long> best;
    private Mobs mobs;
    private Settings settings;
    private InstantSource clock;
    private Triggers triggers;
    private Tracker tracker;
    private NameTagText.Handle handle;
    private static final WarpMemory<DamageLedger> MEMORY = new WarpMemory<>(DamageLedger::new, WarpMemory.SESSION);
    private DamageLedger ledger;
    private SplashStack stack;
    private boolean identified;
    private boolean hiding;
    private long record;
    private long pending;

    @Override
    public void activate(FeatureContext context) {
        stack = new SplashStack();
        pending = -1;
        hiding = false;
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("combat_damage"));
        Values values = context.service(Values.class);
        dps = context.own(values.publish(DPS));
        hits = context.own(values.publish(HITS));
        crit = context.own(values.publish(CRIT_PERCENT));
        last = context.own(values.publish(LAST));
        biggest = context.own(values.publish(BIGGEST));
        session = context.own(values.publish(SESSION));
        best = context.own(values.publish(BEST));
        ledger = MEMORY.open(context, fresh -> {
            ledger = fresh;
            biggest.clear();
            session.clear();
        });
        ledger.clearWindow();
        if (ledger.biggest() >= 0) {
            biggest.set(ledger.biggest());
            session.set(ledger.total());
        }
        new AbilityHits(context);
        handle = context.own(context.service(NameTagText.class).add(context.featureId(), this::rewrite));
        for (Setting<?> setting : List.of(HIDE, COMPACT, DIGITS, MIN, CRIT_STYLE, MERGE, DPS_RANGE, BIG_HIT)) {
            context.own(settings.onChange(setting, ignored -> {
                if (setting == MERGE || setting == MIN) {
                    stack = new SplashStack();
                }
                handle.refresh();
            }));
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
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.damage").hiddenByDefault()
                .name("Damage per second").placement(Placement.below(Id.of("combat.health"), 4))
                .show(Show.WHEN_ACTIVE).happening(v -> v.get(DPS).isPresent() || v.get(AbilityHits.ABILITY).isPresent())
                .activity(DPS, HITS, AbilityHits.DAMAGE).content(DamageNumbers::content)
                .preview(DPS, 1_240_000L).preview(HITS, 38L).preview(CRIT_PERCENT, 42L)
                .preview(BIGGEST, 8_900_000L).preview(BEST, 12_300_000L).build()));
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
            }
        }
    }

    private void resetWindow() {
        ledger.clearWindow();
        stack = new SplashStack();
        handle.refresh();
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
        boolean hide = hides(player);
        if (hide != hiding) {
            hiding = hide;
            handle.refresh();
        }
        var now = clock.instant();
        ledger.begin(now);
        boolean merge = settings.get(MERGE);
        boolean changed = merge && stack.begin(now);
        long minimum = settings.get(MIN);
        long range = settings.get(DPS_RANGE);
        long threshold = settings.get(BIG_HIT);
        for (var tag : mobs.nameTags()) {
            Splash splash = DamageSplash.parse(tag.text()).orElse(null);
            if (splash == null) {
                continue;
            }
            if (merge && splash.amount() >= minimum) {
                changed |= stack.offer(tag, splash.amount(), now);
            }
            if (ledger.count(tag.id(), splash, player.distanceTo(tag.position()), range, now)) {
                if (threshold > 0 && splash.amount() >= threshold) {
                    triggers.fire(Id.of("combat.damage_big_hit"), Map.of("amount", splash.amount(), "crit", splash.crit()));
                }
                save(splash.amount(), true);
            }
        }
        if (changed) {
            handle.refresh();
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

    private boolean hides(Vec3 player) {
        return switch (settings.get(HIDE)) {
            case "always" -> true;
            case "fight" -> mobs.nearby().stream().anyMatch(mob -> mob.boss()
                    && (mob.ownedByPlayer() || mob.name().equals("Ashfang"))
                    && mob.position().distanceTo(player) <= FIGHT_RANGE);
            default -> false;
        };
    }

    private Optional<Edit> rewrite(Tag tag) {
        boolean merge = settings.get(MERGE);
        if (hiding && DamageSplash.parse(tag.plain()).isPresent()) {
            return Optional.of(Edit.hide());
        }
        if (!settings.get(COMPACT) && !merge) {
            return Optional.empty();
        }
        var decision = merge ? stack.decision(tag.entityId(), tag.plain()) : null;
        if (decision != null && decision.hidden()) {
            return Optional.of(Edit.hide());
        }
        Splash splash = DamageSplash.parse(tag.plain()).orElse(null);
        if (splash == null || splash.amount() < settings.get(MIN)) {
            return Optional.empty();
        }
        long amount = decision == null ? splash.amount() : decision.sum();
        String number = CompactNumber.format(amount, settings.get(DIGITS).intValue());
        return Optional.of(Edit.text(SplashPaint.paint(tag, splash, number,
                "plain".equals(settings.get(CRIT_STYLE)), decision == null ? 1 : decision.count())));
    }

    static Element content(ValueReader values) {
        var rate = values.get(DPS);
        List<Element> rows = new ArrayList<>();
        AbilityHits.rows(rows, values);
        if (rate.isEmpty()) {
            // An ability can hit further away than damage numbers are counted.
            return rows.isEmpty() ? Ui.hint("Hit a mob to see your damage") : Ui.card(Ui.header("Ability hit"), rows);
        }
        values.get(CRIT_PERCENT).ifPresent(n -> rows.add(Ui.row("Crit hits", n + "%",
                n >= 50 ? Tone.WARNING : Tone.NEUTRAL)));
        values.get(BIGGEST).ifPresent(n -> rows.add(Ui.row("Biggest hit", HealthLabel.number(n), Tone.NEUTRAL)));
        values.get(BEST).ifPresent(n -> rows.add(Ui.row("Best hit ever", HealthLabel.number(n), Tone.SUCCESS)));
        return Ui.card(Ui.header("Damage/s", Ui.value(HealthLabel.number(rate.get()), Tone.INFO)), rows);
    }
}
