package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChapterProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.ChapterProgress.Proof;
import io.github.maltenn.skyblockultimate.api.skyblock.GuidePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PayoutPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.XpTasks;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Chapter;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Chapters;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Goal;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Task;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

/**
 * Hypixel's own quests and island chapters ({@code /sbu quests}). Nothing shows until the player follows one. Then a card
 * holds the step to do now and a line leads to its place. What is done is read from the game's menus when the player opens
 * them, and ticked off where the game shows that it happened. This only shows: it opens, clicks and sends nothing.
 */
@RegisterFeature(id = "world.quests")
public final class Quests implements Feature, ModCommands.Command {
    public static final Setting<Boolean> WAY = Setting.toggle("world.quests.way", true);
    public static final Setting<Boolean> AUTO = Setting.toggle("world.quests.auto", true);

    static final ValueKey<String> NAME = ValueKey.of("world.quests_name", String.class);
    static final ValueKey<String> STEP = ValueKey.of("world.quests_step", String.class);
    static final ValueKey<Long> DONE = ValueKey.of("world.quests_done", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("world.quests_total", Long.class);
    static final ValueKey<GuideCard> CARD = ValueKey.of("world.quests_card", GuideCard.class);
    static final Id STEP_BEGAN = Id.of("world.quests_step_began");
    static final Id FINISHED = Id.of("world.quests_finished");
    static final Id TRACKER = Id.of("world_quests");
    static final int COLOR = 0xFFE0AF68;
    private static final String NONE = "Nothing followed. See /sbu quests";
    private static final String UNREAD = "Its tasks one by one: /sbu quests next ticks one off, skip shows another";
    /** Shards that came from somebody else, a fusion or a box were not caught by the player. */
    private static final Set<ShardLines.Source> CAUGHT = EnumSet.of(ShardLines.Source.HUNT, ShardLines.Source.FISHING,
            ShardLines.Source.CHARM, ShardLines.Source.CAPTURE);

    /** Worked out from what is saved, which is {@code saved}. Kept, so that a warp does not do it again. */
    private record Read(String saved, ChapterProgress progress, Map<Goal, List<Open>> open) {}

    private static final Kept<AtomicReference<Read>> READ = new Kept<>(AtomicReference::new);
    /** The step shown last. A warp takes the values away, and often it is what ends a step. */
    private static final Kept<AtomicReference<String>> SHOWN = new Kept<>(AtomicReference::new);

    /** A task that something in the game can tick off. */
    private record Open(Chapters set, Chapter chapter, Task task) {}

    private FeatureContext context;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private SkyblockState state;
    private Triggers triggers;
    private PlayerPosition player;
    private Tracker tracker, warps;
    private StepWay way;
    private QuestBook book;
    private QuestMenus menus;
    private AtomicReference<String> shown;
    private ValuePublisher<String> name, step;
    private ValuePublisher<Long> done, total;
    private ValuePublisher<GuideCard> card;
    private ValuePublisher<ChapterProgress> progress;
    private Subscription timer, screen;
    private QuestList list;
    private AtomicReference<Read> kept;
    private Map<Goal, List<Open>> open = Map.of();
    /** The book was written since open tasks and progress were worked out. */
    private boolean changed = true;
    /** Whether the sidebar showed the step of the quest that is followed. */
    private boolean onStep;
    private QuestBook.Step now;
    /** The island of the step, when it is another one, with the warp to it. */
    private String away = "", awayFor = "";

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        state = context.service(SkyblockState.class);
        triggers = context.service(Triggers.class);
        player = context.service(PlayerPosition.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        warps = context.service(Trackers.class).tracker(WarpSuggest.PROFILE);
        book = new QuestBook(key -> tracker.label(key).orElse(""), this::save);
        menus = new QuestMenus(state);
        shown = SHOWN.open(context);
        kept = READ.open(context);
        name = context.own(values.publish(NAME));
        step = context.own(values.publish(STEP));
        done = context.own(values.publish(DONE));
        total = context.own(values.publish(TOTAL));
        card = context.own(values.publish(CARD));
        progress = context.own(values.publish(SkyblockValues.CHAPTERS));
        way = new StepWay(context, WAY, COLOR, this::walk);
        context.own(context.service(Hud.class).add(GuideCard.widget("world.quests", "Quest", CARD,
                new GuideCard("Backwater Bayou IV", 5, 6, "Fish up a Titanoboa", List.of("Fish in the Bayou"), "Backwater Bayou", null),
                this::open)));
        context.own(context.service(ModCommands.class).add(context.featureId(), "quests", this));
        context.on(FeatureKeyPressed.class, key -> {
            if (key.feature().equals(context.featureId())) open();
        });
        context.on(MenuChanged.class, this::menu);
        listen();
        context.own(values.observe(SkyblockValues.OBJECTIVE, objective -> objective.ifPresent(this::objective)));
        context.own(values.observe(SkyblockValues.XP_TASKS, ignored -> {
            objectives();
            settle();
        }));
        context.own(values.observe(SkyblockValues.AREA, ignored -> settle()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> settle()));
        context.own(values.observe(SkyblockValues.ALPHA, ignored -> show()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            shown = SHOWN.of(values);
            kept = READ.of(values);
            closeList();
            changed = true;
            onStep = false;
            objectives();
            settle();
        }));
        context.own(settings.onChange(WAY, ignored -> show()));
        context.own(settings.onChange(AUTO, ignored -> settle()));
        context.own(() -> {
            closeList();
            way.rest();
        });
        objectives();
        settle();
    }

