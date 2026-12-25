package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.features.garden.FarmWeightInputs.Reading;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightInputs.State.KNOWN;
import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightMath.round;

@RegisterFeature(id = "garden.weight")
public final class FarmWeight implements Feature {
    private static final String ID = "garden.weight";
    public static final Setting<Boolean> CARD = Setting.toggle(ID + ".card", true);
    public static final Setting<Boolean> PESTS = Setting.toggle(ID + ".pests", true);
    public static final Setting<String> COLLECTIONS = Setting.choice(ID + ".collections", "own", "own", "profile");
    public static final Setting<Long> STEP = Setting.wholeNumber(ID + ".milestone_step", 100, 0, 1000);
    public static final Setting<Long> DAYS = Setting.wholeNumber(ID + ".history_days", 30, 7, 90);
    public static final Setting<String> ISLANDS = Setting.text(ID + ".islands", "garden");
    public static final Setting<String> COSTS = Setting.text(ID + ".costs", "");

    private final Map<String, ValuePublisher<Double>> numbers = new HashMap<>();
    private ValuePublisher<String> top;
    private ValuePublisher<String> missing;
    private ValuePublisher<Boolean> complete;
    private ValuePublisher<FarmWeightCard> card;
    private Tracker tracker;
    private Values values;
    private Party party;
    private InstantSource clock;
    private Triggers triggers;
    private Settings settings;
    private String profile;
    private String tool;
    private long counter;
    private FarmWeightReaders.Visit visit;
    private FarmWeightInputs inputs;
    private FarmWeightHistory history;
    private LocalDate shownDay;
    private FarmWeightTable table;
    private FarmWeightMath last;
    private String error;
    private Set<String> islands;
    /** What {@link #last} was worked out from. */
    private FarmWeightInputs scored;
    private long corrections;
    private String farmed;
    private List<String> hints;
    private String hint;

