package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "everyday.carnival", islands = {"hub"})
public final class Carnival implements Feature {
    private static final String ID = "everyday.carnival";
    static final ValueKey<Boolean> PERK = ValueKey.of("mayor.perk.chivalrous_carnival.active", Boolean.class);
    public static final Setting<Boolean> SHOW_CARD = Setting.toggle(ID + ".card", true);
    public static final Setting<Boolean> SHOW_GOALS = Setting.toggle(ID + ".goals", true);
    public static final Setting<Boolean> SHOW_GOAL_LINE = Setting.toggle(ID + ".goal_line", true).more();
    public static final Setting<Boolean> SHOW_TICKETS = Setting.toggle(ID + ".tickets", true).more();
    public static final Setting<Boolean> SHOW_SOUND = Setting.toggle(ID + ".sound", false);
    public static final Setting<Boolean> SHOW_FRUIT_SOLVER = Setting.toggle(ID + ".fruit_solver", true);
    public static final Setting<Boolean> SHOW_FRUIT_LABELS = Setting.toggle(ID + ".fruit_labels", true).more();
    public static final Setting<Boolean> SHOW_FISH = Setting.toggle(ID + ".fish", true);
    public static final Setting<Boolean> SHOW_SHOOTOUT = Setting.toggle(ID + ".shootout", true);
    public static final Setting<Long> RESULT = Setting.wholeNumber(ID + ".result_seconds", 8, 0, 30);
    public static final Setting<Long> BOARDS = Setting.wholeNumber(ID + ".solver_boards", 4000, 500, 20000).onlyIf(SHOW_FRUIT_SOLVER);

    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("carnival.active", Boolean.class);
    public static final ValueKey<String> GAME = ValueKey.of("carnival.game", String.class);
    public static final ValueKey<Long> SCORE = ValueKey.of("carnival.score", Long.class);
    public static final ValueKey<Long> TOKENS_EARNED = ValueKey.of("carnival.tokens_earned", Long.class);
    public static final ValueKey<Long> TIME_LEFT = ValueKey.of("carnival.time_left", Long.class);
    public static final ValueKey<Long> TOKENS = ValueKey.of("carnival.tokens", Long.class);
    /** Average over the last games on this profile, for turning a price into games. */
    public static final ValueKey<Long> TOKENS_PER_GAME = ValueKey.of("carnival.tokens_per_game", Long.class);
    public static final ValueKey<Boolean> TICKETS_CLAIMED_TODAY = ValueKey.of("carnival.tickets_claimed_today", Boolean.class);
    public static final ValueKey<Long> GOALS_LEFT = ValueKey.of("carnival.goals_left", Long.class);
    public static final ValueKey<Long> BEST = ValueKey.of("carnival.best", Long.class);
    public static final ValueKey<Element> CARD = ValueKey.of("carnival.card", Element.class);
    public static final ValueKey<Boolean> RECENT = ValueKey.of("carnival.recent", Boolean.class);
    public static final ValueKey<Element> DETAILS = ValueKey.of("carnival.details", Element.class);

    private FeatureContext context;
    private Values values;
    private Settings settings;
    private SkyblockState sky;
    private Tracker tracker;
    private InstantSource clock;
    private Mobs mobs;
    private PlayerPosition player;
    private WorldShapes.Handle marks;
    private final List<Subscription> reads = new ArrayList<>();
    private final List<Subscription> listeners = new ArrayList<>();
    private final CarnivalRun run = new CarnivalRun();
    private CarnivalBook book;
    private boolean active, inside, baseline, identified, record;
    private long today;
    private int finished;
    private CarnivalGame watching;
    private FruitBoard board;
    private FruitSolver.Result advice;
    private FishMarks fish;
    private ShootoutMarks shoot;
    private int solved;
    private List<Shape> previous = List.of();
    private List<HeadStand> heads;
    private long lastSecond;
    private List<NameTag> tags;
    private List<BodySeen> bodies;
    private List<BlockSeen> blocks;
    private long redrawAt;

    private ValuePublisher<Boolean> activeValue;
    private ValuePublisher<String> game;
    private ValuePublisher<Long> score;
    private ValuePublisher<Long> tokens_earned;
    private ValuePublisher<Long> time_left;
    private ValuePublisher<Long> tokens;
    private ValuePublisher<Long> tokensPerGame;
    private TokenRate rate = new TokenRate();
    private ValuePublisher<Boolean> tickets_claimed_today;
    private ValuePublisher<Long> goals_left;
    private ValuePublisher<Long> best;
    private ValuePublisher<Element> card;
    private ValuePublisher<Boolean> recent;
    private ValuePublisher<Element> details;

