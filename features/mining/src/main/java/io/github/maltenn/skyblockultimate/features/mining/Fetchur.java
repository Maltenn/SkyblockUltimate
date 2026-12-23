package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.mining.FetchurBook.Request;
import io.github.maltenn.skyblockultimate.features.mining.FetchurDay.Source;
import java.time.InstantSource;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The older mod's date order is only a seed. Fetchur's riddle is authoritative and teaches
 * this profile the live rotation after one known riddle per day of the month.
 */
@RegisterFeature(id = "mining.fetchur")
public final class Fetchur implements Feature {
    private static final String ID = "mining.fetchur";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> CHAT = Setting.toggle(ID + ".chat", true);
    public static final Setting<Boolean> REMIND = Setting.toggle(ID + ".remind", true);
    public static final Setting<Boolean> PREDICT = Setting.toggle(ID + ".predict", true);

    public static final ValueKey<String> ITEM = ValueKey.of(ID + "_item", String.class);
    public static final ValueKey<String> KEY = ValueKey.of(ID + "_key", String.class);
    public static final ValueKey<Long> AMOUNT = ValueKey.of(ID + "_amount", Long.class);
    public static final ValueKey<Long> HAVE = ValueKey.of(ID + "_have", Long.class);
    public static final ValueKey<Long> MISSING = ValueKey.of(ID + "_missing", Long.class);
    public static final ValueKey<Double> COST = ValueKey.of(ID + "_cost", Double.class);
    public static final ValueKey<String> SOURCE = ValueKey.of(ID + "_source", String.class);
    public static final ValueKey<Boolean> DONE = ValueKey.of(ID + "_done", Boolean.class);
    public static final ValueKey<String> RIDDLE = ValueKey.of(ID + "_riddle", String.class);
    public static final ValueKey<Long> RESET_SECONDS = ValueKey.of(ID + "_reset_seconds", Long.class);
    public static final ValueKey<String> REWARD = ValueKey.of(ID + "_reward", String.class);
    public static final ValueKey<Boolean> SHOW = ValueKey.of(ID + "_show", Boolean.class);

    private ValuePublisher<String> item;
    private ValuePublisher<String> key;
    private ValuePublisher<Long> amount;
    private ValuePublisher<Long> have;
    private ValuePublisher<Long> missing;
    private ValuePublisher<Double> cost;
    private ValuePublisher<String> source;
    private ValuePublisher<Boolean> done;
    private ValuePublisher<String> riddle;
    private ValuePublisher<Long> resetSeconds;
    private ValuePublisher<String> reward;
    private ValuePublisher<Boolean> show;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private Prices prices;
    private Map<Integer, String> learned;
    private FetchurDay day;
    private Request request;
    private InventorySnapshot inventory;
    private long carried;
    private double estimate;
    private boolean pendingReminder;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        prices = context.service(Prices.class);
        item = context.own(values.publish(ITEM));
        key = context.own(values.publish(KEY));
        amount = context.own(values.publish(AMOUNT));
        have = context.own(values.publish(HAVE));
        missing = context.own(values.publish(MISSING));
        cost = context.own(values.publish(COST));
        source = context.own(values.publish(SOURCE));
        done = context.own(values.publish(DONE));
        riddle = context.own(values.publish(RIDDLE));
        resetSeconds = context.own(values.publish(RESET_SECONDS));
        reward = context.own(values.publish(REWARD));
        show = context.own(values.publish(SHOW));

