package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.SessionCard;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.GuidePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.XpTasks;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Ike pays once for each of the 25 mob types. Remembers from his list which are still open, marks them on mobs
 * ({@link MobTypes} writes the tag), says when a kill was a new one and what waits to be claimed. Everything begins with
 * a list that could be read, and ends when SkyBlock Leveling says that all are collected.
 */
@RegisterFeature(id = "combat.new_mob_types")
public final class NewMobTypes implements Feature {
    private static final String PREFIX = "combat.new_mob_types.";
    public static final Setting<Boolean> MARKS = Setting.toggle(PREFIX + "marks", true).onlyIf(MobTypes.TAGS);
    public static final Setting<Boolean> REMINDER = Setting.toggle(PREFIX + "reminder", true);

    /** Ids of the open types while they are to be marked. */
    static final ValueKey<String> OPEN = ValueKey.of("combat.mob_types_open", String.class);
    static final ValueKey<Long> WAITING = ValueKey.of("combat.mob_types_waiting", Long.class);
    /** VERIFIED (live recording 2026-12-14): 1 XP for each type and 10 for all of them, 35 in all. */
    private static final String TASK = "Collect Mob Types";
    private static final Set<String> CALM = Set.of("private_island", "hub", "spiders_den");
    private static final int ARRIVAL_TICKS = 120;
    private static final int ROWS = 6;
    /** The Combat level from which nobody needs to be told of Ike. */
    private static final int VETERAN = 15;
    /** Label of a profile whose list showed, with something proven, that gray dye stands for an open type. */
    private static final String PROVEN = "proven";
    /** Profiles that were reminded since the game started. */
    private static final AcrossWarps<Set<String>> TOLD = new AcrossWarps<>(HashSet::new);

