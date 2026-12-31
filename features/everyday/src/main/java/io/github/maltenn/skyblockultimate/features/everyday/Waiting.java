package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers.Place;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.SessionCard;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.WaitingRows.Group;
import io.github.maltenn.skyblockultimate.features.everyday.WaitingRows.Row;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The first moments of a session: one card with what is ready to claim, what stands idle and which dailies are open.
 * It comes after a real absence only, half an hour by default: a warp, a crash, Limbo or a look into the lobby are
 * shorter, and somebody back from those knows. {@code /sbu today} shows it at any time, then also with what still runs.
 * While it stands, the notices of the same things stay silent ({@link SessionCard}).
 */
@RegisterFeature(id = "everyday.waiting")
public final class Waiting implements Feature {
    private static final String ID = "everyday.waiting";
    public static final Setting<Long> AWAY = Setting.wholeNumber(ID + ".away_minutes", 30, 5, 1440);
    public static final Setting<Long> SECONDS = Setting.wholeNumber(ID + ".seconds", 20, 10, 600);
    public static final Setting<Boolean> READY = Setting.toggle(ID + ".ready", true);
    public static final Setting<Boolean> IDLE = Setting.toggle(ID + ".idle", true);
    public static final Setting<Boolean> TODAY = Setting.toggle(ID + ".today", true);

    private static final ValueKey<Card> CARD = ValueKey.of("everyday.waiting_card", Card.class);
    private static final ValueKey<Boolean> SHOW = ValueKey.of("everyday.waiting_shown", Boolean.class);
    private static final int MOST = 3, MOST_ASKED = 12;
    /** The other features read their saved state, and the sidebar says whose island it is. */
    private static final long SETTLE = 5_000;
    private static final long PROFILE_WAIT = 15_000;
    /** Nothing by then: nothing waits. */
    private static final long NOTHING = 30_000;
    /** Never on screen for this long, as with the HUD hidden: the moment is over. */
    private static final long UNSEEN = 600_000;
    /**
     * Ticks between two notes that the player is here. Counted in ticks: a PC that wakes up still plays a few before
     * the connection is lost, and those must not hide that it slept.
     */
    private static final int NOTE = 1_200;
    /** On somebody else's island this long, the notices do not wait for the card any more. */
    private static final long VISIT = 300_000;
    /** An absence whose card was not on screen yet: the next login still gets it. */
    private static final String OWED = "owed";
    private static final long JUMP = 60_000;
    /** A warp from here ends a run or a paid visit. */
    private static final Set<String> BUSY = Set.of("dungeon", "kuudras_hollow", "the_rift", "glacite_mineshafts");

    /**
     * @param asked whether the player asked for it: then no line says how to see the rest
     * @param go the warp for the first row that has one, and {@code key} what sends it, both empty while none is bound
     */
    record Card(List<Row> rows, int more, boolean asked, String go, String key) {
        Element draw() {
            List<Element> lines = new ArrayList<>();
            boolean running = false;
            for (Row row : rows) {
                if (row.group() == Group.RUNNING && !running) {
                    running = true;
                    if (!lines.isEmpty()) lines.add(Ui.hint("Before you leave"));
                }
                lines.add(row.draw());
            }
            if (more > 0) lines.add(Ui.hint("+" + more + " more" + (asked ? "" : " · /sbu today")));
            // Without a key there is nothing to press, and a bare command only takes room.
            if (!key.isEmpty()) lines.add(Element.row(Ui.LABEL_GAP, Ui.line(go), Ui.chip(key, Tone.ACCENT)));
            // One element, so that the card is not folded: it stands for a moment and is there to be read.
            return lines.isEmpty() ? Element.EMPTY
                    : Ui.card(Ui.header("Waiting for you"), List.of(Element.column(Ui.ROW_GAP, lines)));
        }
    }

    private enum Phase { DONE, PENDING, SHOWN }

    /** Where the card of this profile stands. A warp in its minute goes on with it. */
    private static final class Visit {
        private Phase phase = Phase.DONE;
        /** When the phase began, and when the card was first on screen. */
        private long since, seen;
        /** Since when the player is on somebody else's island while the card waits, or 0. */
        private long guest;
        private boolean asked;
        /** The news it stood for last. It still does while the features start again after a warp. */
        private Set<String> news = Set.of();
        /** The new mayor it names, also after that was noted as told. */
        private TermNews.Standing term;

        private void go(Phase next, long now) {
            phase = next;
            since = now;
            seen = 0;
            guest = 0;
            if (next != Phase.SHOWN) term = null;
        }
    }

