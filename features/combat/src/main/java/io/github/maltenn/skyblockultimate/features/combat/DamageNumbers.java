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
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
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
import java.util.Optional;

/** Damage numbers shortened, joined or hidden, and the card about them. The counting is {@link HitReading}. */
@RegisterFeature(id = "combat.damage")
public final class DamageNumbers implements Feature {
    private static final String PREFIX = "combat.damage.";
    /** {@code fight}: near your own Slayer boss and in the Ashfang fight. Counting goes on either way. */
    public static final Setting<String> HIDE = Setting.choice(PREFIX + "hide", "never", "never", "fight", "always");
    private static final double FIGHT_RANGE = 12;
    /** Mythological mobs whose health everybody around watches (names as in the world module's RarePatterns). */
    private static final List<String> RARE = List.of("Minos Inquisitor", "King Minos", "Manticore", "Sphinx");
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

    private Mobs mobs;
    private Settings settings;
    private InstantSource clock;
    private NameTagText.Handle handle;
    private SplashStack stack;
    private boolean identified;
    private boolean hiding;

    @Override
    public void activate(FeatureContext context) {
        HitReading.READING.join(context);
        stack = new SplashStack();
        hiding = false;
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        Values values = context.service(Values.class);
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
        identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (identified) {
                resetWindow();
            }
            identified = id.isPresent();
        }));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) {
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

    private void resetWindow() {
        stack = new SplashStack();
        handle.refresh();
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
        if (!settings.get(MERGE)) {
            return;
        }
        var now = clock.instant();
        boolean changed = stack.begin(now);
        long minimum = settings.get(MIN);
        for (var tag : mobs.nameTags()) {
            Splash splash = DamageSplash.parse(tag.text()).orElse(null);
            if (splash != null && splash.amount() >= minimum) {
                changed |= stack.offer(tag, splash.amount(), now);
            }
        }
        if (changed) {
            handle.refresh();
        }
    }

    private boolean hides(Vec3 player) {
        return switch (settings.get(HIDE)) {
            case "always" -> true;
            case "fight" -> mobs.nearby().stream().anyMatch(mob -> (mob.boss()
                    && (mob.ownedByPlayer() || mob.name().equals("Ashfang")) || rare(mob.name()))
                    && mob.position().distanceTo(player) <= FIGHT_RANGE);
            default -> false;
        };
    }

    /** Also with a word in front, such as Exalted Minos Inquisitor. Loot sharers read its health too, so its owner does not matter. */
    private static boolean rare(String name) {
        for (String kind : RARE)
            if (name.endsWith(kind) && (name.length() == kind.length() || name.charAt(name.length() - kind.length() - 1) == ' '))
                return true;
        return false;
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
        values.get(CRIT_PERCENT).ifPresent(n -> rows.add(Ui.row("Crit hits", n + "%")));
        values.get(BIGGEST).ifPresent(n -> rows.add(Ui.row("Biggest hit", HealthLabel.number(n), Tone.NEUTRAL)));
        values.get(BEST).ifPresent(n -> rows.add(Ui.row("Best hit ever", HealthLabel.number(n), Tone.NEUTRAL)));
        return Ui.card(Ui.header("Damage/s", Ui.value(HealthLabel.number(rate.get()))), rows);
    }
}