    private static final String SKILLS = "Skills";
    private final TitleMatch title = new TitleMatch(NewMobTypePatterns.MENU);
    private final TypeBook book = new TypeBook();
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private SkyblockState state;
    private Tracker tracker;
    private Scheduler scheduler;
    private SessionCard session;
    private MenuPanels panels;
    private Mobs mobs;
    private Subscription need;
    private Subscription soon;
    private ValuePublisher<String> openOut;
    private ValuePublisher<Long> waitingOut;
    private String profile = "";

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        state = context.service(SkyblockState.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        scheduler = context.scheduler();
        session = SessionCard.of(context);
        panels = context.service(MenuPanels.class);
        mobs = context.service(Mobs.class);
        context.own((Subscription) this::release);
        openOut = context.own(values.publish(OPEN));
        waitingOut = context.own(values.publish(WAITING));
        context.own(panels.add(context.featureId(), contents -> contents.menu().map(this::panel).orElse(Element.EMPTY)));
        context.own(settings.onChange(MARKS, ignored -> publish()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> profile(id.orElse(""))));
        profile(values.get(SkyblockValues.PROFILE_ID).orElse(""));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> arrived()));
        context.own(values.observe(SkyblockValues.XP_TASKS, ignored -> {
            counted();
            arrived();
        }));
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::read));
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equalsIgnoreCase(SKILLS)) event.widget().ifPresent(this::skills);
        });
        context.on(KillCredited.class, this::killed);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), GuidePatterns.NPC, said -> {
            if (said.group("npc").equals("Ike") && !profile.isEmpty() && !GuidePatterns.notYet(state, said)) {
                tracker.setLabel("met", "yes");
            }
        }));
    }

    private void profile(String id) {
        if (id.equals(profile)) return;
        profile = id;
        book.forget();
        if (!id.isEmpty()) {
            tracker.label("types").ifPresent(book::load);
            counted();
            state.menu().ifPresent(this::read);
            state.tabList().widget(SKILLS).ifPresent(this::skills);
        }
        publish();
        arrived();
    }

    /** What SkyBlock Leveling counts, as a floor: it only grows. */
    private void counted() {
        if (profile.isEmpty()) return;
        var xp = values.get(SkyblockValues.XP_TASKS).flatMap(tasks -> tasks.task(TASK))
                .map(XpTasks.Task::xp).orElse(OptionalLong.empty());
        if (xp.isEmpty() || tracker.label("collected").isPresent() && xp.getAsLong() <= number("collected")) return;
        tracker.setLabel("collected", Long.toString(xp.getAsLong()));
        if (book.confirm(count())) {
            tracker.setLabel(PROVEN, "yes");
        } else if (book.open().size() > TypeBook.ALL - collected()) {
            // More are done than the list left room for: it was misread, or it is old.
            book.forget();
        }
        save();
    }

    private int collected() {
        return count().orElse(0);
    }

    /** Empty until SkyBlock Leveling was read on this profile, also when it said none. */
    private OptionalInt count() {
        return tracker.label("collected").isPresent()
                ? OptionalInt.of((int) Math.min(TypeBook.ALL, number("collected"))) : OptionalInt.empty();
    }

    private long number(String label) {
        try {
            return Long.parseLong(tracker.label(label).orElse("0"));
        } catch (NumberFormatException damaged) {
            return 0;
        }
    }

    private void skills(TabWidget widget) {
        widget.lines().forEach(line -> skill(GuidePatterns.TAB_SKILL, line));
    }

    private void skill(TextPattern pattern, String text) {
        if (profile.isEmpty()) return;
        var match = state.compiled(pattern).matcher(text);
        if (!match.matches() || !match.group("skill").equals("Combat")) return;
        int level = GuidePatterns.level(match.group("level"));
        if (level > number("combat")) tracker.setLabel("combat", Integer.toString(level));
    }

    private void read(Menu menu) {
        if (profile.isEmpty() || menu.items().isEmpty()) return;
        if (menu.type().equals("your_skills")) {
            menu.items().forEach(item -> skill(GuidePatterns.MENU_SKILL, item.name().strip()));
        }
        if (!title.test(menu.title())) return;
        TOLD.of(values).add(profile);
        alerts.settled("new");
        String before = book.save() + book.unproven();
        boolean proven = tracker.label(PROVEN).isPresent();
        if (book.read(menu, count(), values.get(SkyblockValues.SKYBLOCK_LEVEL), proven) && !proven) {
            tracker.setLabel(PROVEN, "yes");
        }
        if (!(book.save() + book.unproven()).equals(before) || book.watching() != (need != null)) save();
    }

    private void save() {
        if (book.known()) tracker.setLabel("types", book.save());
        else tracker.removeLabel("types");
        publish();
    }

    private void publish() {
        if (profile.isEmpty() || !book.known()) {
            openOut.clear();
            waitingOut.clear();
        } else {
            if (book.open().isEmpty() || !settings.get(MARKS)) openOut.clear();
            else openOut.set(TypeBook.ids(book.open()));
            waitingOut.set((long) book.waiting(collected()));
        }
        // Kills are seen only while somebody reads the mobs, and only an open type is worth that.
        if (profile.isEmpty() || !book.watching()) release();
        else if (need == null) need = mobs.need();
        panels.refresh();
    }

    private void release() {
        if (need == null) return;
        need.close();
        need = null;
    }

    private void killed(KillCredited kill) {
        if (!book.watching() || kill.death().lines().isEmpty()) return;
        var fresh = book.killed(TypeTag.types(kill.death().lines()));
        if (fresh.isEmpty()) return;
        save();
        String names = fresh.stream().map(MobType::longName).collect(Collectors.joining(", "));
        if (!alerts.hold("new/" + names, "New mob type: " + names, false)) {
            alerts.line("New mob type: " + names + " · claim it with /mobtypes", 4);
        }
    }

    /** A moment after arriving, so lines of other features at the same time are not wiped. */
    private void arrived() {
        if (soon != null) soon.close();
        soon = scheduler.after(ARRIVAL_TICKS, this::remind);
    }

    private void remind() {
        if (profile.isEmpty() || !settings.get(REMINDER) || values.get(SkyblockValues.GUEST).orElse(false)
                || !CALM.contains(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))) return;
        if (!book.known()) {
            introduce();
            return;
        }
        int waiting = book.waiting(collected());
        if (waiting == 0 || !TOLD.of(values).add(profile)) return;
        session.unlessCarried(scheduler, SessionCard.MOB_TYPES, () -> alerts.line(
                waiting + (waiting == 1 ? " mob type" : " mob types") + " to claim · /mobtypes", 4));
    }

    /**
     * Once, and only when the game itself said that this profile has none. For a player who can reach him and is early
     * enough to need the levels: Combat I to XIV, as far as the tab list or Your Skills has shown it. Not on Alpha.
     */
    private void introduce() {
        long combat = number("combat");
        if (combat < 1 || combat >= VETERAN || values.get(SkyblockValues.ALPHA).orElse(false)) return;
        boolean none = values.get(SkyblockValues.XP_TASKS).flatMap(tasks -> tasks.task(TASK))
                .filter(task -> task.xp().isPresent() && task.xp().getAsLong() == 0).isPresent();
        if (!none || number("collected") > 0 || tracker.label("met").isPresent() || tracker.label("introduced").isPresent()
                || values.get(SkyblockValues.PROFILE_MODE).filter("Stranded"::equals).isPresent()
                || state.menu().isPresent()) return;
        tracker.setLabel("introduced", "yes");
        alerts.chat("Ike in the Spider's Den pays for each new mob type you kill, from Combat I on · /sbu area ike");
    }

    private Element panel(Menu menu) {
        // The one thing the player can do about a list nothing has proven yet.
        if (book.unproven() && title.test(menu.title())) return Ui.card(Ui.hint("Open Ways to Level Up once"));
        if (!book.known() || book.open().isEmpty() || !title.test(menu.title())) return Element.EMPTY;
        long combat = number("combat");
        var spots = TypeSpot.of(book.open(), combat);
        List<Element> rows = new ArrayList<>();
        int shown = Ui.shown(spots.size(), ROWS);
        for (var spot : spots.subList(0, shown)) {
            rows.add(Ui.row(spot.type().longName(), spot.where(combat)));
        }
        if (spots.size() > shown) rows.add(Ui.hint("+" + (spots.size() - shown) + " more"));
        return Ui.card(Ui.header("Easiest next"), rows);
    }
}
