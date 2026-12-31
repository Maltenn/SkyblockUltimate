package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.everyday.ServerBook.*;

@RegisterFeature(id = "everyday.server_history")
public final class ServerHistory implements Feature {
    private static final String PREFIX = "everyday.server_history.";
    public static final Setting<String> NOTICE = Setting.choice(PREFIX + "notice", "off", "line", "chat", "off");
    public static final Setting<Long> WITHIN = Setting.wholeNumber(PREFIX + "within_minutes", 120, 1, 1440);
    public static final Setting<Long> MINIMUM = Setting.wholeNumber(PREFIX + "min_away_seconds", 10, 0, 600);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false).onlyIfNot(NOTICE, "off");
    public static final Setting<Boolean> SHOW_ID = Setting.toggle(PREFIX + "show_id", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "card_rows", 5, 1, 10);

    static final ValueKey<String> STATE = ValueKey.of("server.state", String.class);
    static final ValueKey<Long> AWAY = ValueKey.of("server.away_seconds", Long.class);
    static final ValueKey<Long> VISITS = ValueKey.of("server.visits", Long.class);
    static final ValueKey<Long> HERE = ValueKey.of("server.here_minutes", Long.class);
    static final ValueKey<Long> STAY = ValueKey.of("server.last_stay_seconds", Long.class);

    // A feature instance lasts only until scope exit. The book holds no reference to the session.
    private static final Map<Values, ServerBook> BOOKS = Collections.synchronizedMap(new WeakHashMap<>());
    private final ServerVisit visit = new ServerVisit();
    private ServerBook book;
    private InstantSource clock;
    private Settings settings;
    private Values privacy;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> away, visits, here, stay;
    private ValuePublisher<String> state;
    private ValuePublisher<ServerCard> card;
    private Key current;
    private Entry previous, predecessor;
    private ServerAge.Reading reading, arrival;
    private long start, settled, count, saved, baseStay;
    private boolean profile, returned;
    private String status;
    private long nextMinute;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        for (var setting : List.of(NOTICE, WITHIN, MINIMUM, SOUND, SHOW_ID, ROWS)) settings.get(setting);
        Values values = context.service(Values.class);
        privacy = values;
        context.own(values.observe(DisplayMasks.STREAMER, ignored -> render(clock.millis())));
        book = BOOKS.computeIfAbsent(values, ignored -> new ServerBook());
        state = context.own(values.publish(STATE));
        away = context.own(values.publish(AWAY));
        visits = context.own(values.publish(VISITS));
        here = context.own(values.publish(HERE));
        stay = context.own(values.publish(STAY));
        card = context.own(values.publish(ServerCard.VIEW));
        context.own(context.service(Hud.class).add(ServerCard.widget(clock)));
        context.own(settings.onChange(SHOW_ID, ignored -> render(clock.millis())));
        context.own(settings.onChange(ROWS, ignored -> render(clock.millis())));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> profile(id.isPresent())));
        profile(values.get(SkyblockValues.PROFILE_ID).isPresent());
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> change(values)));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> change(values)));
        change(values);
        visit.sidebar(clock.millis(), context.service(SkyblockState.class).sidebar().lines());
        context.on(SidebarChanged.class, event -> visit.sidebar(clock.millis(), event.sidebar().lines()));
        context.on(ConnectionSample.class, this::sample);
        context.scheduler().every(20, this::tick);
        context.own(() -> finish(clock.millis()));
    }

    private void change(Values values) {
        long now = clock.millis();
        if (!visit.change(now, values.get(SkyblockValues.ISLAND).orElse(null),
                values.get(SkyblockValues.SERVER).orElse(null))) return;
        finish(now);
        reading = null;
        state.clear();
        away.clear();
        visits.clear();
        here.clear();
        stay.clear();
        card.clear();
    }

    private void sample(ConnectionSample sample) {
        if (sample.fresh()) reading = null;
        if (sample.gameTime() == null || sample.gameTimeAtMillis() == null) return;
        long time = clock.millis() - (sample.atMillis() - sample.gameTimeAtMillis());
        if (visit.accepts(time)) reading = new ServerAge.Reading(sample.gameTime(), time);
    }

    private void profile(boolean known) {
        profile = known;
        if (!known) return;
        long now = clock.millis();
        var incoming = ServerBook.load(tracker.label("servers").orElse(""), now);
        book.prune(now);
        book.merge(incoming);
        if (current != null) {
            Entry prior = incoming.get(current);
            // A label we just wrote for this visit cannot be its predecessor.
            if (prior != null && prior.left() < start) {
                consider(predecessor == null ? prior : predecessor.merge(prior));
                refresh(now);
                publish(now, false);
            } else {
                render(now);
            }
        }
        save(now);
    }

    private void tick() {
        long now = clock.millis();
        if (current == null) {
            current = visit.settle(now);
            if (current == null) return;
            book.prune(now);
            start = visit.start(now);
            settled = now;
            arrival = reading;
            returned = false;
            consider(book.get(current));
            refresh(now);
            publish(now, true);
            save(now);
        } else {
            refresh(now);
            if (now >= nextMinute) {
                book.prune(now);
                render(now);
            }
            if (now - saved >= 60000) save(now);
        }
    }

    private void consider(Entry prior) {
        predecessor = prior;
        boolean continuing = ServerVisit.continues(start, prior, settings.get(MINIMUM));
        previous = continuing ? null : prior;
        baseStay = continuing ? prior.stay() + prior.away(start) : 0;
        count = prior == null ? 1 : prior.visits() + (continuing ? 0 : 1);
        status = previous == null ? "new"
                : ServerAge.compare(previous.reading(), arrival) == ServerAge.RESTARTED ? "restarted" : "back";
    }

    private void refresh(long now) {
        book.put(current, new Entry(now, duration(now), count, reading));
    }

    private void finish(long now) {
        if (current == null) return;
        refresh(now);
        save(now);
        current = null;
    }

    private void save(long now) {
        if (!profile) return;
        tracker.setLabel("servers", book.save());
        saved = now;
    }

    private void publish(long now, boolean joined) {
        state.set(status);
        visits.set(count);
        long gap = previous == null ? -1 : previous.away(start) / 1000;
        long duration = previous == null ? 0 : previous.stay() / 1000;
        if (previous != null) {
            away.set(gap);
            stay.set(duration);
        } else {
            away.clear();
            stay.clear();
        }
        render(now);
        if (joined) triggers.fire(Id.of("server.joined"), Map.of("island", current.island(),
                "state", status, "away_seconds", gap, "visits", count));
        if (returned || previous == null || now - settled > 15000
                || previous.away(start) > settings.get(WITHIN) * 60000) return;
        returned = true;
        boolean restarted = status.equals("restarted");
        triggers.fire(Id.of("server.returned"), Map.of("island", current.island(), "away_seconds", gap,
                "visits", count, "last_stay_seconds", duration, "restarted", restarted));
        String name = settings.get(SHOW_ID) && privacy.get(DisplayMasks.STREAMER).isEmpty() ? current.id() : "this server";
        String text = (restarted ? name + " again" : "Back on " + name)
                + " · left " + ServerCard.age(gap) + " ago · " + (restarted ? "looks restarted" : "visit " + count);
        switch (settings.get(NOTICE)) {
            case "line" -> alerts.asked(text, 4);
            case "chat" -> alerts.chat(text);
            default -> { return; }
        }
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private long duration(long now) {
        return baseStay + Math.max(0, now - start);
    }

    private long minutes(long now) {
        return duration(now) / 60000;
    }

    private void render(long now) {
        if (current == null) return;
        nextMinute = now + 60000 - duration(now) % 60000;
        long displayedHere = minutes(now);
        here.set(displayedHere);
        boolean ids = settings.get(SHOW_ID) && privacy.get(DisplayMasks.STREAMER).isEmpty();
        var rows = new ArrayList<ServerCard.Row>();
        for (var item : book.recent()) {
            Key key = item.getKey();
            if (key.equals(current)) continue;
            Entry entry = item.getValue();
            nextMinute = Math.min(nextMinute, now + 60000 - entry.away(now) % 60000);
            String name = ServerPlaces.name(key.island()) + (ids ? " " + key.id() : "");
            rows.add(new ServerCard.Row(name, ServerCard.age(entry.away(now) / 1000),
                    ServerCard.age(entry.stay() / 1000)));
            if (rows.size() >= settings.get(ROWS)) break;
        }
        card.set(new ServerCard(ids ? current.id() : "", status, displayedHere, settled, List.copyOf(rows)));
    }
}