    private static final Kept<Visit> VISITS = new Kept<>(Visit::new);

    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Tracker tracker, terms;
    /** How often each skill gained XP since the last island change. */
    private final Map<String, Integer> gains = new HashMap<>();
    private Hud hud;
    private Alerts alerts;
    private SessionCard session;
    private HelpOffers.Handle help;
    private ValuePublisher<Card> card;
    private ValuePublisher<Boolean> show;
    private WaitingHabits habits;
    /** The profile this feature has looked at, or null between two islands. */
    private String profile;
    private long settledAt, decideUntil;
    private int ticks;
    private long lastTick;
    private boolean visible;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        hud = context.service(Hud.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(Id.of(ID));
        terms = TermNews.tracker(context);
        session = SessionCard.of(context);
        gains.clear();
        context.on(SkillXpGained.class, this::skill);
        help = context.own(context.service(HelpOffers.class).open(context.featureId()));
        card = context.own(values.publish(CARD));
        show = context.own(values.publish(SHOW));
        for (Setting<?> setting : List.of(AWAY, SECONDS, READY, IDLE, TODAY)) settings.get(setting);
        habits = new WaitingHabits("");
        profile = null;
        visible = false;
        ticks = 0;
        VISITS.open(context);
        context.own(hud.add(HudWidget.builder(ID).name("Waiting for you")
                .placement(Placement.below(Id.of("everyday.mayor"), 4))
                .show(Show.WHEN_ACTIVE).happening(r -> r.get(SHOW).orElse(false))
                .content(r -> r.get(CARD).map(Card::draw).orElse(Element.EMPTY))
                .preview(CARD, sample()).preview(SHOW, true)
                .build(), now -> visible = now));
        var enabled = Setting.toggle(ID + ".enabled", true);
        context.own(() -> {
            if (!settings.get(enabled)) finishNotices();
        });
        deciding();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(this::identify, this::between)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);

