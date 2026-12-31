package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ActionBarReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.TodoClock.TodoState;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.Optional;

/** The player's checklist with per-task resets, manual or automatic completion and per-profile state.
 * Nothing is sent to the server. */
@RegisterFeature(id = "everyday.todos", where = RegisterFeature.Where.HYPIXEL)
public final class Todos implements Feature {
    private static final String ID = "everyday.todos";
    private static final String DEFAULT_ZONE = "America/New_York";
    public static final Setting<String> TASKS = Setting.text(ID + ".tasks", "").main();
    public static final Setting<String> ZONE = Setting.text(ID + ".zone", DEFAULT_ZONE);
    public static final Setting<Boolean> SHOW_DONE = Setting.toggle(ID + ".show_done", true);
    public static final Setting<Long> MAX_ROWS = Setting.wholeNumber(ID + ".max_rows", 8, 1, 20);
    public static final Setting<Boolean> ALERT = Setting.toggle(ID + ".alert", true);
    public static final Setting<Boolean> ALL_DONE_ALERT = Setting.toggle(ID + ".all_done_alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", true);

    private record Row(String id, String label, String status, Tone tone, String icon) {}
    private record Card(int done, int total, List<Row> rows, int more, boolean invalidZone) {}
    private static final ValueKey<Card> CARD = ValueKey.of("todos.card", Card.class);
    private static final Card PREVIEW = new Card(1, 3, List.of(
            new Row("runs", "Dungeon runs", "2/5", Tone.NEUTRAL, ""),
            new Row("minions", "Collect minions", "Open", Tone.NEUTRAL, ""),
            new Row("fetchur", "Fetchur", "Done · resets in 4h 12m", Tone.SUCCESS, "")), 0, false);

    /** Ticks made before the game named a profile, as in the main lobby: they belong to the first one it names. */
    private static final class Lobby {
        final Map<String, TodoState> ticks = new HashMap<>();
        boolean over;
    }
    private static final AcrossWarps<Lobby> LOBBY = new AcrossWarps<>(Lobby::new);

