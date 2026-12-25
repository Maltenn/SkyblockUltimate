package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.mining.WeightInputs.Reading;
import io.github.maltenn.skyblockultimate.features.mining.WeightInputs.State;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RegisterFeature(id = "mining.weight")
public final class MiningWeight implements Feature {
    private static final String ID = "mining.weight";
    /** The one Bestiary family of both worms, with one kill count. */
    private static final String SHARED = "Stoneworm";
    public static final Setting<Boolean> CARD = Setting.toggle(ID + ".card", true);
    public static final Setting<Boolean> MISC = Setting.toggle(ID + ".misc", true);
    public static final Setting<String> COLLECTIONS = Setting.choice(ID + ".collections", "own", "own", "profile");
    public static final Setting<Long> STEP = Setting.wholeNumber(ID + ".milestone_step", 10, 0, 100);
    public static final Setting<Long> DAYS = Setting.wholeNumber(ID + ".history_days", 30, 7, 90);
    public static final Setting<String> ISLANDS = Setting.text(ID + ".islands",
            "gold_mine,deep_caverns,dwarven_mines,crystal_hollows,glacite_mineshafts");
    public static final Setting<String> NAMES = Setting.text(ID + ".bestiary_names", SHARED);
    public static final Setting<String> COSTS = Setting.text(ID + ".costs", "");

    private static final ValueKey<String> FAMILY = ValueKey.of("bestiary.family", String.class);
    private static final ValueKey<Long> KILLS = ValueKey.of("bestiary.kills", Long.class);
    private final Map<String, ValuePublisher<Double>> outputs = new HashMap<>();
    private final Set<String> balances = new HashSet<>();
    private final Map<String, Long> counters = new HashMap<>();
    private ValuePublisher<WeightCard> card;
    private ValuePublisher<Boolean> complete;
    private ValuePublisher<String> missing;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private InstantSource clock;
    private Triggers triggers;
    private Party party;
    private WeightInputs inputs;
    private WeightHistory history;
    private LocalDate shownDay;
    private WeightCosts costs;
    private String error;
    private final Set<String> islands = new HashSet<>();
    private String profile;
    private WeightMath last;