        var triggers = context.service(Triggers.class);
        context.own(triggers.listen(Id.of("items.experiment_claimed"), fields -> {
            if ("superpairs".equals(fields.get("task"))) did("experiments");
        }));
        context.own(triggers.listen(Id.of("mining.puzzler_mined"), fields -> did("puzzler")));
        context.own(triggers.listen(Id.of("combat.crimson_quest_claimed"), fields -> did("factions")));
        context.own(context.service(ModCommands.class).add(context.featureId(), "today", this::command));
        context.scheduler().every(20, this::tick);
    }

    private static Card sample() {
        return new Card(List.of(new Row(Group.READY, "", "Auctions", "3 to collect · 12.4M", Place.HUB),
                new Row(Group.READY, "", "Forge", "2 items ready", Place.FORGE),
                new Row(Group.IDLE, "", "Composter", "Empty", Place.GARDEN)), 2, false, "", "");
    }

    private void between() {
        profile = null;
        help.clear();
        card.clear();
        show.set(false);
        deciding();
    }

    /** Saved news of the last profile is read before the profile is known, so their notices wait for it, but not for long. */
    private void deciding() {
        decideUntil = clock.millis() + PROFILE_WAIT;
        session.deciding();
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        profile = id;
        session.resume(id);
        long now = clock.millis();
        settledAt = now + SETTLE;
        ticks = 0;
        lastTick = now;
        habits = new WaitingHabits(tracker.label("habits").orElse(""));
        Visit visit = VISITS.of(values);
        // Without a note this is the first time with the card, which is no absence.
        long away = tracker.label("seen").flatMap(SavedNumbers::whole).map(seen -> now / 1000 - seen).orElse(0L);
        boolean owed = visit.phase == Phase.DONE && tracker.label(OWED).isPresent();
        if ((away >= settings.get(AWAY) * 60 || owed) && !alpha() && tracker.label("hidden").isEmpty()) {
            visit.asked = false;
            visit.go(Phase.PENDING, now);
            tracker.setLabel(OWED, "1");
        }
        here(now);
        if (visit.phase == Phase.SHOWN) session.withholds(visit.news);
        else if (visit.phase == Phase.PENDING) withhold(visit);
        else session.finish();
    }

    private void here(long now) {
        tracker.setLabel("seen", Long.toString(now / 1000));
    }

    private boolean alpha() {
        return values.get(SkyblockValues.ALPHA).orElse(false);
    }

    /** One mob on the way is no habit. */
    private void skill(SkillXpGained gained) {
        String skill = gained.skill().toLowerCase(Locale.ROOT);
        if (!TermNews.HABITS.contains(skill) || gains.merge(skill, 1, Integer::sum) < (skill.equals("fishing") ? 10 : 50)) return;
        gains.remove(skill);
        did(skill);
    }

    private void did(String what) {
        if (profile == null) return;
        habits.doneNow(what, now());
        tracker.setLabel("habits", habits.encode());
    }

    private long now() {
        return clock.millis() / 1000;
    }

    private List<Row> rows(boolean asked) {
        return WaitingRows.of(values, habits, now(), asked || settings.get(READY), asked || settings.get(IDLE),
                asked || settings.get(TODAY), term(asked), asked);
    }

    /** The new mayor nobody told this profile of. On request also one it knows. */
    private TermNews.Standing term(boolean asked) {
        var told = VISITS.of(values).term;
        if (told != null) return told;
        return values.get(TermNews.STANDING).filter(term -> asked || term.fresh() && TermNews.untold(terms, term)).orElse(null);
    }

    private void told(Visit visit) {
        if (visit.term != null) return;
        var term = term(false);
        if (term == null) return;
        visit.term = term;
        TermNews.told(values, terms, term);
    }

    private void tick() {
        long now = clock.millis();
        if (profile == null) {
            if (now >= decideUntil) session.carries(Set.of());
            return;
        }
        long passed = now - lastTick;
        if (passed > JUMP) ticks = 0;
        lastTick = now;
        if (++ticks % (NOTE / 20) == 0) here(now);
        values.get(InFight.WHAT).map(what -> what.equals(InFight.DUNGEON) ? "dungeons" : what.equals(InFight.SLAYER) ? "slayer" : "")
                .filter(what -> !what.isEmpty() && habits.did(what, now / 1000))
                .ifPresent(what -> tracker.setLabel("habits", habits.encode()));
        if (WaitingRows.learn(values, habits, now / 1000)) tracker.setLabel("habits", habits.encode());
        // The HUD knows it from its first frame on, which can be after the first notices of the next login.
        boolean hidden = !hud.switchedOn(Id.of(ID));
        if (hidden != tracker.label("hidden").isPresent()) {
            if (hidden) tracker.setLabel("hidden", "1");
            else tracker.removeLabel("hidden");
        }
        Visit visit = VISITS.of(values);
        if (visit.phase == Phase.DONE) return;
        if (alpha() || !visit.asked && hidden) {
            end(visit, now);
            return;
        }
        // It can wait for a fight, and on another player's island the menus are the owner's.
        boolean later = !visit.asked && (InFight.now(values) || values.get(SkyblockValues.GUEST).orElse(false));
        List<Row> rows = rows(visit.asked);
        if (visit.phase == Phase.PENDING) {
            if (later) visit.since = now;
            if (!later || InFight.now(values)) visit.guest = 0;
            else if (visit.guest == 0) visit.guest = now;
            withhold(visit);
            if (now - visit.since < SETTLE) return;
            if (rows.isEmpty()) {
                if (now - visit.since >= NOTHING) end(visit, now);
                return;
            }
            visit.go(Phase.SHOWN, now);
        } else if (rows.isEmpty() && !visit.asked && now >= settledAt) {
            end(visit, now); // all of it is done
            return;
        }
        if (visible && visit.seen == 0) {
            visit.seen = now;
            tracker.removeLabel(OWED);
        }
        // Under "+2 more" nobody has read it.
        if (visible && visit.news.contains(SessionCard.MAYOR) && rows.stream().limit(shown(visit, rows))
                .anyMatch(row -> row.news().equals(SessionCard.MAYOR))) told(visit);
        if (later && visit.seen == 0) {
            // Nobody has seen it yet: it waits for its moment again, with the same limits as before.
            visit.go(Phase.PENDING, now);
            withhold(visit);
            hide();
            return;
        }
        // Its minute goes on after the fight: what gets ready meanwhile is told by the card alone. A visit has no end
        // in sight, so there the minute runs out.
        if (InFight.now(values) && later) visit.seen = Math.min(now, visit.seen + passed);
        if (visit.seen > 0 ? now - visit.seen >= settings.get(SECONDS) * 1000 : now - visit.since >= UNSEEN) {
            end(visit, now);
            return;
        }
        visit.news = rows.stream().map(Row::news).filter(news -> !news.isEmpty())
                .collect(Collectors.toCollection(java.util.HashSet::new));
        if (later) {
            // What it cannot tell before its minute is over still comes as a notice.
            session.withholds(visit.news);
            hide();
            return;
        }
        // A mayor in none of the rows on the card is told in its own line, or a busy player would never hear of it.
        if (rows.stream().limit(shown(visit, rows)).noneMatch(row -> row.news().equals(SessionCard.MAYOR))) {
            visit.news.remove(SessionCard.MAYOR);
        }
        session.carries(visit.news);
        draw(visit, rows);
    }

    private void hide() {
        help.clear();
        card.clear();
        show.set(false);
    }

    private void end(Visit visit, long now) {
        visit.go(Phase.DONE, now);
        visit.asked = false;
        tracker.removeLabel(OWED);
        finishNotices();
        hide();
    }

    /** A second warp cancelled the original notice. Only tell what is still ready on this profile. */
    private void finishNotices() {
        Set<String> missed = session.finish();
        if (missed.isEmpty() || profile == null || alpha()) return;
        for (Row row : WaitingRows.of(values, habits, now(), true, false, false, term(false), false)) {
            if (!missed.contains(row.news())) continue;
            if (row.news().equals(SessionCard.MAYOR)) TermNews.say(values, alerts, terms, term(false));
            else alerts.notice("minecraft:chest", row.label() + " · " + row.value(), 4);
        }
    }

    /** Before it shows, the card stands for all it can tell. */
    private void withhold(Visit visit) {
        visit.news = settings.get(READY) && hud.switchedOn(Id.of(ID))
                && (visit.guest == 0 || clock.millis() - visit.guest < VISIT) ? WaitingRows.news() : Set.of();
        session.withholds(visit.news);
    }

    private static int shown(Visit visit, List<Row> rows) {
        return Ui.shown(rows.size(), visit.asked ? MOST_ASKED : MOST);
    }

    private void draw(Visit visit, List<Row> rows) {
        List<Row> all = new ArrayList<>(rows);
        if (visit.asked) all.addAll(WaitingRows.running(values));
        List<Row> shown = List.copyOf(all.subList(0, shown(visit, all)));
        Place place = shown.stream().map(Row::place).filter(this::helps).findFirst().orElse(null);
        String go = "", key = "";
        if (place == null) {
            help.clear();
        } else {
            var errand = new HelpOffers.Warp(place);
            if (help.set(errand, "", 10_000)) {
                key = help.key().orElse("");
                if (!key.isEmpty()) go = errand.button();
            }
        }
        card.set(new Card(shown, all.size() - shown.size(), visit.asked, go, key));
        show.set(!shown.isEmpty());
    }

    /** The words of the warps, as the help key sends them. */
    private static final Map<Place, String> WARPS = Map.of(Place.HUB, "hub", Place.FORGE, "forge", Place.GARDEN, "garden",
            Place.HOME, "home", Place.ELIZABETH, "elizabeth", Place.DUNGEON_HUB, "dungeon_hub");
    private static final Map<Place, String> ISLANDS = Map.of(Place.HUB, "hub", Place.FORGE, "dwarven_mines",
            Place.GARDEN, "garden", Place.HOME, "private_island", Place.ELIZABETH, "hub", Place.DUNGEON_HUB, "dungeon_hub");

    private boolean helps(Place place) {
        if (place == null) return false;
        String island = values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
        boolean own = !values.get(SkyblockValues.GUEST).orElse(false);
        return !island.isEmpty() && !BUSY.contains(island) && !(own && island.equals(ISLANDS.get(place)))
                && values.get(SkyblockValues.WARP_ACCESS).flatMap(access -> access.unlocked(WARPS.get(place))).orElse(true);
    }

    private String command(String input) {
        if (!input.isEmpty()) throw new IllegalArgumentException("Type /sbu today alone");
        if (profile == null) throw new IllegalArgumentException("Your profile is not known yet, try again in a moment");
        if (alpha()) throw new IllegalArgumentException("Not on the Alpha network");
        long now = clock.millis();
        Visit visit = VISITS.of(values);
        if (visit.asked && visit.phase == Phase.SHOWN) {
            end(visit, now);
            return "";
        }
        List<Row> rows = new ArrayList<>(rows(true));
        rows.addAll(WaitingRows.running(values));
        if (rows.isEmpty()) return "Nothing is waiting for you";
        if (!hud.switchedOn(Id.of(ID))) {
            values.get(TermNews.STANDING).filter(TermNews.Standing::fresh).ifPresent(term -> TermNews.told(values, terms, term));
            return rows.stream().map(row -> (row.label() + " " + row.value()).strip()).collect(Collectors.joining(" · "));
        }
        visit.asked = true;
        visit.go(Phase.SHOWN, now);
        tick();
        return "";
    }
}
