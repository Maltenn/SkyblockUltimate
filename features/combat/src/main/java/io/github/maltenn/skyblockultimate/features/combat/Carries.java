package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Counts what the player carries others through. It sends nothing and offers no message to send. The names stand in the
 * profile's tracker file only: no text value, event or setting holds one, so no widget, rule, pack or Discord line can
 * take it along.
 */
@RegisterFeature(id = "combat.carry", enabledByDefault = false)
public final class Carries implements Feature {
    private static final String ID = "combat.carry";
    private static final String BOOK = "book";
    public static final Setting<Boolean> LINES = Setting.toggle(ID + ".lines", true);
    public static final Setting<Boolean> PAYMENTS = Setting.toggle(ID + ".payments", true);
    private static final Setting<Boolean> STREAMER_MODE = Setting.toggle("everyday.streamer_mode.enabled", false);

    static final ValueKey<Long> OPEN = ValueKey.of("carry.open", Long.class);
    static final ValueKey<Long> LEFT = ValueKey.of("carry.left", Long.class);

    /** A boss nobody has seen for this long is over. */
    private static final long BOSS_MS = 30_000;
    /** No customer's next boss dies this soon: a second death is the same boss read twice. */
    private static final long SAME_BOSS_MS = 5_000;
    /** A Packmaster Soul that shows itself again within this time was only in a wolf. */
    private static final long SOUL_MS = 5_000;
    private static final long SAME_RUN_MS = 30_000;
    /** A customer who left the run a moment before its end was still carried. */
    private static final long PRESENT_MS = 120_000;
    private static final long TRADE_MS = 2_000;
    private static final long FIGHT_CARD_MS = 180_000, SHORT_CARD_MS = 20_000;
    private static final int UNDO = 10, CARD_ROWS = 5;

    private record Boss(String customer, CarryType type, long seen) {}

    record Row(String name, String value) {}

    /** Prints without its names, wherever a value is printed. */
    record Display(List<Row> rows) {
        @Override
        public String toString() {
            return rows.size() + " rows";
        }
    }

    static final ValueKey<Display> DISPLAY = ValueKey.of(ID + ".display", Display.class);

    /** The book before each of the last changes, only while the game runs. */
    private static final Kept<Deque<String>> CHANGES = new Kept<>(ArrayDeque::new);