    @Override
    public void activate(FeatureContext context) {
        HotmReading.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        party = context.service(Party.class);
        tracker = context.service(Trackers.class).tracker(Id.of("mining_weight"));
        context.own(tracker.onReset(() -> refresh(Change.NONE)));
        for (String key : List.of("", "experience", "collection", "powder", "misc", "session", "today", "per_hour")) {
            String name = key.isEmpty() ? ID : ID + "_" + key;
            outputs.put(key, context.own(values.publish(ValueKey.of(name, Double.class))));
        }
        card = context.own(values.publish(WeightCard.KEY));
        complete = context.own(values.publish(ValueKey.of(ID + "_complete", Boolean.class)));
        missing = context.own(values.publish(ValueKey.of(ID + "_missing", String.class)));
        context.own(context.service(Hud.class).add(WeightCard.widget()));
        configure();
        load(values.get(SkyblockValues.PROFILE_ID).orElse(""));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> load(id.orElse(""))));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            balances.clear();
            refresh(Change.NONE);
        }));
        context.own(values.observe(Hotm.TIER, ignored -> refresh(Change.NONE)));
        for (var type : Powder.Type.values()) {
            var spent = ValueKey.of("mining.hotm_spent_" + type.counter(), Long.class);
            values.get(type.amount()).ifPresent(n -> powder(type, true, n));
            context.own(values.observe(type.amount(), value -> value.ifPresent(n -> powder(type, true, n))));
            context.own(values.observe(spent, value -> value.ifPresent(n -> powder(type, false, n))));
        }
        context.own(triggers.listen(Id.of("mining.hotm_reset"), ignored -> {
            inputs.forgetSpent();
            changed(Change.NONE);
        }));
        follow(context, "scatha", Scatha.SCATHAS_SESSION);
        follow(context, "worm", Scatha.WORMS_SESSION);
        follow(context, "nucleus", CrystalNucleus.RUNS);
        context.on(MenuChanged.class, EventPriority.LATE, this::menu);
        context.on(SkillXpGained.class, event -> {
            if (!event.skill().equals("Mining")) return;
            var level = inputs.get("level");
            WeightReaders.xp(event, level.present() ? (int) level.amount() : -1, clock.millis()).ifPresent(xp -> {
                var old = inputs.get("xp");
                if (xp.amount() == old.amount() && old.state() == xp.state()) return;
                inputs.put("xp", xp);
                if (!old.present()) {
                    changed(Change.CORRECTION);
                    return;
                }
                // This comes with every block, so only the one reading is written. The later one counts in load.
                if (attached()) tracker.setLabel("xp", inputs.encode("xp"));
                refresh(Change.LIVE);
            });
        });
        for (var setting : List.of(CARD, MISC, COLLECTIONS, STEP, DAYS, ISLANDS, COSTS)) {
            context.own(settings.onChange(setting, ignored -> {
                configure();
                refresh(Change.NONE);
            }));
        }
        context.own(() -> {
            if (attached()) history.save(clock.millis());
        });
        // Whoever stops mining before midnight has gained nothing today.
        context.scheduler().every(1200, () -> {
            if (shownDay != null && !today().equals(shownDay)) refresh(Change.NONE);
        });
    }

    private void configure() {
        islands.clear();
        for (String name : settings.get(ISLANDS).split(",")) islands.add(name.strip());
        try {
            costs = WeightCosts.DEFAULT.override(settings.get(COSTS));
            error = "";
        } catch (IllegalArgumentException e) {
            costs = WeightCosts.DEFAULT;
            error = e.getMessage() + " · using defaults";
        }
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZoneId.systemDefault());
    }

    private boolean attached() {
        return !profile.isEmpty() && values.get(SkyblockValues.PROFILE_ID).orElse("").equals(profile);
    }

    private void load(String id) {
        WeightInputs pending = "".equals(profile) ? inputs : null;
        profile = id;
        balances.clear();
        counters.clear();
        values.get(Scatha.SCATHAS_SESSION).ifPresent(n -> counters.put("scatha", n));
        values.get(Scatha.WORMS_SESSION).ifPresent(n -> counters.put("worm", n));
        values.get(CrystalNucleus.RUNS).ifPresent(n -> counters.put("nucleus", n));
        last = null;
        history = new WeightHistory(tracker);
        inputs = attached() ? WeightInputs.decode(tracker.label("inputs").orElse("") + ";"
                + tracker.label("xp").orElse("")) : new WeightInputs();
        if (attached()) {
            if (pending != null) inputs.merge(pending);
            for (var type : Powder.Type.values()) {
                var spent = ValueKey.of("mining.hotm_spent_" + type.counter(), Long.class);
                values.get(spent).filter(n -> !inputs.get("spent_" + type.counter()).present()
                        || inputs.get("spent_" + type.counter()).amount() != n)
                        .ifPresent(n -> inputs.powder(type.counter(), false, n, clock.millis()));
            }
            if (!inputs.get("nucleus").present() && tracker.total("nucleus") > 0) inputs.put("nucleus",
                    new Reading((long) tracker.total("nucleus"), State.APPROX, clock.millis()));
            if (pending != null) tracker.setLabel("inputs", inputs.encode());
        }
        refresh(Change.NONE);
    }

    private void powder(Powder.Type type, boolean held, long amount) {
        if (!values.get(SkyblockValues.PROFILE_ID).orElse("").equals(profile)) return;
        String id = type.counter();
        boolean first = held && balances.add(id);
        boolean known = inputs.get(id).present();
        inputs.powder(id, held, amount, clock.millis());
        changed(!known ? first ? Change.QUIET : Change.CORRECTION
                : first ? Change.NONE : held ? Change.LIVE : Change.GAIN);
    }

    private void follow(FeatureContext context, String id, ValueKey<Long> key) {
        context.own(values.observe(key, value -> value.ifPresent(n -> {
            Long previous = counters.put(id, n);
            if (!attached() || previous == null || n <= previous) return;
            long delta = n - previous;
            if (id.equals("nucleus")) {
                tracker.add(id, delta);
                inputs.put(id, new Reading((long) tracker.total(id), State.APPROX, clock.millis()));
            } else {
                var known = inputs.get(id);
                if (!known.present()) return;
                inputs.put(id, new Reading(known.amount() + delta, State.APPROX, clock.millis()));
            }
            changed(Change.GAIN);
        })));
    }

    private void menu(MenuChanged event) {
        if (!event.contentsArrived()) return;
        var menu = event.menu().orElseThrow();
        switch (menu.type()) {
            case "bestiary" -> {
                String family = values.get(FAMILY).orElse("");
                String[] names = settings.get(NAMES).split(",");
                if (family.isBlank() || values.get(KILLS).isEmpty()) return;
                long kills = values.get(KILLS).orElseThrow();
                boolean two = names.length == 2;
                if (family.equalsIgnoreCase("Scatha") || two && family.equalsIgnoreCase(names[0].strip())) {
                    inputs.put("scatha", new Reading(kills, State.KNOWN, clock.millis()));
                } else if (family.equalsIgnoreCase("Worm") || two && family.equalsIgnoreCase(names[1].strip())) {
                    inputs.put("worm", new Reading(kills, State.KNOWN, clock.millis()));
                } else if (family.equalsIgnoreCase(SHARED) || !two && family.equalsIgnoreCase(names[0].strip())) {
                    // One worm in five is a Scatha, unless this player is known to have met more.
                    long scathas = Math.min(kills, Math.max(kills / 5, inputs.get("scatha").amount()));
                    inputs.put("scatha", new Reading(scathas, State.APPROX, clock.millis()));
                    inputs.put("worm", new Reading(kills - scathas, State.APPROX, clock.millis()));
                } else return;
            }
            case "your_skills", "collection_category", "collection" -> {
                var updates = WeightReaders.menu(menu, party.localName().orElse(""), clock.millis());
                if (updates.isEmpty()) return;
                updates.forEach(inputs::put);
            }
            default -> { return; }
        }
        changed(Change.CORRECTION);
    }

    /**
     * Why the weight moved. A menu or a first reading corrects the score: the difference was not
     * mined now. QUIET is the same without the "complete" trigger, for the first powder of a visit.
     */
    private enum Change { NONE, QUIET, CORRECTION, GAIN, LIVE }

    private void changed(Change change) {
        if (attached()) tracker.setLabel("inputs", inputs.encode());
        refresh(change);
    }

    private void refresh(Change change) {
        boolean coop = settings.get(COLLECTIONS).equals("profile");
        boolean misc = settings.get(MISC);
        var score = WeightMath.score(inputs, costs, misc, coop);
        var before = last;
        last = score;
        if (score.groups().isEmpty()) {
            outputs.values().forEach(ValuePublisher::clear);
            card.clear();
            complete.clear();
            missing.clear();
            return;
        }
        for (String group : List.of("experience", "collection", "powder", "misc")) {
            if (score.groups().containsKey(group)) outputs.get(group).set(score.groups().get(group) / 100.0);
            else outputs.get(group).clear();
        }
        if (score.missing().isEmpty()) missing.clear();
        else missing.set(String.join(", ", score.missing()));
        if (score.complete()) complete.set(true);
        else complete.clear();
        double weight = score.total() / 100.0;
        outputs.get("").set(weight);
        var gains = new WeightHistory.Gains(0, 0, 0);
        if (score.ready() && attached()) {
            boolean active = before != null && before.ready();
            long delta = active ? score.total() - before.total() : 0;
            if (change == Change.QUIET || change == Change.CORRECTION) history.correct(delta);
            gains = history.update(shownDay = today(), clock.millis(),
                    score.total(), settings.get(DAYS).intValue(),
                    change == Change.LIVE ? delta : 0);
            milestones(score, active ? change : Change.NONE, weight);
        }
        positive("session", gains.session() / 100.0);
        positive("today", gains.today() / 100.0);
        positive("per_hour", gains.hourly());
        String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        if (settings.get(CARD) && score.ready() && islands.contains(island)) {
            card.set(WeightCard.build(gains, new WeightCard.Details(score, inputs, inputs.version(), costs, coop, misc,
                    clock.millis(), values.get(Hotm.TIER).map(Object::toString).orElse(""), history, error)));
        } else card.clear();
    }

    private void positive(String name, double amount) {
        if (amount > 0) outputs.get(name).set(amount);
        else outputs.get(name).clear();
    }

    private void milestones(WeightMath score, Change change, double weight) {
        long step = settings.get(STEP);
        if (step > 0) {
            long reached = score.total() / (100 * step) * step;
            long prior = MiningTab.number(tracker.label("milestone").orElse("0")).orElse(0);
            if (reached > prior) {
                tracker.setLabel("milestone", Long.toString(reached));
                if (change == Change.GAIN || change == Change.LIVE)
                    triggers.fire(Id.of(ID + "_milestone"), Map.of("weight", weight, "step", reached));
            }
        }
        if (score.complete() && tracker.label("complete").isEmpty()) {
            tracker.setLabel("complete", "true");
            if (change.compareTo(Change.QUIET) > 0) triggers.fire(Id.of(ID + "_complete"), Map.of("weight", weight));
        }
    }
}