    private Lobby lobby;
    private FeatureContext context;
    private Settings settings;
    private Tracker tracker;
    private Triggers triggers;
    private InstantSource time;
    private Values values;
    private Alerts alerts;
    private static final ValueKey<Long> OPEN = ValueKey.of("todos.open", Long.class);
    private ValuePublisher<Long> open, done, total, seconds;
    private ValuePublisher<String> next;
    private ValuePublisher<Card> card;
    private Subscription listening, chatting, ticking, sidebar, tab, bar;
    private List<TodoTask> tasks = List.of();
    private final Map<String, TodoState> states = new HashMap<>();
    /** By task, for those chat can tick. */
    private final Map<String, TodoWords> words = new HashMap<>();
    /** Whether the text was there at the last look, by task and place. Nothing yet: the first look only notes it. */
    private final Map<String, Boolean> shown = new HashMap<>();
    private static final long SETTLE_MILLIS = 3_000;
    private long settled;
    private boolean looked;
    /** Whether the tab list was filled in at that look: a section that comes later is new then. */
    private boolean sections;
    private SkyblockState state;
    private ZoneId zone;
    private boolean invalidZone;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        state = context.service(SkyblockState.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        open = context.own(values.publish(OPEN));
        done = context.own(values.publish(ValueKey.of("todos.done", Long.class)));
        total = context.own(values.publish(ValueKey.of("todos.total", Long.class)));
        seconds = context.own(values.publish(ValueKey.of("todos.next_reset_seconds", Long.class)));
        next = context.own(values.publish(ValueKey.of("todos.next", String.class)));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).settings(ID)
                .placement(Placement.screen(Anchor.TOP_LEFT, 8, 80)).show(Show.WHEN_ACTIVE)
                // In the open chat, and for a moment when a task is done, added or open again.
                .activity(OPEN).happening(reader -> reader.get(HudWidget.CHAT_OPEN).orElse(false))
                .preview(CARD, PREVIEW).content(Todos::content).build()));
        for (Setting<?> key : List.of(TASKS, ZONE, SHOW_DONE, MAX_ROWS, ALERT, ALL_DONE_ALERT, SOUND))
            context.own(settings.onChange(key, ignored -> configure()));
        lobby = LOBBY.of(values);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isPresent()) join();
            reload();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            settle();
            reload();
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> settle()));
        settle();
        context.own(triggers.listen(Id.of("everyday.todo_mark"), fields -> {
            if (fields.get("done") instanceof Boolean mark)
                for (var task : tasks)
                    if (task.id().equals(fields.get("id"))) mark(task, mark, "manual");
        }));
        context.own(() -> {
            if (listening != null) listening.close();
            listening = chatting = ticking = sidebar = tab = bar = null;
        });
        configure();
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) {
            join();
            reload();
        }
    }

    /** What was ticked in the lobby counts on top of what this profile had done. */
    private void join() {
        if (lobby.over) return;
        lobby.over = true;
        Instant now = time.instant();
        for (var task : tasks) {
            var ticked = TodoClock.current(task, lobby.ticks.getOrDefault(task.id(), TodoState.EMPTY), now, zone);
            var saved = TodoClock.current(task, saved(task.id()), now, zone);
            if (ticked.progress() == 0 || saved.progress() >= task.count()) continue;
            int progress = Math.min(task.count(), saved.progress() + ticked.progress());
            long at = ticked.finishedAtMillis() > 0 ? ticked.finishedAtMillis() : now.toEpochMilli();
            save(task.id(), new TodoState(saved.period(), progress, progress == task.count() ? at : 0));
        }
        lobby.ticks.clear();
    }

    private TodoState saved(String id) {
        if (!lobby.over) return lobby.ticks.getOrDefault(id, TodoState.EMPTY);
        return tracker.label("state." + id).map(TodoState::decode).orElse(TodoState.EMPTY);
    }

    private void save(String id, TodoState state) {
        if (!lobby.over) lobby.ticks.put(id, state);
        else if (state.progress() == 0) tracker.removeLabel("state." + id);
        else tracker.setLabel("state." + id, state.encode());
    }

    private void configure() {
        var book = new TodoBook(settings.get(TASKS));
        var previous = tasks;
        tasks = book.tasks();
        if (book.problems().isEmpty()) {
            for (var old : previous)
                if (tasks.stream().noneMatch(t -> t.id().equals(old.id()))) save(old.id(), TodoState.EMPTY);
        }
        try {
            zone = ZoneId.of(settings.get(ZONE).strip());
            invalidZone = false;
        } catch (DateTimeException e) {
            zone = ZoneId.of(DEFAULT_ZONE);
            invalidZone = true;
        }
        words.clear();
        for (var task : tasks) if (!task.chat().isEmpty()) words.put(task.id(), TodoWords.of(task.chat()));
        boolean listen = tasks.stream().anyMatch(t -> !t.trigger().isEmpty());
        boolean chat = reads(TodoWords.Where.CHAT);
        shown.clear();
        looked = false;
        look();
        sidebar = listen(sidebar, reads(TodoWords.Where.SIDEBAR), SidebarChanged.class,
                event -> seen(TodoWords.Where.SIDEBAR, "", event.sidebar().lines()));
        tab = listen(tab, reads(TodoWords.Where.TAB), TabWidgetChanged.class, event -> seen(TodoWords.Where.TAB,
                event.name(), event.widget().map(Todos::lines).orElse(List.of())));
        bar = listen(bar, reads(TodoWords.Where.BAR), ActionBarReceived.class,
                event -> seen(TodoWords.Where.BAR, "", List.of(event.text())));
        if (listen && listening == null) listening = triggers.listenAll(this::trigger);
        if (!listen && listening != null) {
            listening.close();
            listening = null;
        }
        if (chat && chatting == null) chatting = context.on(ChatReceived.class, this::chat);
        if (!chat && chatting != null) {
            chatting.close();
            chatting = null;
        }
        if (!tasks.isEmpty() && ticking == null) ticking = context.scheduler().every(20, () -> {
            look();
            refresh(time.instant(), true);
        });
        if (tasks.isEmpty() && ticking != null) {
            ticking.close();
            ticking = null;
        }
        reload();
    }

    private void trigger(Id id, Map<String, Object> fields) {
        for (var task : tasks) {
            if (!task.trigger().equals(id.value())) continue;
            if (task.field().isEmpty() || fields.containsKey(task.field())
                    && task.value().equalsIgnoreCase(String.valueOf(fields.get(task.field()))))
                mark(task, true, "trigger");
        }
    }

    private void chat(ChatReceived event) {
        if (event.text().startsWith("[SBU]")) return;
        String line = event.text().toLowerCase(Locale.ROOT);
        for (var task : tasks) {
            var text = words.get(task.id());
            if (text != null && text.where() == TodoWords.Where.CHAT && text.in(line)) mark(task, true, "chat");
        }
    }

    /** After a start or a warp the sidebar and tab list fill in over a moment: what appears then was there before. */
    private void settle() {
        shown.clear();
        looked = false;
        settled = time.millis() + SETTLE_MILLIS;
    }

    /**
     * Notes what stands on screen once it has settled. Without it a line that never changed before the text came
     * would pass for a first look, and the task would miss it.
     */
    private void look() {
        if (looked || time.millis() < settled) return;
        looked = true;
        sections = !state.tabList().widgets().isEmpty();
        if (reads(TodoWords.Where.SIDEBAR)) note(TodoWords.Where.SIDEBAR, "", state.sidebar().lines());
        if (reads(TodoWords.Where.TAB)) {
            for (var widget : state.tabList().widgets()) note(TodoWords.Where.TAB, widget.name(), lines(widget));
        }
    }

    /** With the header, which is all there is of a section like {@code Event: Harvest Feast}. */
    private static List<String> lines(TabWidget widget) {
        var lines = new ArrayList<String>(widget.lines().size() + 1);
        lines.add(widget.header());
        lines.addAll(widget.lines());
        return lines;
    }

    private void note(TodoWords.Where where, String part, List<String> lines) {
        if (lines.isEmpty()) return;
        var lower = lines.stream().map(line -> line.toLowerCase(Locale.ROOT)).toList();
        words.forEach((id, text) -> {
            if (text.where() == where) shown.putIfAbsent(id + "|" + part, lower.stream().anyMatch(text::in));
        });
    }

    private boolean reads(TodoWords.Where where) {
        return words.values().stream().anyMatch(text -> text.where() == where);
    }

    private <E extends Event> Subscription listen(Subscription now, boolean wanted, Class<E> type, Consumer<E> handler) {
        if (wanted) return now != null ? now : context.on(type, handler);
        if (now != null) now.close();
        return null;
    }

    /**
     * Text that stays on screen counts once, when it appears. What is already there at the first look after a
     * start or a warp is only noted: it may have counted before.
     */
    private void seen(TodoWords.Where where, String part, List<String> lines) {
        List<String> lower = null;
        for (var task : tasks) {
            var text = words.get(task.id());
            if (text == null || text.where() != where) continue;
            if (lower == null) lower = lines.stream().map(line -> line.toLowerCase(Locale.ROOT)).toList();
            boolean there = lower.stream().anyMatch(text::in);
            Boolean before = shown.put(task.id() + "|" + part, there);
            if (before == null && where == TodoWords.Where.TAB && looked && sections) before = false;
            if (there && before != null && !before && time.millis() >= settled) mark(task, true, where.name().toLowerCase(Locale.ROOT));
        }
    }

    private void reload() {
        states.clear();
        for (var task : tasks) states.put(task.id(), saved(task.id()));
        refresh(time.instant(), false);
    }

    private void store(TodoTask task, TodoState state) {
        states.put(task.id(), state);
        save(task.id(), state);
    }

    private boolean visible(TodoTask task) {
        // Live modes are Hypixel's (dynamic, mining_3); players may type either spelling.
        if (task.islands().isEmpty()) return true;
        String here = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        return task.islands().stream().anyMatch(island -> Islands.id(island).equals(here));
    }

    private void refresh(Instant now, boolean announce) {
        var reopened = new ArrayList<TodoTask>();
        for (var task : tasks) {
            var saved = states.get(task.id());
            var current = TodoClock.current(task, saved, now, zone);
            if (!current.equals(saved)) {
                store(task, current);
                if (announce && saved.progress() >= task.count() && current.progress() == 0) reopened.add(task);
            }
        }
        render(now);
        for (var task : reopened) fire("reopened", task);
    }

    private void fire(String event, TodoTask task) {
        triggers.fire(Id.of("todos." + event), Map.of("id", task.id(), "label", task.label()));
    }

    private void mark(TodoTask task, boolean increment, String source) {
        Instant now = time.instant();
        refresh(now, true);
        var state = states.get(task.id());
        if (increment ? state.progress() >= task.count() : state.progress() == 0) return;
        int progress = state.progress() + (increment ? 1 : -1);
        boolean finished = progress == task.count();
        store(task, new TodoState(state.period(), progress, finished ? now.toEpochMilli() : 0));
        Card view = render(now);
        if (!increment) {
            fire("undone", task);
            return;
        }
        long remaining = view.total - view.done;
        triggers.fire(Id.of("todos.done"), Map.of("id", task.id(), "label", task.label(), "source", source,
                "progress", (long) progress, "count", (long) task.count(), "finished", finished, "open", remaining));
        if (settings.get(ALERT) && !source.equals("manual")) {
            alerts.asked(task.label() + (finished ? " done" : " " + progress + "/" + task.count()), 3);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
        if (finished && remaining == 0 && visible(task)) {
            triggers.fire(Id.of("todos.all_done"), Map.of("total", (long) view.total));
            if (settings.get(ALL_DONE_ALERT)) {
                alerts.notice("minecraft:writable_book", "All tasks done", 2);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.LEVEL_UP);
            }
        }
    }

    private Card render(Instant now) {
        List<Row> rows = new ArrayList<>(), completed = new ArrayList<>();
        long soonest = Long.MAX_VALUE;
        for (var task : tasks) {
            if (!visible(task)) continue;
            var state = states.get(task.id());
            if (state.progress() < task.count()) {
                boolean multiple = task.count() > 1;
                rows.add(new Row(task.id(), task.label(), multiple ? state.progress() + "/" + task.count() : "Open",
                        Tone.NEUTRAL, task.icon()));
            } else {
                var reset = TodoClock.nextReset(task, now, zone, Optional.of(Instant.ofEpochMilli(state.finishedAtMillis())));
                String status = "Done";
                if (reset.isPresent()) {
                    long left = Duration.between(now, reset.get()).toSeconds();
                    soonest = Math.min(soonest, left);
                    status += " · resets in " + SkyblockCalendar.countdown(left);
                }
                completed.add(new Row(task.id(), task.label(), status, Tone.SUCCESS, task.icon()));
            }
        }
        int size = rows.size() + completed.size();
        total.set((long) size);
        done.set((long) completed.size());
        open.set((long) rows.size());
        if (rows.isEmpty()) next.clear();
        else next.set(rows.getFirst().label);
        if (soonest == Long.MAX_VALUE) seconds.clear();
        else seconds.set(soonest);
        if (settings.get(SHOW_DONE)) rows.addAll(completed);
        int limit = Math.min(settings.get(MAX_ROWS).intValue(), rows.size());
        var view = new Card(completed.size(), size, List.copyOf(rows.subList(0, limit)), rows.size() - limit, invalidZone);
        card.set(view);
        return view;
    }

    static Element content(ValueReader reader) {
        reader.get(OPEN); // Read so that the HUD watches the count.
        var c = reader.get(CARD).orElse(null);
        if (c == null || c.total == 0) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        boolean hover = reader.get(HudWidget.HOVERED).orElse(false);
        for (var row : c.rows) {
            rows.add(row.icon.isEmpty() ? Ui.row(row.label, row.status, row.tone)
                    : Ui.itemRow(row.icon, row.label, row.status, row.tone));
            if (hover && row.tone != Tone.SUCCESS) rows.add(Ui.hint("/sbu todo done " + row.id));
        }
        if (c.more > 0) rows.add(Ui.hint("+" + c.more + " more"));
        if (c.invalidZone) rows.add(Ui.hint("Time zone not found · using " + DEFAULT_ZONE));
        return Ui.card(Ui.header("To-do", Ui.value(c.done + "/" + c.total + " done",
                c.done == c.total ? Tone.SUCCESS : Tone.NEUTRAL)), rows);
    }
}