    @Override public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        party = context.service(Party.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("garden_weight"));
        context.own(tracker.onReset(() -> refresh(Change.NONE)));
        for (String suffix : List.of("", "_crops", "_bonus", "_session", "_today", "_per_hour")) {
            numbers.put(suffix, context.own(values.publish(ValueKey.of(ID + suffix, Double.class))));
        }
        top = context.own(values.publish(ValueKey.of(ID + "_top_crop", String.class)));
        missing = context.own(values.publish(ValueKey.of(ID + "_missing", String.class)));
        complete = context.own(values.publish(ValueKey.of(ID + "_complete", Boolean.class)));
        card = context.own(values.publish(FarmWeightCard.KEY));
        context.own(context.service(Hud.class).add(FarmWeightCard.widget()));
        configure();
        load(values.get(SkyblockValues.PROFILE_ID).orElse(""));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> load(id.orElse(""))));
        context.own(values.observe(SkyblockValues.ISLAND, island -> {
            tool = null;
            visit = null;
            refresh(Change.NONE);
        }));
        for (String medal : FarmWeightTable.MEDALS) {
            context.own(values.observe(won(medal), amount -> {
                if (current() && medals()) changed(Change.CORRECTION);
            }));
        }
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::held));
        held(values.get(SkyblockValues.HELD_ITEM));
        context.on(MenuChanged.class, this::menu);
        context.on(SkillXpGained.class, event -> {
            int level = FarmWeightReaders.level(event);
            if (level < 0 || inputs.get("farming_level").present() && inputs.get("farming_level").value() == level) return;
            boolean known = inputs.get("farming_level").present();
            inputs.put("farming_level", new Reading(level, KNOWN, clock.millis(), 0));
            changed(known ? Change.GAIN : Change.CORRECTION);
        });
        for (var setting : List.of(CARD, PESTS, COLLECTIONS, STEP, DAYS, ISLANDS, COSTS)) {
            context.own(settings.onChange(setting, ignored -> {
                configure();
                refresh(Change.NONE);
            }));
        }
        context.own(() -> {
            if (current() && !profile.isEmpty()) history.save();
        });
        // Whoever stops farming before midnight has gained nothing today.
        context.scheduler().every(1200, () -> {
            if (shownDay != null && !today().equals(shownDay)) refresh(Change.NONE);
        });
    }

    private void configure() {
        islands = Arrays.stream(settings.get(ISLANDS).split(",")).map(String::strip).collect(Collectors.toSet());
        try {
            table = FarmWeightTable.DEFAULT.override(settings.get(COSTS));
            error = "";
        } catch (IllegalArgumentException ex) {
            table = FarmWeightTable.DEFAULT;
            error = ex.getMessage() + ". Using the built-in numbers";
        }
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZoneId.systemDefault());
    }

    private boolean current() {
        return profile.equals(values.get(SkyblockValues.PROFILE_ID).orElse(""));
    }

    private void load(String id) {
        var early = "".equals(profile) ? inputs : null;
        profile = id;
        tool = null;
        visit = null;
        last = null;
        history = new FarmWeightHistory(tracker);
        inputs = id.isEmpty() ? new FarmWeightInputs() : FarmWeightInputs.decode(tracker.label("inputs").orElse(""));
        refresh(Change.NONE);
        if (early != null) inputs.merge(early);
        if ((medals() || early != null) && !id.isEmpty()) changed(Change.CORRECTION);
    }

    private static ValueKey<Long> won(String medal) {
        return ValueKey.of("garden.contest_won_" + medal, Long.class);
    }

    private boolean medals() {
        boolean changed = false;
        for (String medal : FarmWeightTable.MEDALS) {
            String key = "medals_" + medal;
            var count = values.get(won(medal));
            if (count.isEmpty()) {
                if (inputs.get(key).present()) changed |= inputs.put(key,
                        new Reading(0, FarmWeightInputs.State.MISSING, clock.millis(), 0));
            } else if (!inputs.get(key).present() || inputs.get(key).amount() != count.get()) {
                changed |= inputs.put(key, new Reading(count.get(), KNOWN, clock.millis(), 0));
            }
        }
        return changed;
    }

    private void menu(MenuChanged event) {
        if (visit != null && event.menu().filter(m -> m.type().equals("crafted_minions")).isEmpty()) visit = null;
        if (!event.contentsArrived()) return;
        var menu = event.menu().orElseThrow();
        String player = switch (menu.type()) {
            case "collection", "collection_category" -> party.localName().orElse("");
            default -> "";
        };
        var rows = FarmWeightReaders.menu(menu, player, clock.millis());
        if (menu.type().equals("crafted_minions")) {
            if (visit == null) visit = new FarmWeightReaders.Visit();
            rows = visit.accept(menu, rows, clock.millis());
        }
        boolean update = false;
        for (var row : rows.entrySet()) {
            var reading = row.getValue();
            if (row.getKey().startsWith("minion.") && inputs.get(row.getKey()).state() == KNOWN)
                reading = new Reading(reading.amount(), KNOWN, reading.seenAt(), 0);
            update |= inputs.put(row.getKey(), reading);
        }
        if (update) changed(Change.CORRECTION);
    }

    private void held(Optional<SkyblockItem> held) {
        var crop = held.map(item -> FarmingRate.TOOLS.get(item.id())).or(() -> held.flatMap(FarmingRate::crop));
        if (crop.isEmpty()) {
            tool = null;
            return;
        }
        var item = held.orElseThrow();
        String id = crop.get().itemId();
        if (id.equals("RED_MUSHROOM")) id = "MUSHROOM_COLLECTION";
        if (id.equals("DOUBLE_PLANT")) {
            int hour = SkyblockCalendar.at(clock.instant()).hour();
            if (hour >= 18 || hour < 6) id = "MOONFLOWER";
        }
        String key = item.number("farmed_cultivating").isPresent() ? "farmed_cultivating" : "mined_crops";
        var number = item.number(key);
        if (number.isEmpty()) {
            tool = null;
            return;
        }
        String identity = item.uuid().orElse(item.id()) + ":" + key + ":" + id;
        long next = number.get().longValue();
        long delta = identity.equals(tool) ? next - counter : 0;
        tool = identity;
        counter = next;
        if (delta <= 0) return;
        inputs.gain(id, delta);
        farmed = id;
        changed(Change.LIVE);
    }

    /** Why the weight moved. A menu reading corrects the score: the difference was not farmed now. */
    private enum Change { NONE, CORRECTION, GAIN, LIVE }

    private void changed(Change change) {
        if (!profile.isEmpty() && current()) tracker.setLabel("inputs", inputs.encode());
        refresh(change);
    }

    private void refresh(Change change) {
        boolean whole = settings.get(COLLECTIONS).equals("profile");
        var before = last;
        // Nothing but the farmed crop's count moved since the last score: keep the rest of it.
        var score = change == Change.LIVE && before != null && scored == inputs && corrections == inputs.corrections()
                ? before.gained(farmed, inputs, table, whole, settings.get(PESTS))
                : FarmWeightMath.score(inputs, table, whole, settings.get(PESTS));
        last = score;
        scored = inputs;
        corrections = inputs.corrections();
        boolean ready = !score.weights().isEmpty();
        boolean any = ready || score.bonusSeen();
        publish("", any, score.total());
        publish("_crops", ready, score.crops());
        publish("_bonus", score.bonusSeen(), score.bonus());
        if (ready) {
            String id = Collections.max(score.weights().entrySet(), Map.Entry.comparingByValue()).getKey();
            top.set(table.crops().get(id));
        } else top.clear();
        if (any && !score.missing().isEmpty()) {
            if (hints != score.missing()) {
                hints = score.missing();
                hint = String.join(", ", hints);
            }
            missing.set(hint);
        }
        else missing.clear();
        if (score.complete()) complete.set(true);
        else complete.clear();
        var gains = new FarmWeightHistory.Gains(0, 0, 0);
        if (ready && !profile.isEmpty() && current()) {
            boolean active = before != null && !before.weights().isEmpty();
            var delta = active ? score.total().subtract(before.total()) : BigDecimal.ZERO;
            if (change == Change.CORRECTION) history.correct(delta);
            var measured = history.update(shownDay = today(), clock.millis(),
                    score.total(), settings.get(DAYS).intValue(),
                    change == Change.LIVE ? delta.doubleValue() : 0);
            gains = new FarmWeightHistory.Gains(positive("_session", measured.session()),
                    positive("_today", measured.today()), positive("_per_hour", measured.hourly()));
            milestones(score, active ? change : Change.NONE);
        } else {
            for (String key : List.of("_session", "_today", "_per_hour")) numbers.get(key).clear();
        }
        String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        if (ready && settings.get(CARD) && islands.contains(island)) {
            card.set(FarmWeightCard.build(score, gains, history.recent(), clock.millis(), error));
        } else card.clear();
    }

    private void publish(String key, boolean known, BigDecimal amount) {
        if (known) numbers.get(key).set(round(amount).doubleValue());
        else numbers.get(key).clear();
    }

    private double positive(String key, double value) {
        double shown = round(BigDecimal.valueOf(value)).doubleValue();
        if (shown > 0) numbers.get(key).set(shown);
        else numbers.get(key).clear();
        return Math.max(0, shown);
    }

    private void milestones(FarmWeightMath score, Change change) {
        long step = settings.get(STEP);
        double weight = round(score.total()).doubleValue();
        if (step > 0) {
            long reached = score.total().longValue() / step * step;
            String known = tracker.label("milestone").orElse("0");
            if (!known.equals(Long.toString(reached)) && reached > GardenTab.number(known).orElse(0)) {
                tracker.setLabel("milestone", Long.toString(reached));
                if (change == Change.GAIN || change == Change.LIVE)
                    triggers.fire(Id.of(ID + "_milestone"), Map.of("weight", weight, "step", reached));
            }
        }
        if (score.complete() && tracker.label("complete").isEmpty()) {
            tracker.setLabel("complete", "true");
            if (change != Change.NONE) triggers.fire(Id.of(ID + "_complete"), Map.of("weight", weight));
        }
    }
}
