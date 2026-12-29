package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.time.ClockFormat;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.ListEditor;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.ReminderBook.Reminder;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Reminders the player types, with a length or a time of day. They are saved, so one that came due while the game was
 * closed is told on the next visit. A due reminder is told once, stands on the Now line for a moment, and waits on the
 * Reminders card (off by default) until it is done.
 */
@RegisterFeature(id = "everyday.reminders", where = RegisterFeature.Where.HYPIXEL)
public final class Reminders implements Feature, ModCommands.Command {
    private static final String ID = "everyday.reminders";
    public static final Setting<String> LIST = Setting.text(ID + ".list", "").main();
    public static final Setting<Long> SNOOZE = Setting.wholeNumber(ID + ".snooze_minutes", 10, 1, 1440);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", true);

    private record Card(List<String> due) {}
    private static final ValueKey<Card> CARD = ValueKey.of("reminders.card", Card.class);

    /** The due ones that are not done yet, for {@link Now}. */
    record Waiting(List<Reminder> due) {}
    static final ValueKey<Waiting> WAITING = ValueKey.of("reminders.waiting", Waiting.class);

    private FeatureContext context;
    private Settings settings;
    private Alerts alerts;
    private InstantSource clock;
    private ValuePublisher<Card> card;
    private ValuePublisher<Waiting> undone;
    private ValuePublisher<Long> due, count, nextSeconds;
    private ValuePublisher<String> next;
    private ReminderBook book;
    private Instant checked;