    @Override
    public void activate(FeatureContext ctx) {
        MayorPerks.READING.join(ctx);
        context = ctx;
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        sky = ctx.service(SkyblockState.class);
        clock = ctx.service(InstantSource.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        mobs = ctx.service(Mobs.class);
        player = ctx.service(PlayerPosition.class);
        marks = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        marks.category(MarkerLook.HELPERS);
        marks.living();
        activeValue = ctx.own(values.publish(ACTIVE));
        game = ctx.own(values.publish(GAME));
        score = ctx.own(values.publish(SCORE));
        tokens_earned = ctx.own(values.publish(TOKENS_EARNED));
        time_left = ctx.own(values.publish(TIME_LEFT));
        tokens = ctx.own(values.publish(TOKENS));
        tokensPerGame = ctx.own(values.publish(TOKENS_PER_GAME));
        tickets_claimed_today = ctx.own(values.publish(TICKETS_CLAIMED_TODAY));
        goals_left = ctx.own(values.publish(GOALS_LEFT));
        best = ctx.own(values.publish(BEST));
        card = ctx.own(values.publish(CARD));
        recent = ctx.own(values.publish(RECENT));
        details = ctx.own(values.publish(DETAILS));
        ctx.own(ctx.service(Hud.class).add(HudWidget.builder(ID).name("Carnival")
                .placement(Placement.below(Id.of("everyday.spooky"), 4)).rows(2).show(Show.WHEN_ACTIVE)
                .activity(GAME, RECENT).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(HudWidget.EXPANDED).orElse(false)
                        ? v.get(DETAILS).orElse(v.get(CARD).orElse(Element.EMPTY)) : v.get(CARD).orElse(Element.EMPTY))
                .preview(CARD, Ui.card("Zombie Shootout", Ui.row("Score", "2,300 · 23 tokens"),
                        Ui.row("Kills", "41 · 82% hit"))).build()));
        ctx.own((Subscription) this::stop);
        ctx.on(ProfileChanged.class, e -> { if (e.previous().isPresent()) reset(false); });
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> reset(id.isPresent())));
        ctx.own(values.observe(PERK, ignored -> gate()));
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> gate()));
        // Area is republished after a warp even when the identical sidebar is deduplicated.
        ctx.on(AreaChanged.class, e -> {
            if (active && baseline && e.previous().isEmpty()) {
                ctx.scheduler().after(1, () -> { if (active && baseline) sidebar(); });
            }
        });
        ctx.on(SidebarChanged.class, e -> { if (active) sidebar(); });
        ctx.on(MenuChanged.class, e -> { if (active) menu(); });
        ctx.scheduler().every(2, this::tick);
        for (var toggle : List.of(SHOW_CARD, SHOW_GOALS, SHOW_FRUIT_SOLVER, SHOW_FRUIT_LABELS, SHOW_FISH, SHOW_SHOOTOUT)) {
            ctx.own(settings.onChange(toggle, ignored -> { if (inside) { solved = -1; watch(); publish(); } }));
        }
        ctx.own(settings.onChange(BOARDS, ignored -> solved = -1));
        ctx.own(settings.onChange(RESULT, ignored -> { if (inside) publish(); }));
        active = false;
        gate();
    }

    private void gate() {
        boolean on = values.get(PERK).orElse(false) && Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("hub");
        if (active == on) return;
        if (!on) { stop(); publish(); return; }
        active = true;
        var chat = context.service(ChatPatterns.class);
        for (var p : CarnivalPatterns.ALL) if (p.key().value().startsWith("chat.")) {
            if (p == CarnivalPatterns.GOAL || p == CarnivalPatterns.GOALS_COMPLETE
                    || p == CarnivalPatterns.GAME_COMPLETE) continue;
            listeners.add(chat.on(context.featureId(), p, this::chat));
        }
        // These multi-prefix messages have no selective common anchor for ChatPatterns.
        listeners.add(context.on(ChatReceived.class, e -> {
            if (!inside) return;
            String text = e.text();
            if (text.startsWith(" ") || text.startsWith("Play ") || text.startsWith("Reach ")
                    || text.startsWith("Dig ") || text.startsWith("Catch ") || text.startsWith("Shoot ")) {
                match(CarnivalPatterns.GOAL, text);
            }
            if (text.endsWith(" game complete")) match(CarnivalPatterns.GAME_COMPLETE, text);
            if (text.endsWith("CARNIVAL GOALS COMPLETE")) match(CarnivalPatterns.GOALS_COMPLETE, text);
        }));
        reset(values.get(SkyblockValues.PROFILE_ID).isPresent());
    }

    private void match(TextPattern pattern, String line) {
        var m = pattern.compiled().matcher(line);
        if (m.matches()) chat(new TextMatch(pattern, line, m));
    }

    private void stop() {
        active = inside = false;
        run.leave();
        closeReads();
        listeners.forEach(Subscription::close);
        listeners.clear();
    }

    private void reset(boolean known) {
        if (!active) return;
        run.leave();
        closeReads();
        identified = known;
        book = CarnivalBook.decode(known ? tracker.label("carnival").orElse("") : "");
        rate = TokenRate.decode(known ? tracker.label("token_rate").orElse("") : "");
        calendar();
        baseline = true;
        inside = false;
        sidebar();
        menu();
    }

    private void calendar() {
        today = CarnivalBook.day(clock.millis());
        int year = SkyblockCalendar.at(clock.instant()).year();
        if (year != book.goals.year) {
            book.goals.year(year);
            save();
        }
    }

    private void save() {
        if (identified) tracker.setLabel("carnival", book.encode());
    }

    private void sidebar() {
        var area = values.get(SkyblockValues.AREA);
        boolean quiet = baseline;
        if (area.isPresent()) baseline = false;
        boolean was = inside;
        inside = area.filter("Carnival"::equals).isPresent();
        if (!inside) {
            if (was) { run.leave(); closeReads(); publish(); }
            return;
        }
        calendar();
        if (!was && !quiet && identified && book.remind(today)) {
            save();
            if (settings.get(SHOW_TICKETS)) line("Daily Carnival Tickets: claim them at the Carnival Leader");
            fire("tickets_ready", Map.of());
        }
        if (run.sidebar(sky.sidebar().lines(), clock.millis())) started(quiet);
        publish();
    }

    private void menu() {
        calendar();
        if (sky.menu().filter(book.goals::menu).isPresent()) save();
        publish();
    }

    private void chat(TextMatch m) {
        if (!inside) return;
        calendar();
        var p = m.pattern().key();
        for (var g : CarnivalGame.values()) if (g.start != null && p.equals(g.start.key())) {
            run.start(g, clock.millis());
            started(false);
            publish();
            return;
        }
        if (p.equals(CarnivalPatterns.TICKETS_ALREADY.key()) || p.equals(CarnivalPatterns.TICKETS_CLAIMED.key())) {
            book.claimed = today;
            save();
        } else if (p.equals(CarnivalPatterns.END.key()) || p.equals(CarnivalPatterns.GAME_COMPLETE.key())) {
            if (run.end(CarnivalGame.named(m.group("game")), clock.millis())) ended();
        } else if (p.equals(CarnivalPatterns.GOALS_COMPLETE.key())) {
            book.goals.done.addAll(EnumSet.allOf(CarnivalGoals.Goal.class));
            save();
        } else if (p.equals(CarnivalPatterns.GOAL.key())) {
            var goal = book.goals.complete(m.group("goal"));
            if (goal == null) return;
            save();
            if (run.playing() && goal.game == run.game) {
                finished++;
                if (settings.get(SHOW_GOAL_LINE)) line("Goal done: " + goal.label());
            }
            fire("goal_done", Map.of("goal",goal.label(),"game",goal.game.title));
        } else if (run.playing() && run.game == CarnivalGame.FRUIT) {
            if (p.equals(CarnivalPatterns.FRUIT_MINES.key())) board.clue((int)m.number("bombs"),null);
            if (p.equals(CarnivalPatterns.FRUIT_NONE.key())) board.clue(-1,null);
            if (p.equals(CarnivalPatterns.FRUIT_TREASURE.key())) board.clue(-1,FruitBoard.Fruit.valueOf(m.group("fruit")));
        }
        publish();
    }

    private void fire(String name, Map<String,Object> fields) {
        context.service(Triggers.class).fire(Id.of("carnival." + name), fields);
    }

    private void line(String text) {
        var alerts = context.service(Alerts.class);
        alerts.line(text, 3);
        if (settings.get(SHOW_SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void started(boolean quiet) {
        closeReads();
        board = new FruitBoard();
        advice = null;
        fish = new FishMarks();
        shoot = new ShootoutMarks();
        finished = 0;
        record = false;
        watch();
        if (!quiet) fire("game_started", Map.of("game",run.game.title));
    }

    private void ended() {
        closeReads();
        record = book.finish(run.game,run.score);
        rate.add(run.earned());
        if (identified) tracker.setLabel("token_rate", rate.encode());
        save();
        fire("game_ended", Map.of("game",run.game.title,"score",run.score,"tokens",run.earned(),"best",record));
    }

    private void closeReads() {
        reads.forEach(Subscription::close);
        reads.clear();
        watching = null;
        heads = null;
        tags = null;
        blocks = null;
        bodies = null;
        redrawAt = 0;
        solved = -1;
        if (!previous.isEmpty()) marks.set(List.of());
        previous = List.of();
    }

    private void watch() {
        CarnivalGame next = run.playing() ? run.game : null;
        if (next == CarnivalGame.FRUIT && !settings.get(SHOW_FRUIT_SOLVER) && !settings.get(SHOW_FRUIT_LABELS)
                && !settings.get(SHOW_GOALS) && !settings.get(SHOW_CARD)) next = null;
        if (next == CarnivalGame.FISH && !settings.get(SHOW_FISH)) next = null;
        if (next == CarnivalGame.SHOOT && !settings.get(SHOW_SHOOTOUT)) next = null;
        if (next == watching) return;
        closeReads();
        if (next == null) return;
        watching = next;
        reads.add(mobs.need());
        if (next == CarnivalGame.FRUIT) {
            reads.add(context.service(BlockChanges.class).watch(Set.of("minecraft:sand")));
            reads.add(context.on(BlockChanged.class, board::change));
        } else if (next == CarnivalGame.SHOOT) {
            reads.add(mobs.watchBodies(Set.of("minecraft:zombie")));
            reads.add(mobs.watchBlocks(Set.of("minecraft:redstone_lamp"),24,10));
        }
    }

    private void tick() {
        if (!inside) return;
        long now = clock.millis();
        if (now/1000 != lastSecond) {
            lastSecond = now/1000;
            long day = today;
            int year = book.goals.year;
            calendar();
            if (year != book.goals.year || day != today) publish();
        }
        if (run.timeout(now)) { ended(); publish(); }
        if (!run.playing()) {
            if (run.state == CarnivalRun.State.ENDED && now-run.endedAt >= settings.get(RESULT)*1000) {
                run.state = CarnivalRun.State.IDLE;
                publish();
            }
            return;
        }
        if (watching == null) return;
        List<Shape> next;
        if (watching == CarnivalGame.FRUIT) {
            if (tags != mobs.nameTags()) {
                tags = mobs.nameTags();
                for (var tag : tags) board.reveal(tag.position(), tag.text());
            }
            if (solved == board.revision) return;
            solved = board.revision;
            advice = settings.get(SHOW_FRUIT_SOLVER) ? FruitSolver.solve(board,settings.get(BOARDS)) : null;
            next = board.shapes(advice,settings.get(SHOW_FRUIT_LABELS));
            publish();
        } else if (watching == CarnivalGame.FISH) {
            if (heads == mobs.heads()) return;
            heads = mobs.heads();
            int count = fish.count();
            next = fish.shapes(heads);
            if (count != fish.count()) publish();
        } else {
            if (now < redrawAt && bodies == mobs.bodies() && blocks == mobs.blocks()) return;
            bodies = mobs.bodies();
            blocks = mobs.blocks();
            int lamps = shoot.earlyExtinctions;
            next = player.feet().map(p -> shoot.shapes(now,p,bodies,mobs::bodyArmor,mobs::blockLit))
                    .orElse(List.of());
            redrawAt = shoot.nextChange;
            if (lamps != shoot.earlyExtinctions) publish();
        }
        if (!previous.equals(next)) marks.set(next);
        previous = next;
    }

    private static void positive(ValuePublisher<Long> out, long n) {
        if (n > 0) out.set(n);
        else out.clear();
    }

    private void publish() {
        if (active) activeValue.set(true); else activeValue.clear();
        boolean playing = inside && run.playing();
        boolean tail = inside && run.state == CarnivalRun.State.ENDED && clock.millis()-run.endedAt < settings.get(RESULT)*1000;
        if (playing) game.set(run.game.title); else game.clear();
        if (tail) recent.set(true); else recent.clear();
        positive(score, playing || tail ? run.score : 0);
        positive(tokens_earned, playing || tail ? run.earned() : 0);
        positive(time_left, playing ? run.time : 0);
        positive(tokens, inside ? run.tokens : 0);
        positive(tokensPerGame, active ? rate.perGame() : 0);
        positive(best, playing || tail ? book.best.getOrDefault(run.game,0L) : 0);
        positive(goals_left, active && book.goals.read ? 15-book.goals.done.size() : 0);
        if (inside && identified) tickets_claimed_today.set(book.claimed == today); else tickets_claimed_today.clear();
        if ((!playing && !tail) || !settings.get(SHOW_CARD) || sky.menu().isPresent()) {
            card.clear();
            details.clear();
            return;
        }
        var view = new CarnivalCard(run,book,board,advice,fish,shoot,finished,record,settings.get(SHOW_GOALS),today);
        card.set(view.content(false));
        details.set(view.content(true));
    }
}
