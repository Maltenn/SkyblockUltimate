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
import io.github.maltenn.skyblockultimate.api.item.CityProjectPatterns;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.GuidePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import io.github.maltenn.skyblockultimate.features.world.GuideCatalog.Goal;
import io.github.maltenn.skyblockultimate.features.world.GuideCatalog.Guide;
import io.github.maltenn.skyblockultimate.features.world.GuideCatalog.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * Short step-by-step guides for new players ({@code /sbu guides}). Nothing shows until one is started. Then a card holds
 * the step to do now, a line leads to its place, and it is ticked off where the game shows that it is done. The player does
 * everything: this only shows. Local text only; quests, experience and rewards are not part of it (docs/client.md).
 */
@RegisterFeature(id = "world.guides")
public final class Guides implements Feature, ModCommands.Command {
    public static final Setting<Boolean> WAY = Setting.toggle("world.guides.way", true);
    public static final Setting<Boolean> AUTO = Setting.toggle("world.guides.auto", true);

    static final ValueKey<String> NAME = ValueKey.of("world.guides_name", String.class);
    static final ValueKey<String> STEP = ValueKey.of("world.guides_step", String.class);
    static final ValueKey<Long> NUMBER = ValueKey.of("world.guides_step_number", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("world.guides_steps", Long.class);
    /** Read by another module, absent while its feature is off: then the player ticks the step off. */
    private static final ValueKey<Long> GARDEN = ValueKey.of("garden.level", Long.class);
    private static final ValueKey<Long> REPUTATION = ValueKey.of("combat.crimson_reputation", Long.class);
    /** The only perk a guide waits for. */
    static final String RITUAL = "mythological_ritual";
    private static final ValueKey<Boolean> RITUAL_ACTIVE = ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class);
    static final Id STEP_BEGAN = Id.of("world.guides_step_began");
    static final Id FINISHED = Id.of("world.guides_finished");
    static final Id TRACKER = Id.of("world_guides");
    private static final String KNOWN = "known";
    static final int COLOR = 0xFF7AA2F7;

    /** Skill levels as the game showed them last. */
    private static final Kept<Map<String, Integer>> SKILLS = new Kept<>(HashMap::new);
    /** The step shown last. A warp takes the values away, and often it is what ends a step. */
    private static final Kept<AtomicReference<String>> SHOWN = new Kept<>(AtomicReference::new);

    /** By name, such as Combat. Empty for a skill nobody has seen yet, and while this feature is off. */
    static Map<String, Integer> skills(Values values) { return SKILLS.of(values); }