        reload();
        context.on(ProfileChanged.class, ignored -> reload());
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reload()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            tick();
            pendingReminder = inMines() && visible() && settings.get(REMIND);
            publish();
            remind();
        }));
        for (var setting : List.of(HUD, CHAT, REMIND, PREDICT)) {
            context.own(settings.onChange(setting, ignored -> {
                if (!settings.get(REMIND) || !visible()) pendingReminder = false;
                publish();
            }));
        }
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), FetchurPatterns.RIDDLE, match -> asked(match.group("riddle"))));
        context.own(chat.on(context.featureId(), FetchurPatterns.THANKS, ignored -> finish()));
        context.own(chat.on(context.featureId(), FetchurPatterns.TOMORROW, ignored -> finish()));
        context.on(InventorySnapshot.class, snapshot -> {
            inventory = snapshot;
            if (!rollover(FetchurDay.etDate(clock.instant()))) {
                count();
                publish();
            }
            remind();
        });
        context.scheduler().every(20, this::tick);
    }

    private boolean inMines() {
        return values.get(SkyblockValues.ISLAND).filter(MiningTab.DWARVEN_MINES::equals).isPresent();
    }

    /** A forecast is only useful to somebody Fetchur has asked before. */
    private boolean met() {
        return day.source() == Source.ASKED || !learned.isEmpty() || tracker.label("met").isPresent();
    }

    private boolean visible() {
        return day.source() == Source.ASKED || settings.get(PREDICT);
    }

    private void reload() {
        inventory = null;
        learned = FetchurDay.restoreLearned(tracker.label("learned").orElse(""));
        LocalDate today = FetchurDay.etDate(clock.instant());
        var saved = tracker.label("day").flatMap(FetchurDay::restore).filter(d -> d.date().equals(today));
        update(saved.orElseGet(() -> FetchurDay.start(today, learned)));
        pendingReminder = inMines() && visible() && settings.get(REMIND);
        if (saved.isEmpty()) announceRequest();
    }

    private void tick() {
        var now = clock.instant();
        if (!rollover(FetchurDay.etDate(now)) && visible()) {
            resetSeconds.set(FetchurDay.secondsToReset(now));
            if (request != null && inventory != null) price();
        }
    }

    private boolean rollover(LocalDate today) {
        if (today.equals(day.date())) return false;
        pendingReminder = false;
        update(FetchurDay.start(today, learned));
        announceRequest();
        if (visible()) fire("reset", Map.of("item", request.name()));
        return true;
    }

    private void update(FetchurDay next) {
        day = next;
        tracker.setLabel("day", day.save());
        request = FetchurBook.byKey(day.key()).orElse(null);
        count();
        publish();
    }

    private void asked(String raw) {
        if (!inMines()) return;
        tick();
        pendingReminder = false;
        int number = day.date().getDayOfMonth();
        Request predicted = FetchurBook.byKey(learned.getOrDefault(number, ""))
                .orElseGet(() -> FetchurBook.seeded(day.date()));
        String answer = FetchurBook.lookup(raw).map(Request::key).orElse("");
        if (!answer.isEmpty()) {
            learned.put(number, answer);
            tracker.setLabel("learned", FetchurDay.saveLearned(learned));
        }
        update(new FetchurDay(day.date(), answer, raw, Source.ASKED, day.done()));
        if (request == null) {
            fire("unknown", Map.of("riddle", raw));
            if (settings.get(CHAT)) alerts.chat("Fetchur: " + raw + " · needs a data update");
            return;
        }
        if (!predicted.key().equals(answer) && once("mismatch")) {
            fire("mismatch", Map.of("predicted", predicted.name(), "asked", request.name(), "day", (long) number));
        }
        announceRequest();
        if (settings.get(CHAT)) line();
    }

    private void finish() {
        if (!inMines()) return;
        tick();
        if (day.done()) return;
        tracker.setLabel("met", "yes");
        update(new FetchurDay(day.date(), day.key(), day.riddle(), day.source(), true));
        if (visible()) fire("done", Map.of("item", request == null ? "" : request.name()));
    }

    private void announceRequest() {
        if (visible() && request != null) {
            fire("request", Map.of("item", request.name(), "amount", (long) request.amount(),
                    "source", day.source().name().toLowerCase(Locale.ROOT)));
        }
    }

    private boolean once(String event) {
        long stamp = day.date().toEpochDay();
        if (tracker.total(event) == stamp) return false;
        tracker.replace(event, stamp);
        return true;
    }

    private void fire(String event, Map<String, Object> fields) {
        triggers.fire(Id.of(ID + "_" + event), fields);
    }

    private void count() {
        carried = 0;
        if (inventory == null || request == null) return;
        for (var slot : inventory.slots().entrySet()) {
            if (slot.getKey() < 0 || slot.getKey() >= 36) continue;
            var stack = slot.getValue();
            String name = stack.name();
            if (name.indexOf('§') >= 0) name = MiningPatterns.COLOR.compiled().matcher(name).replaceAll("");
            if (request.ids().contains(stack.id()) || request.names().contains(name)) carried += stack.count();
        }
    }

    private void price() {
        double cheapest = Double.POSITIVE_INFINITY;
        for (String id : request.ids()) {
            var buy = prices.bazaarBuy(id);
            if (buy.isEmpty()) buy = prices.lowestBin(id);
            cheapest = Math.min(cheapest, buy.orElse(Double.POSITIVE_INFINITY));
        }
        estimate = Double.isFinite(cheapest) ? cheapest * Math.max(0, request.amount() - carried) : Double.NaN;
        if (inventory != null && Double.isFinite(estimate)) cost.set(estimate);
        else cost.clear();
    }

    private void publish() {
        if (!visible() || request == null) {
            item.clear();
            key.clear();
            amount.clear();
        }
        if (!visible() || request == null || inventory == null) {
            have.clear();
            missing.clear();
            cost.clear();
        }
        if (!visible()) {
            source.clear();
            done.clear();
            riddle.clear();
            resetSeconds.clear();
            reward.clear();
            show.clear();
            return;
        }
        source.set(day.source().name().toLowerCase(Locale.ROOT));
        done.set(day.done());
        if (day.riddle().isEmpty()) riddle.clear();
        else riddle.set(day.riddle());
        resetSeconds.set(FetchurDay.secondsToReset(clock.instant()));
        reward.set(FetchurBook.reward());
        show.set(settings.get(HUD) && inMines() && request != null && !day.done() && met());
        if (request == null) return;
        item.set(request.name());
        key.set(request.key());
        amount.set((long) request.amount());
        price();
        if (inventory == null) return;
        have.set(carried);
        missing.set(Math.max(0L, request.amount() - carried));
        if (!day.done() && carried >= request.amount() && once("ready")) {
            fire("ready", Map.of("item", request.name()));
        }
    }

    private void remind() {
        // On arrival, wait for the initial inventory snapshot before quoting the missing amount.
        if (!pendingReminder || inventory == null) return;
        pendingReminder = false;
        if (inMines() && !day.done() && request != null && met() && once("reminded")) line();
    }

    private void line() {
        String prefix = day.source() == Source.ASKED ? "" : "Today (predicted): ";
        String text = prefix + "Fetchur: " + request.amount() + "× " + request.name();
        if (inventory != null) text += " · you have " + carried;
        long needed = request.amount() - carried;
        if (needed <= 0) text += " · ready";
        else if (!Double.isFinite(estimate)) text += " · no price";
        else if (inventory != null) text += String.format(Locale.US, " · %d more ~%,.0f coins", needed, estimate);
        alerts.chat(text);
    }
}
