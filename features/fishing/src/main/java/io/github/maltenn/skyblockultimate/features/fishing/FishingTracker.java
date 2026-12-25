package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The fishing panel (#119): sea creatures caught this session and per hour, catches since your
 * last rare creature (and which it was), and on the Crimson Isle trophy fish: the total, the last
 * catch, an alert for a Diamond and for the first catch of any fish in any tier. Counts are kept
 * per profile ({@code sea_creatures} and {@code trophy_fish} trackers). The panel shows while you
 * fish and hides {@link #IDLE} after the last catch.
 *
 * <p>Publishes {@code fishing.caught_session}, {@code fishing.caught_per_hour},
 * {@code fishing.since_rare}, {@code fishing.last_rare}, {@code fishing.trophy_total},
 * {@code fishing.trophy_last}; fires {@code fishing.trophy} (fields {@code fish}, {@code tier},
 * {@code first}).
 */
@RegisterFeature(id = "fishing.tracker")
public final class FishingTracker implements Feature {
    /** Everything caught this session, before costs. */
    public static final ValueKey<Long> PROFIT = ValueKey.of("fishing.profit", Long.class);
    public static final ValueKey<Long> PROFIT_PER_HOUR = ValueKey.of("fishing.profit_per_hour", Long.class);
    public static final ValueKey<Long> LIFETIME = ValueKey.of("fishing.profit_total", Long.class);
    /** The same without {@link #COSTS}. Equal to them while {@link #BAIT_COSTS} is off. */
    public static final ValueKey<Long> NET = ValueKey.of("fishing.profit_net", Long.class);
    public static final ValueKey<Long> NET_PER_HOUR = ValueKey.of("fishing.profit_net_per_hour", Long.class);
    public static final ValueKey<Long> NET_TOTAL = ValueKey.of("fishing.profit_net_total", Long.class);
    /** Bait, Shurikens and Moby-Ducks used this session, off while {@link #BAIT_COSTS} is. */
    public static final ValueKey<Long> COSTS = ValueKey.of("fishing.costs", Long.class);
    public static final ValueKey<Long> COSTS_PER_HOUR = ValueKey.of("fishing.costs_per_hour", Long.class);
    /** Bait and other things used this session whose price is unknown. */
    public static final ValueKey<Long> COSTS_UNPRICED = ValueKey.of("fishing.costs_unpriced", Long.class);
    /** The part of {@link #COSTS} that was bait. */
    public static final ValueKey<Long> BAIT_COST = ValueKey.of("fishing.bait_cost", Long.class);
    public static final ValueKey<Long> BAIT_USED = ValueKey.of("fishing.bait_used", Long.class);
    /** The bait in use and what it lost so far, only while it costs more than it brings. */
    public static final ValueKey<String> BAIT_LOSS = ValueKey.of("fishing.bait_loss", String.class);
    public static final ValueKey<String> TOP = ValueKey.of("fishing.top", String.class);
    /** Items this session without a value, where only NPC prices count. */
    public static final ValueKey<Long> UNPRICED = ValueKey.of("fishing.profit_unpriced", Long.class);
    public static final Setting<Boolean> BAIT_COSTS = Setting.toggle("fishing.tracker.bait_costs", true);
    public static final Setting<Long> CATCH_VALUE = Setting.wholeNumber("fishing.tracker.catch_value",
            100_000, 0, 10_000_000_000L);
    public static final Setting<String> LEAVE_OUT = Setting.text("fishing.tracker.leave_out", "").more();
    public static final ValueKey<Long> CAUGHT_SESSION = ValueKey.of("fishing.caught_session", Long.class);
    public static final ValueKey<Long> CAUGHT_PER_HOUR = ValueKey.of("fishing.caught_per_hour", Long.class);
    public static final ValueKey<Long> SINCE_RARE = ValueKey.of("fishing.since_rare", Long.class);
    public static final ValueKey<String> LAST_RARE = ValueKey.of("fishing.last_rare", String.class);
    public static final ValueKey<Long> TROPHY_TOTAL = ValueKey.of("fishing.trophy_total", Long.class);
    public static final ValueKey<String> TROPHY_LAST = ValueKey.of("fishing.trophy_last", String.class);
    /** True while fishing: a cast or a catch within {@link #IDLE}. Kept by {@link FishingActivity}. */
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("fishing.active", Boolean.class);
    public static final Setting<Boolean> TROPHY_ALERTS = Setting.toggle("fishing.tracker.trophy_alerts", true);
    public static final Setting<Boolean> GOLD_ALERTS = Setting.toggle("fishing.tracker.gold_alerts", false);
    public static final Id TROPHY_TRACKER = Id.of("trophy_fish");
    static final Duration IDLE = Duration.ofMinutes(3);
    static final String CAUGHT = "caught";
    static final String SINCE = "since_rare";

    // Preserve the grouping of the original five override keys when adding alternate wording.
    private static final List<String> ORIGINAL = List.of(
            "A Squid appeared.",
            "You caught a Sea Walker.",
            "You stumbled upon a Sea Guardian.",
            "It looks like you've disrupted the Sea Witch's brewing session. Watch out, she's furious!",
            "You reeled in a Sea Archer.",
            "The Rider of the Deep has emerged.",
            "Huh? A Catfish!",
            "Is this even a fish? It's the Carrot King!",
            "Gross! A Sea Leech!",
            "You've discovered a Guardian Defender of the sea.",
            "You have awoken the Deep Sea Protector, prepare for a battle!",
            "A Night Squid appeared.",
            "From beneath the lava appears a Magma Slug.",
            "You hear a faint Moo from the lava... A Moogma appears.",
            "A small but fearsome Lava Leech emerges.",
            "You feel the heat radiating as a Pyroclastic Worm surfaces.",
            "A Lava Flame flies out from beneath the lava.",
            "A Fire Eel slithers out from the depths.",
            "Taurus and his steed emerge.",
            "A Frozen Steve has been caught!",
            "It's a snowman! He looks harmless.",
            "The Grinch stole Jerry's Gifts...get them back!",
            "Frosty the snow blaster is here to bring some chills!",
            "A tiny fin emerges from the water, you've caught a Nurse Shark.",
            "You spot a fin as blue as the water it came from, it's a Blue Shark.",
            "A striped beast bounds from the depths, the wild Tiger Shark!",
            "Phew! It's only a Scarecrow.",
            "You hear trotting from beneath the waves, you caught a Nightmare.",
            "It must be a full moon, a Werewolf appears.",
            "A Trash Gobbler is attracted to the trash you're fishing.",
            "A Dumpster Diver has emerged from the swamp!",
            "A Banshee screams from the depths!",
            "An Oasis Rabbit appears from the water.",
            "An Oasis Sheep appears from the water.",
            "A Water Worm surfaces!",
            "A Poisoned Water Worm surfaces!",
            "A Flaming Worm surfaces from the depths!",
            "A Lava Blaze has surfaced from the depths!",
            "A Lava Pigman arose from the depths!");

    static final List<String> COMMON = java.util.stream.Stream.concat(ORIGINAL.stream(),
            SeaCreatureCatalog.all().stream().filter(s -> !s.rare())
                    .flatMap(s -> s.messages().stream()).filter(message -> !ORIGINAL.contains(message))).toList();

    /**
     * Source: Feesh SeaCreatures.kt (exact unformatted line), Skyblocker SeaCreature.java, SkyHanni-REPO
     * SeaCreatures (copied in Skysoft sea_creature_catches.json); OBSERVED for one line of every species but
     * Sea Emperor. The alternates in data/fishing/sea_creatures.csv that no reference has (a second Night Squid,
     * Frozen Steve, Frosty, Werewolf, Trash Gobbler and Banshee line, case and full-stop variants, both Sea
     * Emperor lines) are no reference; UNVERIFIED (playtest step fishing.compact_catch)
     */
    static final List<TextPattern> COMMON_CATCHES = commonPatterns();
    static final int GROUP = 8;

    /** Source: SkyHanni TrophyFishMessages.kt, Feesh TrophyCatchPublisher.kt (any icon before the title, the
     * " x2" suffix of a double catch); OBSERVED. The examples without an icon are ours. */
    static final TextPattern TROPHY = TextPattern.anchored("chat.fishing.trophy_fish", "TROPHY FISH!",
            "(?:\\S )?TROPHY FISH! You caught (?:an? )?(?<fish>[A-Za-z0-9_'-][A-Za-z0-9_' -]*?) "
                    + "(?<tier>BRONZE|SILVER|GOLD|DIAMOND)(?: x(?<count>\\d{1,3}))?[!.]",
            "\uE02A TROPHY FISH! You caught Blobfish BRONZE!", "\uE02A TROPHY FISH! You caught Lavahorse SILVER!",
            "\uE02A TROPHY FISH! You caught a Lavahorse BRONZE!",
            "\uE02A TROPHY FISH! You caught Steaming-Hot Flounder GOLD!",
            "\uE02A TROPHY FISH! You caught Mana Ray BRONZE x2!",
            "TROPHY FISH! You caught a Moldfin SILVER.", "TROPHY FISH! You caught an Obfuscated 1 DIAMOND.");

    static int trophyCount(TextMatch match) {
        String count = match.group("count");
        return count == null ? 1 : Math.max(1, Integer.parseInt(count));
    }

    static final Setting<Boolean> ENABLED = Setting.toggle("fishing.tracker.enabled", true);

    /** The last notable catches of this session. Every island change restarts the feature. */
    private static final class Session {
        private String rare, trophy;
    }
    private static final AcrossWarps<Session> SESSION = new AcrossWarps<>(Session::new);
    private Session last;

    private static List<TextPattern> commonPatterns() {
        List<TextPattern> patterns = new ArrayList<>();
        for (int from = 0; from < COMMON.size(); from += GROUP) {
            List<String> group = COMMON.subList(from, Math.min(from + GROUP, COMMON.size()));
            String alternatives = String.join("|", group.stream().map(java.util.regex.Pattern::quote).toList());
            patterns.add(TextPattern.of("chat.fishing.common_catch_" + (from / GROUP + 1),
                    "(?<double>Double Hook! )?(?:" + alternatives + ")", group.toArray(String[]::new)));
        }
        return List.copyOf(patterns);
    }

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        Values values = context.service(Values.class);
        InstantSource clock = context.service(InstantSource.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        ChatPatterns chat = context.service(ChatPatterns.class);
        Tracker creatures = context.service(Trackers.class).tracker(SeaCreatureAlerts.TRACKER);
        Tracker trophies = context.service(Trackers.class).tracker(TROPHY_TRACKER);
        ValuePublisher<Long> session = context.own(values.publish(CAUGHT_SESSION));
        ValuePublisher<Long> perHour = context.own(values.publish(CAUGHT_PER_HOUR));
        ValuePublisher<Long> since = context.own(values.publish(SINCE_RARE));
        ValuePublisher<String> lastRare = context.own(values.publish(LAST_RARE));
        ValuePublisher<Long> trophyTotal = context.own(values.publish(TROPHY_TOTAL));
        ValuePublisher<String> trophyLast = context.own(values.publish(TROPHY_LAST));
        last = SESSION.of(values);
        context.own(() -> {
            if (!settings.get(ENABLED)) SESSION.forget(values);
        });
        Runnable showLast = () -> {
            if (last.rare == null) lastRare.clear();
            else lastRare.set(last.rare);
            if (last.trophy == null) trophyLast.clear();
            else trophyLast.set(last.trophy);
        };
        showLast.run();
        SpeciesCounter counter = new SpeciesCounter();
        SeaCreatureSpecies.pair(context, counter, clock);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            counter.cancel();
            if (id.isEmpty()) return;
            last = SESSION.of(values, id.get());
            showLast.run();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> counter.cancel()));
        Runnable caught = () -> FishingActivity.READING.running(values).ifPresent(FishingActivity::touch);
        FishingProfit loot = new FishingProfit(context, caught);

        Runnable publish = () -> {
            loot.publish();
            session.set(Math.round(creatures.session(CAUGHT)));
            perHour.set(Math.round(creatures.perHour(CAUGHT)));
            since.set(Math.round(creatures.total(SINCE)));
            trophyTotal.set(Math.round(trophies.total("total")));
        };
        java.util.function.Consumer<TextMatch> common = m -> {
            int n = counter.count(clock.instant(), m.group("double") != null, true);
            loot.creature(SeaCreatureCatalog.catchName(m.text()), n);
            creatures.add(CAUGHT, n);
            creatures.add(SINCE, n);
            caught.run();
            publish.run();
        };
        for (TextPattern pattern : COMMON_CATCHES) {
            context.own(chat.on(context.featureId(), pattern, common::accept));
        }
        for (SeaCreatureAlerts.Creature creature : SeaCreatureAlerts.CREATURES) {
            context.own(chat.on(context.featureId(), creature.pattern(), m -> {
                int n = counter.count(clock.instant(), m.group("double") != null, true);
                loot.creature(creature.name(), n);
                creatures.add(CAUGHT, n);
                creatures.add(SINCE, -creatures.total(SINCE));
                last.rare = creature.name();
                lastRare.set(last.rare);
                caught.run();
                publish.run();
            }));
        }
        context.own(chat.on(context.featureId(), TROPHY, m -> {
            String fish = m.group("fish");
            String tier = m.group("tier");
            loot.trophy(fish, tier, trophyCount(m));
            String key = TrophyCatalog.byName(fish).map(TrophyCatalog.Fish::key)
                    .orElseGet(() -> fish.toLowerCase(Locale.ROOT).replace(' ', '_')) + "." + tier.toLowerCase(Locale.ROOT);
            boolean first = trophies.total(key) == 0;
            int count = trophyCount(m);
            trophies.add(key, count);
            trophies.add("total", count);
            last.trophy = fish + " " + tier;
            trophyLast.set(last.trophy);
            caught.run();
            triggers.fire(Id.of("fishing.trophy"), Map.of("fish", fish, "tier", tier, "first", first));
            if (settings.get(TROPHY_ALERTS) && (first || tier.equals("DIAMOND")
                    || tier.equals("GOLD") && settings.get(GOLD_ALERTS))) {
                alerts.notice("minecraft:tropical_fish", (first ? "New: " : "") + fish + " " + tier, 3);
                alerts.sound(tier.equals("DIAMOND") ? Alerts.Sound.RARE : Alerts.Sound.LEVEL_UP);
            }
            publish.run();
        }));
        context.own(values.observe(SkyblockValues.BOBBER_TENTHS, tenths -> {
            loot.bobber(tenths.isPresent());
        }));
        context.own(creatures.onReset(publish));
        context.scheduler().every(100, publish);
        publish.run();

        context.own(context.service(Hud.class).add(HudWidget.builder("fishing.tracker")
                .name("hud.fishing.tracker")
                .placement(new Placement(new Placement.Target.Widget(Id.of("combat.slayer")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 4, 1f))
                .content(FishingTracker::content)
                .activity(ACTIVE, CAUGHT_SESSION, SINCE_RARE, TROPHY_TOTAL, PROFIT, BiteAlert.REACTION)
                .preview(PROFIT, 230000L)
                .preview(PROFIT_PER_HOUR, 460000L)
                .preview(NET, 192000L)
                .preview(NET_PER_HOUR, 384000L)
                .preview(BAIT_USED, 60L)
                .preview(BAIT_COST, 38000L)
                .preview(COSTS, 38000L)
                .preview(COSTS_PER_HOUR, 76000L)
                .preview(TOP, "Coins 130k · Ink 60k · Sponge 40k")
                .preview(ACTIVE, true)
                .preview(FishingBait.TYPE, "Fish Bait")
                .preview(FishingBait.LEFT, 212L)
                .preview(FishingBait.MINUTES, 14.0)
                .preview(SkyblockValues.BOBBER_TENTHS, 123L)
                .preview(BiteAlert.REACTION, 312L)
                .preview(BiteAlert.REACTION_AVG, 340L)
                .preview(BiteAlert.MISSED, 0L)
                .preview(CAUGHT_SESSION, 148L)
                .preview(CAUGHT_PER_HOUR, 412L)
                .preview(SINCE_RARE, 37L)
                .preview(LAST_RARE, "Thunder")
                .preview(TROPHY_TOTAL, 132L)
                .preview(TROPHY_LAST, "Moldfin SILVER")
                .build()));
    }

    /** {@code   12.3s} while the bobber is out, {@code   !!!} on a bite, else nothing. */
    static String bobber(ValueReader values) {
        if (values.get(SkyblockValues.BITE).orElse(false)) {
            return "  !!!";
        }
        return values.get(SkyblockValues.BOBBER_TENTHS).map(t -> "  " + t / 10 + "." + t % 10 + "s").orElse("");
    }

    /** Bait in its own row, and all costs together once there is more than bait in them. */
    private static void costs(ValueReader values, List<Element> rows) {
        long spent = values.get(COSTS).orElse(0L);
        long bait = values.get(BAIT_COST).orElse(0L);
        long used = values.get(BAIT_USED).orElse(0L);
        boolean partial = values.get(COSTS_UNPRICED).orElse(0L) > 0;
        long hourly = values.get(COSTS_PER_HOUR).orElse(0L);
        String rate = Ui.perHour(hourly, FishingProfit.compact(hourly));
        boolean onlyBait = used > 0 && spent == bait;
        if (used > 0) {
            rows.add(Ui.row("Bait used", used + " \u00B7 " + FishingProfit.amount(bait, partial) + (onlyBait ? rate : "")));
        }
        if (!onlyBait && (spent > 0 || partial)) {
            rows.add(Ui.row("Costs", FishingProfit.amount(spent, partial) + rate));
        }
    }

    static Element content(ValueReader values) {
        if (!values.get(ACTIVE).orElse(false)) {
            return Element.EMPTY;
        }
        // Keep bait visible in the compact card.
        List<Element> rows = new ArrayList<>();
        values.get(FishingBait.LEFT).ifPresent(count -> {
            String label = count == 0 ? "No Bait" : values.get(FishingBait.TYPE).orElse("") + " " + count
                    + values.get(FishingBait.MINUTES).map(m -> " · " + (long) Math.ceil(m) + "m left").orElse("");
            rows.add(Ui.row("Bait", label, values.get(FishingBait.LOW).orElse(false) ? Tone.WARNING : Tone.NEUTRAL));
        });
        values.get(TOP).ifPresent(t -> {
            long hourly = values.get(NET_PER_HOUR).or(() -> values.get(PROFIT_PER_HOUR)).orElse(0L);
            rows.add(Ui.row("Profit", FishingProfit.amount(values.get(NET).or(() -> values.get(PROFIT)).orElse(0L),
                    values.get(UNPRICED).orElse(0L) > 0 || values.get(COSTS_UNPRICED).orElse(0L) > 0)
                    + Ui.perHour(hourly, FishingProfit.compact(hourly))));
            rows.add(Ui.row("Top earners", t));
        });
        costs(values, rows);
        values.get(BAIT_LOSS).ifPresent(bait -> rows.add(Ui.row("Bait at a loss", bait, Tone.WARNING)));
        long catches = values.get(CAUGHT_PER_HOUR).orElse(0L);
        rows.add(Ui.row("Catches", Span.of(Long.toString(values.get(CAUGHT_SESSION).orElse(0L)), ThemeTokens.TEXT),
                Span.of(Ui.perHour(catches, Long.toString(catches)), ThemeTokens.HUD_LABEL),
                Span.of(values.get(SkyblockValues.BITE).orElse(false) ? "  !!!" : "", ThemeTokens.TEXT)));
        if (values.get(BiteAlert.SHOW_STATS).orElse(true)) {
            values.get(BiteAlert.REACTION).ifPresent(ms -> {
                long missed = values.get(BiteAlert.MISSED).orElse(0L);
                String average = values.get(BiteAlert.REACTION_AVG).map(avg -> " · avg " + avg + "ms").orElse("");
                rows.add(Ui.row("Reaction", ms + "ms" + average + (missed > 0 ? " · " + missed + " missed" : ""),
                        missed > 0 ? Tone.WARNING : Tone.NEUTRAL));
            });
        }
        rows.add(Ui.row("Since last rare", values.get(SINCE_RARE).orElse(0L) + " catches"));
        values.get(LAST_RARE).ifPresent(r -> rows.add(Ui.row("Last rare", r)));
        values.get(TROPHY_LAST).ifPresent(t -> rows.add(Ui.row("Trophy Fish", values.get(TROPHY_TOTAL).orElse(0L)
                + " \u00B7 last " + VolcanoCard.tierWords(t))));
        return Ui.card(Element.EMPTY, rows);
    }
}