    private FeatureContext context;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private SkyblockState state;
    private Triggers triggers;
    private PlayerPosition player;
    private Tracker tracker;
    /** Whoever knows the guides knows them on every profile. */
    private Tracker account;
    private StepWay way;
    private GuideProgress progress;
    private GuideHint hint;
    private Map<String, Integer> skills;
    private AtomicReference<String> shown;
    private ValuePublisher<String> name, step;
    private ValuePublisher<Long> number, total;
    private ValuePublisher<GuideCard> card;
    private Subscription timer, screen;
    private GuideList list;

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
        account = context.service(Trackers.class).account(TRACKER);
        progress = new GuideProgress(GuideCatalog.bundled(), key -> tracker.label(key).orElse(""), this::save);
        skills = SKILLS.open(context);
        shown = SHOWN.open(context);
        name = context.own(values.publish(NAME));
        step = context.own(values.publish(STEP));
        number = context.own(values.publish(NUMBER));
        total = context.own(values.publish(TOTAL));
        card = context.own(values.publish(GuideCard.CARD));
        way = new StepWay(context, WAY, COLOR, this::walk);
        context.own(context.service(Hud.class).add(GuideCard.widget(this::open)));
        context.own(context.service(ModCommands.class).add(context.featureId(), "guides", this));
        hint = new GuideHint(context, this::known, () -> {
            account.setLabel(KNOWN, "1");
            context.service(ModCommands.class).offer(context.featureId(),
                    "New to SkyBlock? The guide First days leads you step by step", "Open guides", "guides", "");
        });
        context.on(FeatureKeyPressed.class, key -> {
            if (key.feature().equals(context.featureId())) open();
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), GuidePatterns.NPC,
                said -> {
                    if (!GuidePatterns.notYet(state, said)) happened(Type.NPC, said.group("npc"));
                }));
        event(GuidePatterns.SLAYER_STARTED, said -> "slayer_started");
        event(GuidePatterns.SLAYER_DONE, said -> {
            // A boss that died before the sidebar told of it was there all the same.
            happened(Type.EVENT, "slayer_boss");
            return "slayer_done";
        });
        event(GuidePatterns.KUUDRA_DOWN, said -> "kuudra_down");
        event(BurrowPatterns.DUG, dug -> dug.group("finish") == null ? "burrow" : "burrow_chain");
        event(RarePatterns.DUG, dug -> "creature");
        context.on(SidebarChanged.class, this::sidebar);
        context.on(MenuChanged.class, this::menu);
        context.on(TabWidgetChanged.class, changed -> changed.widget().ifPresent(this::tab));
        for (var key : List.of(SkyblockValues.SKYBLOCK_LEVEL, SkyblockValues.FAIRY_SOULS, GARDEN, REPUTATION))
            context.own(values.observe(key, ignored -> settle()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> settle()));
        context.own(values.observe(RITUAL_ACTIVE, ignored -> settle()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> settle()));
        context.own(values.observe(SkyblockValues.ALPHA, ignored -> show()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            skills = SKILLS.of(values);
            shown = SHOWN.of(values);
            closeList();
            settle();
            hint.look();
        }));
        context.own(values.observe(SkyblockValues.SKYBLOCK_LEVEL, ignored -> hint.look()));
        context.own(settings.onChange(WAY, ignored -> show()));
        context.own(settings.onChange(AUTO, ignored -> settle()));
        context.own(() -> {
            closeList();
            way.rest();
        });
        state.tabList().widget("Skills").ifPresent(this::tab);
        settle();
        hint.look();
    }

    /** Whether the player opened the list, began a guide or was told of them. */
    private boolean known() {
        return account.label(KNOWN).isPresent() || progress.following() != null
                || GuideCatalog.bundled().stream().anyMatch(progress::begun);
    }

    private void save(String key, String value) {
        if (tracker.label(key).orElse("").equals(value)) return;
        if (value.isEmpty()) tracker.removeLabel(key);
        else tracker.setLabel(key, value);
    }

    private String island() { return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")); }

    // What the game shows.

    private void event(TextPattern pattern, Function<TextMatch, String> name) {
        context.own(context.service(ChatPatterns.class).on(context.featureId(), pattern,
                said -> happened(Type.EVENT, name.apply(said))));
    }

    /** The boss has no chat line when it appears. */
    private void sidebar(SidebarChanged changed) {
        var now = progress.step();
        if (now == null || !now.done().name().equals("slayer_boss")) return;
        var boss = state.compiled(CityProjectPatterns.FIGHT);
        if (changed.sidebar().lines().stream().anyMatch(text -> boss.matcher(text).matches())) happened(Type.EVENT, "slayer_boss");
    }

    private void tab(TabWidget widget) {
        if (!widget.name().equalsIgnoreCase("Skills")) return;
        widget.lines().forEach(text -> skill(GuidePatterns.TAB_SKILL, text));
        settle();
    }

    private void menu(MenuChanged changed) {
        Menu menu = changed.menu().orElse(null);
        if (menu == null) return;
        if (menu.type().equals("your_skills")) {
            menu.items().forEach(item -> skill(GuidePatterns.MENU_SKILL, item.name().strip()));
            settle();
        }
        if (changed.opened()) happened(Type.MENU, menu.type());
    }

    /** Levels never fall, so an old reading that comes late changes nothing. */
    private void skill(TextPattern pattern, String text) {
        var match = state.compiled(pattern).matcher(text);
        if (match.matches()) skills.merge(match.group("skill"), GuidePatterns.level(match.group("level")), Math::max);
    }

    /** Something a step may wait for. It counts only while that step is the one to do. */
    private void happened(Type type, String what) {
        var now = progress.step();
        if (now == null || now.done().type() != type || !settings.get(AUTO)
                || !fold(now.done().name()).equals(fold(what))) return;
        advance();
    }

    private static String fold(String name) { return name.strip().toLowerCase(Locale.ROOT); }

    private boolean reached(Goal goal) {
        return switch (goal.type()) {
            case HAND, NPC, MENU, EVENT -> false;
            case ISLAND -> island().equals(goal.name());
            case AREA -> values.get(SkyblockValues.AREA).orElse("").equals(goal.name());
            case PERK -> goal.name().equals(RITUAL) && values.get(RITUAL_ACTIVE).orElse(false);
            case REPUTATION -> values.get(REPUTATION).orElse(0L) >= goal.amount();
            case NEAR -> progress.visited();
            case LEVEL -> values.get(SkyblockValues.SKYBLOCK_LEVEL).orElse(0L) >= goal.amount();
            case GARDEN_LEVEL -> values.get(GARDEN).orElse(0L) >= goal.amount();
            case SOULS -> values.get(SkyblockValues.FAIRY_SOULS).orElse(0L) >= goal.amount();
            case SKILL -> skills.getOrDefault(goal.name(), 0) >= goal.amount();
        };
    }

    // Steps.

    private void advance() {
        var finished = progress.next();
        if (finished == null) settle();
        else finish(finished);
    }

    private void settle() {
        var finished = settings.get(AUTO) ? progress.settle(this::reached) : null;
        if (finished == null) show();
        else finish(finished);
    }

    private void finish(Guide guide) {
        show();
        alerts.line(guide.title() + " · done", 4);
        triggers.fire(FINISHED, Map.of("guide", guide.id()));
    }

    /** Makes card, values and line those of the step to do now. */
    private void show() {
        var guide = progress.following();
        var now = progress.step();
        // The tracker answers for no profile yet, or none is followed.
        if (guide == null) {
            way.rest();
            if (timer != null) timer.close();
            timer = null;
            for (var value : List.of(name, step, number, total, card)) value.clear();
            if (values.get(SkyblockValues.PROFILE_ID).isPresent()) shown.set(null);
            if (list != null) list.render();
            return;
        }
        long at = progress.reached(guide) + 1;
        String key = guide.id() + "/" + now.id(), before = shown.getAndSet(key);
        name.set(guide.title());
        step.set(now.title());
        number.set(at);
        total.set((long) guide.steps().size());
        way.go(now.at() == null ? "" : now.at().name(), places(now));
        if (timer == null) timer = context.scheduler().every(10, this::walk);
        walk();
        if (list != null) list.render();
        // A warp shows the same step again. That is no beginning.
        if (before != null && !before.equals(key)) triggers.fire(STEP_BEGAN, Map.of("guide", guide.id(), "step", now.id(), "number", at));
    }

    private List<Point> places(GuideCatalog.Step now) {
        if (now.at() == null || !now.at().exact()) return List.of();
        if (now.at().spot() == null) return StepWay.doors(values, island(), now.at().island(), now.at().kind(), now.at().name());
        return island().equals(now.at().island()) && !values.get(SkyblockValues.ALPHA).orElse(false)
                ? List.of(now.at().spot()) : List.of();
    }

    /** Also while the player stands still: ways load in the background, and another guide can go first. */
    private void walk() {
        var guide = progress.following();
        if (guide == null) return;
        Vec3 feet = player.feet().orElse(null);
        Double away = way.away(feet);
        if (away != null && away <= StepWay.THERE && !progress.visited()) {
            progress.visit();
            if (progress.step().done().type() == Type.NEAR) {
                settle();
                return;
            }
        }
        card(guide, away);
        if (away == null || progress.visited()) way.rest();
        else way.lead(feet);
    }

    private void card(Guide guide, Double away) {
        var now = progress.step();
        String where = now.at() == null ? "" : away != null ? now.at().name()
                : island().equals(now.at().island()) ? "" : AreaList.island(now.at().island());
        card.set(new GuideCard(guide.title(), progress.reached(guide) + 1, guide.steps().size(), now.title(), now.text(),
                where, away == null ? null : Math.round(away)));
    }

    // Commands and the list.

    @Override
    public List<String> suggest(String typed) {
        var all = new ArrayList<String>();
        if (progress.following() != null) all.addAll(List.of("next", "back", "stop"));
        for (Guide guide : GuideCatalog.bundled()) all.add(fold(guide.title()));
        return all;
    }

    @Override
    public String run(String input) {
        String text = fold(input);
        if (text.isEmpty()) {
            // Let the chat finish closing before the screen opens.
            context.scheduler().after(1, this::open);
            return "";
        }
        switch (text) {
            case "next", "done" -> {
                requireGuide();
                advance();
                return "";
            }
            case "back" -> {
                requireGuide();
                if (!progress.back()) return "This is the first step";
                show();
                return "";
            }
            case "stop", "off" -> {
                requireGuide();
                progress.stop();
                show();
                return "Guide stopped, your place is kept";
            }
            default -> {
                var found = GuideCatalog.bundled().stream().filter(guide -> fold(guide.title()).contains(text)
                        || guide.id().equals(text)).toList();
                if (found.isEmpty()) throw new IllegalArgumentException("No guide \"" + input + "\". See /sbu guides");
                if (found.size() > 1) throw new IllegalArgumentException("Which one? "
                        + String.join(", ", found.stream().map(Guide::title).toList()));
                follow(found.getFirst());
                return "";
            }
        }
    }

    private void requireGuide() {
        if (progress.following() == null) throw new IllegalArgumentException("No guide started. See /sbu guides");
    }

    private void follow(Guide guide) {
        account.setLabel(KNOWN, "1");
        progress.follow(guide);
        settle();
    }

    private void open() {
        if (screen != null) return;
        account.setLabel(KNOWN, "1");
        list = new GuideList(GuideCatalog.bundled(), progress, new GuideList.Host() {
            @Override public void follow(Guide guide) { Guides.this.follow(guide); }
            @Override public void pick(Guide guide, int step) {
                progress.pick(guide, step);
                show();
            }
            @Override public void next() { advance(); }
            @Override public void stop() {
                progress.stop();
                show();
            }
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