    private final Map<Integer, Boss> bosses = new HashMap<>();
    private final Map<String, Long> counted = new HashMap<>();
    private final Map<String, Long> present = new HashMap<>();
    /** Wolf bosses of tier V that seem dead, by customer. */
    private final Map<String, Long> souls = new HashMap<>();
    /** Null until the profile is known. */
    private CarryBook book;
    private Deque<String> changes = new ArrayDeque<>();
    private long cardUntil, tradeUntil;
    private String partner = "";
    private Subscription need;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Triggers triggers;
    private Alerts alerts;
    private Mobs mobs;
    private Party party;
    private InstantSource clock;
    private ValuePublisher<Long> open, left;
    private ValuePublisher<Display> display;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(Id.of("carries"));
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        mobs = context.service(Mobs.class);
        party = context.service(Party.class);
        clock = context.service(InstantSource.class);
        open = context.own(values.publish(OPEN));
        left = context.own(values.publish(LEFT));
        display = context.own(values.publish(DISPLAY));
        CHANGES.open(context);
        context.own(this::release);
        load();
        // Without an id the tracker may still hold the profile before.
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> forgetPlace()));
        context.on(ServerChanged.class, ignored -> forgetPlace());
        context.on(MobsUpdated.class, this::seen);
        context.on(MobDied.class, this::died);
        context.own(triggers.listen(Id.of("dungeon.boss_defeated"), f -> run(String.valueOf(f.get("floor")))));
        context.own(triggers.listen(Id.of("kuudra.run_done"), f -> run("k" + f.get("tier"))));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), CarryPatterns.TRADED, m -> {
            partner = m.group("partner");
            tradeUntil = clock.millis() + TRADE_MS;
        }));
        context.own(chat.on(context.featureId(), CarryPatterns.GAINED, m -> traded(m.group("coins"), m.group("unit"), 1)));
        context.own(chat.on(context.featureId(), CarryPatterns.GIVEN, m -> traded(m.group("coins"), m.group("unit"), -1)));
        context.own(context.service(ModCommands.class).add(context.featureId(), "carry", new ModCommands.Command() {
            @Override
            public String run(String input) {
                return command(input);
            }

            @Override
            public List<String> suggest(String typed) {
                return book == null ? List.of() : CarryCommand.suggest(book, typed, hidden());
            }
        }));
        context.own(settings.onChange(STREAMER_MODE, ignored -> refresh()));
        context.own(values.observe(DisplayMasks.STREAMER, ignored -> refresh()));
        context.scheduler().every(20, this::second);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("combat.area_bosses", 35).name("hud." + ID)
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 8, 1f))
                .content(Carries::content).activity(DISPLAY)
                .preview(DISPLAY, new Display(List.of(new Row("Steve", "Voidgloom IV 3/5"), new Row("Alex", "F7 1/2"))))
                .build()));
    }

    private void load() {
        cardUntil = 0;
        partner = "";
        bosses.clear();
        counted.clear();
        souls.clear();
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) {
            book = null;
        } else {
            book = CarryBook.decode(tracker.label(BOOK).orElse(""));
            changes = CHANGES.of(values);
        }
        refresh();
    }

    private void forgetPlace() {
        bosses.clear();
        present.clear();
        partner = "";
        watch();
    }

    private void release() {
        if (need != null) need.close();
        need = null;
    }

    private String island() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
    }

    private static boolean instance(String island) {
        return island.equals("dungeon") || island.equals("kuudras_hollow");
    }

    /** Reading mobs costs something, so it runs only while a slayer order is open, where slayer bosses can be. */
    private void watch() {
        String island = island();
        boolean wanted = book != null && book.anyOpen(false) && !island.isEmpty() && !instance(island);
        if (!wanted) release();
        else if (need == null) need = mobs.need();
    }

    /** On a stream, numbers stand in for the names. The switch counts too: its value comes a moment later. */
    private boolean hidden() {
        return settings.get(STREAMER_MODE) || values.get(DisplayMasks.STREAMER).orElse(false);
    }

    private String shown(CarryBook.Customer customer) {
        return hidden() ? "Customer " + (book.customers().indexOf(customer) + 1) : customer.name;
    }

    private void seen(MobsUpdated read) {
        if (need == null) return;
        long now = clock.millis();
        for (var mob : read.mobs()) {
            var customer = mob.boss() && mob.spawnedBy().isPresent() ? book.find(mob.spawnedBy().get()) : null;
            var known = bosses.get(mob.id());
            if (customer == null) {
                // A name tag that blinks away keeps the boss. A wolf the soul has left is only a wolf again.
                if (known != null) {
                    if (known.type().id().equals(CarryType.WOLF_FIVE)) bosses.remove(mob.id());
                    else bosses.put(mob.id(), new Boss(known.customer(), known.type(), now));
                }
                continue;
            }
            var type = known == null ? CarryType.of(mob).orElse(null) : known.type();
            if (type == null) continue;
            bosses.put(mob.id(), new Boss(customer.name, type, now));
            if (type.id().equals(CarryType.WOLF_FIVE)) souls.remove(customer.name);
            var order = customer.order(type);
            if (order != null && order.open()) show(FIGHT_CARD_MS);
        }
        bosses.values().removeIf(b -> now - b.seen() > BOSS_MS);
    }

    private void died(MobDied death) {
        var boss = bosses.remove(death.id());
        if (boss == null || book == null) return;
        if (boss.type().id().equals(CarryType.WOLF_FIVE)) souls.put(boss.customer(), clock.millis());
        else slain(boss.customer(), boss.type());
    }

    private void slain(String customer, CarryType type) {
        long now = clock.millis();
        Long last = counted.put(CarryBook.key(customer) + " " + type.id(), now);
        if (last == null || now - last >= SAME_BOSS_MS) count(customer, type, FIGHT_CARD_MS);
    }

    /** A won run counts for every customer who was in it. */
    private void run(String typed) {
        if (book == null || !book.anyOpen(true)) return;
        CarryType type;
        try {
            type = CarryType.parse(typed);
        } catch (IllegalArgumentException other) {
            return; // The entrance floor is no carry.
        }
        long now = clock.millis();
        Long last = counted.put(type.id(), now);
        if (last != null && now - last < SAME_RUN_MS) return;
        look(now);
        for (var customer : List.copyOf(book.customers())) {
            Long seen = present.get(customer.name);
            if (seen != null && now - seen <= PRESENT_MS) count(customer.name, type, SHORT_CARD_MS);
        }
    }

    private void look(long now) {
        for (var customer : book.customers()) {
            if (party.uuid(customer.name).isPresent()) present.put(customer.name, now);
        }
    }

    private void count(String name, CarryType type, long card) {
        String before = book.encode();
        var order = book.count(name, type);
        if (order == null) return;
        save(before);
        show(card);
        var customer = book.find(name);
        triggers.fire(Id.of("carry.counted"),
                Map.of("type", type.name(), "done", (long) order.done, "wanted", (long) order.wanted));
        if (order.open()) {
            if (settings.get(LINES)) alerts.line(shown(customer) + " · " + order.progress(), 3);
            return;
        }
        triggers.fire(Id.of("carry.finished"), Map.of("type", type.name(), "wanted", (long) order.wanted));
        alerts.chat("Carries done · " + shown(customer) + " · " + order.progress() + CarryCommand.money(customer));
        alerts.sound(Alerts.Sound.PING);
    }

    private void traded(String digits, String unit, int sign) {
        if (book == null || partner.isEmpty() || clock.millis() > tradeUntil || !settings.get(PAYMENTS)) return;
        var customer = book.find(partner);
        if (customer == null) return;
        String before = book.encode();
        long had = customer.paid;
        CarryBook.pay(customer, sign * CarryCommand.coins(digits, unit));
        long coins = Math.abs(customer.paid - had);
        if (coins == 0) return;
        save(before);
        show(SHORT_CARD_MS);
        long owed = customer.owed().orElse(0);
        alerts.line(shown(customer) + (sign > 0 ? " paid " : " got back ") + ShortNumber.of(coins)
                + (owed > 0 ? " · " + ShortNumber.of(owed) + " to pay" : ""), 4);
    }

    private String command(String input) {
        if (book == null) return "Your profile is still loading. Try again in a moment";
        switch (input.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ")) {
            case "undo" -> {
                if (changes.isEmpty()) return "Nothing to undo";
                book = CarryBook.decode(changes.pop());
                store();
                show(SHORT_CARD_MS);
                return "Took back the last change";
            }
            case "clear" -> {
                return book.customers().isEmpty() && changes.isEmpty() ? "No carries to delete"
                        : "This deletes all customers for good. To do it: /sbu carry clear confirm";
            }
            case "clear confirm" -> {
                changes.clear();
                book = new CarryBook();
                bosses.clear();
                counted.clear();
                present.clear();
                souls.clear();
                partner = "";
                cardUntil = 0;
                store();
                return "Deleted all carries";
            }
            default -> { }
        }
        String before = book.encode();
        String answer;
        try {
            answer = CarryCommand.run(book, input, this::shown);
        } catch (IllegalArgumentException wrong) {
            book = CarryBook.decode(before);
            throw wrong;
        }
        if (!book.encode().equals(before)) {
            save(before);
            show(SHORT_CARD_MS);
        }
        return answer;
    }

    private void save(String before) {
        changes.push(before);
        while (changes.size() > UNDO) changes.removeLast();
        store();
    }

    /** A name taken off the list leaves the file at once, its backup too. */
    private void store() {
        var saved = CarryBook.decode(tracker.label(BOOK).orElse(""));
        if (book.customers().isEmpty()) tracker.removeLabel(BOOK);
        else tracker.setLabel(BOOK, book.encode());
        if (saved.customers().stream().anyMatch(c -> book.find(c.name) == null)) tracker.erase();
        refresh();
    }

    private void second() {
        if (book == null) return;
        long now = clock.millis();
        if (book.anyOpen(true) && instance(island())) look(now);
        for (var soul : Map.copyOf(souls).entrySet()) {
            if (now - soul.getValue() < SOUL_MS) continue;
            souls.remove(soul.getKey());
            slain(soul.getKey(), CarryType.parse(CarryType.WOLF_FIVE));
        }
        if (cardUntil > 0 && now >= cardUntil) refresh();
    }

    private void show(long millis) {
        cardUntil = Math.max(cardUntil, clock.millis() + millis);
        refresh();
    }

    private <T> void publish(ValueKey<T> key, ValuePublisher<T> out, T value) {
        if (value == null) {
            if (values.get(key).isPresent()) out.clear();
        } else if (!value.equals(values.get(key).orElse(null))) {
            out.set(value);
        }
    }

    private void refresh() {
        watch();
        long orders = book == null ? 0 : book.open();
        publish(OPEN, open, orders == 0 ? null : orders);
        publish(LEFT, left, orders == 0 ? null : book.left());
        if (book == null || clock.millis() >= cardUntil) {
            cardUntil = 0;
            publish(DISPLAY, display, null);
            return;
        }
        var rows = new ArrayList<Row>();
        for (var customer : book.customers()) {
            for (var order : customer.orders) {
                if (order.open() && rows.size() < CARD_ROWS) rows.add(new Row(shown(customer), order.progress()));
            }
        }
        for (var customer : book.customers()) {
            long owed = customer.owed().orElse(0);
            if (owed > 0 && rows.size() < 2 * CARD_ROWS) rows.add(new Row(shown(customer) + " to pay", ShortNumber.of(owed)));
        }
        publish(DISPLAY, display, rows.isEmpty() ? null : new Display(List.copyOf(rows)));
    }

    static Element content(ValueReader values) {
        var view = values.get(DISPLAY).orElse(null);
        if (view == null) return Element.EMPTY;
        return Ui.card("Carries", view.rows().stream().map(r -> Ui.row(r.name(), r.value())).toArray(Element[]::new));
    }
}