    @Override public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        var values = context.service(Values.class);
        card = context.own(values.publish(CARD));
        undone = context.own(values.publish(WAITING));
        due = context.own(values.publish(ValueKey.of("reminders.due", Long.class)));
        count = context.own(values.publish(ValueKey.of("reminders.count", Long.class)));
        next = context.own(values.publish(ValueKey.of("reminders.next", String.class)));
        nextSeconds = context.own(values.publish(ValueKey.of("reminders.next_seconds", Long.class)));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Reminders").settings(ID).hiddenByDefault()
                .takesTurns("everyday.mayor", 30).rows(2).show(Show.WHEN_ACTIVE)
                .happening(reader -> reader.get(CARD).isPresent())
                .onClick(() -> { if (!book.due(clock.instant()).isEmpty()) done(""); })
                .preview(CARD, new Card(List.of("Check the Forge · now")))
                .content(reader -> reader.get(CARD).map(Reminders::draw).orElse(Element.EMPTY)).build()));
        context.own(settings.onChange(LIST, ignored -> load()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "remind", this));
        context.scheduler().every(20, this::check);
        load();
    }

    private static Element draw(Card card) {
        List<Element> rows = new ArrayList<>();
        for (String line : card.due) rows.add(Ui.line(line));
        return Ui.card(Ui.header(card.due.size() == 1 ? "Reminder" : "Reminders"), rows);
    }

    private void load() {
        book = new ReminderBook(settings.get(LIST));
        check();
    }

    private void save() {
        settings.set(LIST, book.save());
    }

    private void check() {
        Instant now = clock.instant();
        keepLengths(now);
        if (book.again(now, ZoneId.systemDefault())) save();
        var fresh = book.due(now).stream().filter(r -> !r.told()).toList();
        if (!fresh.isEmpty()) {
            fresh.forEach(r -> book.told(r.id()));
            save();
            fire(fresh, now);
            // A length is a timer and always on time. A time of day can wait for the end of a fight.
            tell(fresh.stream().filter(r -> r.length()
                    || !alerts.hold("due/" + r.id(), r.text(), settings.get(SOUND))).toList());
        }
        var waiting = book.due(now);
        if (waiting.isEmpty()) card.clear();
        else card.set(new Card(waiting.stream().map(r -> r.text() + " · " + ReminderWords.ago(r.due(), now)).toList()));
        if (waiting.isEmpty()) undone.clear();
        else undone.set(new Waiting(waiting));
        due.set((long) waiting.size());
        count.set((long) book.all().size());
        book.next(now).ifPresentOrElse(r -> {
            next.set(r.text());
            nextSeconds.set(Duration.between(now, r.due()).toSeconds());
        }, () -> {
            next.clear();
            nextSeconds.clear();
        });
    }

    /**
     * A length does not get longer when the PC clock is set back. Set ahead looks the same as a PC that slept, so there
     * it can end early.
     */
    private void keepLengths(Instant now) {
        var before = checked;
        checked = now;
        if (before == null || !now.isBefore(before.minusSeconds(2))) return;
        book.shift(Duration.between(before, now));
        save();
    }

    private void tell(List<Reminder> fresh) {
        if (fresh.isEmpty()) return;
        var first = fresh.getFirst();
        String text = fresh.size() > 1 ? fresh.size() + " reminders · " + first.text() + " and more" : first.text();
        alerts.notice("minecraft:clock", text, 6);
        alerts.attention();
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.BELL);
    }

    private void fire(List<Reminder> fresh, Instant now) {
        var triggers = context.service(Triggers.class);
        for (var r : fresh) {
            triggers.fire(Id.of("reminders.due"), Map.of("text", r.text(),
                    "late_seconds", Duration.between(r.due(), now).toSeconds()));
        }
    }

    @Override public List<String> suggest(String typed) {
        return List.of("30m ", "1h ", "20:00 ", "tomorrow 8am ", "every 30m ", "every 20:00 ", "list", "done", "snooze", "remove ", "edit");
    }

    @Override public String run(String input) {
        String[] words = input.strip().split("\\s+", 2);
        String rest = words.length > 1 ? words[1] : "";
        return switch (words[0].toLowerCase(Locale.ROOT)) {
            case "", "list" -> list();
            case "edit" -> {
                if (!context.service(ListEditor.class).open(new ReminderList(settings, clock))) {
                    throw new IllegalArgumentException("The editor cannot open here");
                }
                yield "";
            }
            case "done" -> done(rest);
            case "snooze" -> snooze(rest);
            case "remove", "delete" -> {
                var gone = pick(rest);
                book.remove(gone.id());
                alerts.settled("due/" + gone.id());
                save();
                yield "Removed " + gone.text();
            }
            default -> add(input);
        };
    }

    private String add(String input) {
        Instant now = clock.instant();
        String repeated = ReminderTime.repeated(input);
        var time = ReminderTime.parse(repeated == null ? input : repeated, now, ZoneId.systemDefault());
        var added = book.add(time, time.text(), repeated == null ? 0 : time.every(now));
        save();
        return added.text() + " · " + ReminderWords.when(added, now, ZoneId.systemDefault(), settings.get(ClockFormat.STYLE));
    }

    private String list() {
        var all = book.all();
        if (all.isEmpty()) return "No reminders. Try /sbu remind 30m Check the Forge";
        Instant now = clock.instant();
        var text = new StringBuilder("Reminders:");
        for (int i = 0; i < all.size(); i++) {
            text.append('\n').append(i + 1).append(". ").append(all.get(i).text()).append(" · ")
                    .append(ReminderWords.when(all.get(i), now, ZoneId.systemDefault(), settings.get(ClockFormat.STYLE)));
        }
        return text.toString();
    }

    private String done(String which) {
        var gone = which.isEmpty() ? waiting() : List.of(pick(which));
        gone.forEach(r -> {
            book.done(r.id(), clock.instant(), ZoneId.systemDefault());
            alerts.settled("due/" + r.id());
        });
        save();
        return gone.size() == 1 ? "Done: " + gone.getFirst().text() : gone.size() + " reminders done";
    }

    private String snooze(String length) {
        var waiting = waiting();
        Duration by = Duration.ofMinutes(settings.get(SNOOZE));
        if (!length.isEmpty()) {
            by = ReminderTime.length(length.replace(" ", "").toLowerCase(Locale.ROOT))
                    .orElseThrow(() -> new IllegalArgumentException("Snooze for how long? Try 10m or 1h"));
        }
        Instant now = clock.instant();
        var until = ReminderTime.in(by, now, "");
        for (var r : waiting) {
            alerts.settled("due/" + r.id());
            if (r.every() == 0) {
                book.move(r.id(), until);
            } else {
                // The extra one comes once. The repeating one keeps its times.
                book.add(until, r.text());
                book.done(r.id(), now, ZoneId.systemDefault());
            }
        }
        save();
        return (waiting.size() == 1 ? waiting.getFirst().text() : waiting.size() + " reminders") + " again "
                + ReminderWords.when(until.due(), now, ZoneId.systemDefault(), settings.get(ClockFormat.STYLE));
    }

    private List<Reminder> waiting() {
        var waiting = book.due(clock.instant());
        if (waiting.isEmpty()) throw new IllegalArgumentException("No reminder is due");
        return waiting;
    }

    private Reminder pick(String number) {
        var all = book.all();
        if (number.matches("\\d{1,2}")) {
            int at = Integer.parseInt(number);
            if (at >= 1 && at <= all.size()) return all.get(at - 1);
        }
        throw new IllegalArgumentException("Which one? Type its number from /sbu remind list");
    }
}