    private void save(String key, String value) {
        if (tracker.label(key).orElse("").equals(value)) return;
        if (value.isEmpty()) tracker.removeLabel(key);
        else tracker.setLabel(key, value);
        changed = true;
    }

    private String island() { return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")); }

    private boolean profile() { return values.get(SkyblockValues.PROFILE_ID).isPresent(); }

    // What the game shows.

    private void menu(MenuChanged event) {
        if (event.menu().isPresent() && profile() && menus.read(event.menu().get(), book)) settle();
    }

    private void listen() {
        var chat = context.service(ChatPatterns.class);
        var id = context.featureId();
        context.own(chat.on(id, GuidePatterns.NPC, said -> {
            if (!GuidePatterns.notYet(state, said)) talked(said.group("npc"));
        }));
        context.own(chat.on(id, PayoutPatterns.COLLECTION_UP, up -> collection(up.group("what"))));
        QuestCatalog.catches().forEach((creature, pattern) ->
                context.own(chat.on(id, pattern, caught -> happened(Goal.CATCH, creature))));
        for (var source : CAUGHT) context.own(chat.on(id, source.pattern(), match ->
                ShardLines.read(source, match).ifPresent(gain -> happened(Goal.SHARD, gain.name()))));
        context.on(ChatReceived.class, line -> {
            var quest = profile() ? menus.objective(line.text(), line.hover()) : null;
            if (quest == null) return;
            if (book.quest() != null && same(book.quest(), quest.name())) onStep = false;
            book.went(quest);
            settle();
        });
        context.on(InventorySnapshot.class, inventory -> held(Goal.OWN, inventory.slots().values()));
        context.on(WornSnapshot.class, worn -> held(Goal.WEAR, worn.slots().values()));
    }

    private void talked(String npc) {
        if (!profile()) return;
        // Their first talk opens the chapters.
        for (var set : QuestCatalog.sets())
            if (same(QuestBook.person(set.opener().name()), npc) && book.begun(set).equals(Optional.of(false))) book.total(set, 0);
        String quest = book.quest();
        if (quest != null && book.logged(quest).isEmpty() && QuestBook.known(quest)
                .filter(known -> known.at() != null && same(QuestBook.person(known.at().name()), npc)).isPresent()) book.talked();
        tick(Goal.NPC, task -> named(task, npc), Proof.LIVE);
        settle();
    }

    /** {@code Lily Pad II➜III}, and only {@code Lily Pad I} for the first tier. */
    private void collection(String what) {
        String text = what.strip();
        int name = text.lastIndexOf(' '), arrow = text.lastIndexOf('➜');
        if (name < 0) return;
        String tier = text.substring(Math.max(name, arrow) + 1);
        if (!tier.chars().allMatch(c -> "IVXL".indexOf(c) >= 0)) return;
        int level = GuidePatterns.level(tier);
        if (tick(Goal.COLL, task -> named(task, text.substring(0, name)) && level >= task.done().level(), Proof.LIVE)) settle();
    }

    private void happened(Goal goal, String what) {
        if (tick(goal, task -> named(task, what), Proof.LIVE)) settle();
    }

    private void held(Goal goal, Collection<SkyblockItem> items) {
        if (open(goal).isEmpty() || items.isEmpty()) return;
        Predicate<String> there = name -> items.stream().anyMatch(item -> item.id().equals(name) || same(item.name(), name));
        // One piece is enough to own something, a set has to be worn whole.
        if (tick(goal, task -> goal == Goal.WEAR ? task.done().names().stream().allMatch(there)
                : task.done().names().stream().anyMatch(there), Proof.FOUND)) settle();
    }

    /** Finished quests as the page of SkyBlock Leveling lists them. */
    private void objectives() {
        XpTasks tasks = values.get(SkyblockValues.XP_TASKS).orElse(null);
        if (tasks == null || !profile()) return;
        book.completed(QuestCatalog.quests().stream().map(QuestCatalog.Quest::name)
                .filter(quest -> tasks.done("Complete Objectives", quest).orElse(false)).toList());
    }

    /** The sidebar has the step of one quest. When it held the one we show and goes on, ours is old. */
    private void objective(String text) {
        String quest = book.quest();
        var logged = quest == null ? null : book.logged(quest).orElse(null);
        if (logged == null) return;
        if (same(logged.step(), text)) onStep = true;
        else if (onStep) {
            onStep = false;
            book.talked();
            show();
        }
    }

    private static boolean same(String a, String b) { return QuestCatalog.fold(a).equals(QuestCatalog.fold(b)); }

    private static boolean named(Task task, String what) {
        for (String name : task.done().names()) if (same(name, what)) return true;
        return false;
    }

    private List<Open> open(Goal goal) {
        refresh();
        return open.getOrDefault(goal, List.of());
    }

    /** Works out again which tasks can be ticked off, and tells the others how far the profile is. */
    private void refresh() {
        if (!changed) return;
        changed = false;
        if (!profile()) {
            open = Map.of();
            progress.clear();
            return;
        }
        String saved = book.saved();
        var read = kept.get();
        if (read == null || !read.saved.equals(saved)) kept.set(read = new Read(saved, book.progress(), work()));
        open = read.open;
        progress.set(read.progress);
    }

    private Map<Goal, List<Open>> work() {
        var open = new EnumMap<Goal, List<Open>>(Goal.class);
        for (var set : QuestCatalog.sets()) {
            // Before the game said how far the player is, a tick would only guess.
            if (!book.known(set)) continue;
            var current = book.current(set);
            for (var chapter : set.list()) for (var task : chapter.tasks()) {
                var goal = task.done().goal();
                if (goal == Goal.HAND || book.done(set, chapter, task).orElse(false)) continue;
                // What is held now can be from long before a later chapter.
                if ((goal == Goal.OWN || goal == Goal.WEAR) && chapter != current) continue;
                open.computeIfAbsent(goal, key -> new ArrayList<>()).add(new Open(set, chapter, task));
            }
        }
        return open;
    }

    private boolean tick(Goal goal, Predicate<Task> which, Proof proof) {
        if (!settings.get(AUTO)) return false;
        boolean any = false;
        for (var task : List.copyOf(open(goal)))
            if (which.test(task.task)) any |= book.tick(task.set, task.chapter, task.task, proof);
        return any;
    }

    // Steps.

    private void settle() {
        if (profile()) {
            String here = island(), area = values.get(SkyblockValues.AREA).orElse("");
            if (!area.isEmpty()) tick(Goal.AREA, task -> task.at() != null && task.at().island().equals(here) && named(task, area), Proof.LIVE);
            if (!here.isEmpty()) tick(Goal.ISLAND, task -> task.done().names().contains(here), Proof.LIVE);
            var set = book.following();
            String quest = book.quest();
            if (set != null && book.known(set) && book.finished(set)) finish(set.id(), set.name());
            else if (quest != null && book.completed(quest) && book.logged(quest).isEmpty())
                finish(QuestBook.known(quest).map(QuestCatalog.Quest::id).orElse(QuestCatalog.fold(quest)), quest);
            else if (book.missing()) {
                book.stop();
                alerts.line(quest + " · not in your Quest Log", 4);
            }
        }
        show();
    }

    private void finish(String id, String title) {
        book.stop();
        alerts.line(title + " · done", 4);
        triggers.fire(FINISHED, Map.of("quest", id));
    }

    /** Makes card, values and line those of the step to do now. */
    private void show() {
        refresh();
        String here = island();
        now = profile() ? book.now(here) : null;
        if (now == null) {
            way.rest();
            if (timer != null) timer.close();
            timer = null;
            for (var value : List.of(name, step, done, total, card)) value.clear();
            if (profile()) shown.set(null);
            if (list != null) list.render();
            return;
        }
        var set = book.following();
        String followed = set == null ? book.quest() : set.name();
        String key = followed + "/" + now.title(), before = shown.getAndSet(key);
        name.set(followed);
        step.set(now.title());
        if (set == null) {
            done.clear();
            total.clear();
        } else {
            book.total(set).ifPresentOrElse(count -> done.set((long) count), done::clear);
            total.set((long) set.size());
        }
        var at = now.at();
        way.go(at == null ? "" : QuestBook.person(at.name()),
                at == null ? List.of() : StepWay.doors(values, here, at.island(), at.kind(), at.name()));
        elsewhere(here, set);
        if (timer == null) timer = context.scheduler().every(10, this::walk);
        walk();
        if (list != null) list.render();
        // A warp shows the same step again. That is no beginning.
        if (before != null && !before.equals(key)) triggers.fire(STEP_BEGAN, Map.of("quest", followed, "step", now.title()));
    }

    /** Which island the step is on, when it is not this one, and how to get there. */
    private void elsewhere(String here, Chapters set) {
        String there = now.open() ? "" : now.at() != null ? now.at().island() : now.task() != null && now.task().anywhere() ? "" : set != null ? set.island() : "";
        String wanted = there.isEmpty() || here.isEmpty() || there.equals(here) ? "" : there + "/" + now.title();
        if (wanted.equals(awayFor)) return;
        awayFor = wanted;
        away = wanted.isEmpty() ? "" : AreaList.island(there) + warp(there);
    }

    private String warp(String there) {
        var landings = LandingBook.load(settings, warps);
        landings.manual(settings.get(WarpSuggest.LANDINGS));
        var points = now.at() == null ? List.<AreaAtlas.Point>of() : AreaPlaces.on(there).stream()
                .filter(place -> place.kind() == now.at().kind() && place.name().equals(now.at().name()))
                .findFirst().map(AreaPlaces.Place::points).orElse(List.of());
        return AreaGuide.nearest(landings, there, points)
                .or(() -> WarpList.BUNDLED.towards(there).stream().map(WarpList.Warp::id)
                        .filter(id -> landings.access(id) != LandingBook.Access.LOCKED).findFirst())
                .map(id -> GuideCard.WARP + id).orElse("");
    }

    /** Also while the player stands still: ways load in the background, and another guide can go first. */
    private void walk() {
        if (now == null) return;
        Vec3 feet = player.feet().orElse(null);
        Double far = way.away(feet);
        if (far != null && far <= StepWay.THERE && !book.visited(now)) book.visit(now);
        boolean there = book.visited(now);
        var set = book.following();
        // A task picked from a later chapter belongs to that one.
        var chapter = set == null || !book.known(set) ? null : now.task() == null ? book.current(set) : set.list().stream()
                .filter(part -> part.tasks().contains(now.task())).findFirst().orElse(null);
        card.set(new GuideCard(set == null ? book.quest() : chapter == null ? set.name() : set.name() + " " + chapter.roman(),
                chapter == null ? 0 : book.done(set, chapter), chapter == null ? 0 : chapter.tasks().size(), now.title(),
                now.hint().isEmpty() ? List.of() : List.of(now.hint()),
                far == null ? away : QuestBook.person(now.at().name()), far == null ? null : Math.round(far)));
        if (far == null || there) way.rest();
        else way.lead(feet);
    }

    // Commands and the list.

    @Override
    public List<String> suggest(String typed) {
        var all = new ArrayList<String>();
        if (book.active()) all.addAll(List.of("next", "skip", "stop"));
        for (var set : QuestCatalog.sets()) all.add(set.name().toLowerCase(Locale.ROOT));
        for (var quest : QuestCatalog.quests()) if (!book.completed(quest.name())) all.add(quest.name().toLowerCase(Locale.ROOT));
        return all;
    }

    @Override
    public String run(String input) {
        String text = input.strip().toLowerCase(Locale.ROOT);
        switch (text) {
            // Let the chat finish closing before the screen opens.
            case "" -> context.scheduler().after(1, this::open);
            case "next", "done" -> {
                if (now == null) throw new IllegalArgumentException(NONE);
                if (now.task() == null && unread()) return UNREAD;
                if (now.task() == null) return "Your menu says when this is done: "
                        + (book.following() == null ? "/quests" : "/chapters " + book.following().command());
                next();
            }
            case "skip" -> {
                if (now == null) throw new IllegalArgumentException(NONE);
                if (now.task() == null && unread()) return UNREAD;
                if (!skip()) return "There is no other task here";
            }
            case "stop", "off" -> {
                if (!book.active()) throw new IllegalArgumentException(NONE);
                stop();
                return "Stopped, what is done stays";
            }
            default -> {
                return find(input.strip(), QuestCatalog.fold(input));
            }
        }
        return "";
    }

    private String find(String input, String key) {
        if (key.isEmpty()) throw new IllegalArgumentException("No quest \"" + input + "\". See /sbu quests");
        for (var set : QuestCatalog.sets()) if (QuestCatalog.fold(set.name()).contains(key) || key.equals(set.command())) return begin(set);
        var names = new ArrayList<String>();
        if (book.log() != null) book.log().forEach(quest -> names.add(quest.name()));
        for (var quest : QuestCatalog.quests()) if (book.logged(quest.name()).isEmpty()) names.add(quest.name());
        var found = names.stream().filter(name -> QuestCatalog.fold(name).contains(key)).toList();
        if (found.isEmpty()) throw new IllegalArgumentException("No quest \"" + input + "\". See /sbu quests");
        var exact = found.stream().filter(name -> QuestCatalog.fold(name).equals(key)).findFirst();
        if (exact.isEmpty() && found.size() > 1)
            throw new IllegalArgumentException("Which one? " + String.join(", ", found.subList(0, Math.min(5, found.size()))));
        return begin(exact.orElse(found.getFirst()));
    }

    private String begin(Chapters set) {
        if (!profile()) return "Your profile is not known yet, try again in a moment";
        if (book.known(set) && book.finished(set)) return set.name() + " is done";
        book.follow(set);
        settle();
        return "";
    }

    private String begin(String quest) {
        if (!profile()) return "Your profile is not known yet, try again in a moment";
        if (book.completed(quest) && book.logged(quest).isEmpty()) return quest + " is done";
        onStep = false;
        book.follow(quest);
        values.get(SkyblockValues.OBJECTIVE).ifPresent(this::objective);
        settle();
        return "";
    }

    private void next() {
        var set = book.following();
        var task = now == null ? null : now.task();
        if (set == null || task == null) return;
        for (var chapter : set.list()) if (chapter.tasks().contains(task)) book.tick(set, chapter, task, Proof.HAND);
        settle();
    }

    /** The way out when the page of a chapter does not help: its tasks one by one. */
    private boolean unread() {
        if (!book.unread()) return false;
        show();
        return true;
    }

    private boolean skip() {
        if (now != null && now.task() == null && unread()) return true;
        var set = book.following();
        boolean other = set != null && book.skip(set, island());
        show();
        return other;
    }

    private void stop() {
        book.stop();
        show();
    }

    private void open() {
        if (screen != null) return;
        list = new QuestList(book, new QuestList.Host() {
            @Override public String here() { return island(); }
            @Override public void follow(Chapters set) { begin(set); }
            @Override public void follow(String quest) { begin(quest); }
            @Override public void pick(Chapters set, Task task) {
                book.pick(set, task);
                settle();
            }
            @Override public void next() { Quests.this.next(); }
            @Override public void skip() { Quests.this.skip(); }
            @Override public void stop() { Quests.this.stop(); }
            @Override public void close() { closeList(); }
            @Override public void closed() {
                screen = null;
                list = null;
            }
        });
        context.service(ClientMenus.class).open(context.featureId(), list)
                .ifPresentOrElse(handle -> screen = handle, () -> list = null);
    }

    private void closeList() {
        if (screen != null) screen.close();
        screen = null;
        list = null;
    }
}
