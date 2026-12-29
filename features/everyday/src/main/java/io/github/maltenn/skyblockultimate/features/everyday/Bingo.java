package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.features.everyday.profile.SkillReaders;
import java.time.InstantSource;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** The open goals of the player's Bingo Card and how to do them. Silent on every other kind of profile. */
@RegisterFeature(id = "everyday.bingo")
public final class Bingo implements Feature {
    private static final String ID = "everyday.bingo";
    public static final Setting<Boolean> PINNED = Setting.toggle(ID + ".pinned", false);
    public static final Setting<Boolean> MARKS = Setting.toggle(ID + ".marks", true);
    public static final Setting<Boolean> TIPS = Setting.toggle(ID + ".tips", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);

    static final ValueKey<Long> DONE = ValueKey.of("everyday.bingo_goals_done", Long.class);
    static final ValueKey<Long> LEFT = ValueKey.of("everyday.bingo_goals_left", Long.class);
    static final ValueKey<BingoCard> CARD = ValueKey.of("everyday.bingo.card", BingoCard.class);
    static final Id GOAL = Id.of("everyday.bingo_goal_done");
    static final String SHEET_LABEL = "card";
    static final String PINS_LABEL = "pins";
    /** Published by {@code items.minion_helper}. */
    static final ValueKey<Long> MINIONS = ValueKey.of("items.minion_unique_crafts", Long.class);

    /** Published by {@code items.bingo_minions}. */
    static final ValueKey<String> CRAFT = ValueKey.of("items.bingo_minion", String.class);

    private Values values;
    private Settings settings;
    private Tracker tracker;
    private Triggers triggers;
    private InstantSource clock;
    private MenuPanels panels;
    private SlotOverlays slots;
    private SkyblockState sky;
    private ValuePublisher<Long> done;
    private ValuePublisher<Long> left;
    private ValuePublisher<BingoCard> card;
    private BingoSheet sheet;
    private final Set<String> pins = new LinkedHashSet<>();
    private final Map<String, Integer> skills = new HashMap<>();
    private String profile;
    private BingoMenu view;

    public static void registerPatterns(BiConsumer<String, TextPattern> observed, Consumer<TextPattern> unverified) {
        BingoPatterns.OBSERVED.forEach(p -> observed.accept(
                "SkyHanni BingoCardReader.kt, BingoCardTips.kt, BingoNextStepHelper.kt", p));
        BingoPatterns.UNVERIFIED.forEach(unverified);
    }

    @Override public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("everyday_bingo"));
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        panels = context.service(MenuPanels.class);
        slots = context.service(SlotOverlays.class);
        sky = context.service(SkyblockState.class);
        done = context.own(values.publish(DONE));
        left = context.own(values.publish(LEFT));
        card = context.own(values.publish(CARD));
        sheet = BingoSheet.EMPTY;
        pins.clear();
        skills.clear();
        profile = "";
        view = null;

        profile(values.get(SkyblockValues.PROFILE_ID));
        context.own(values.observe(SkyblockValues.PROFILE_ID, this::profile));
        context.own(values.observe(SkyblockValues.PROFILE_MODE, ignored -> menu(sky.menu())));
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.MAX_HEALTH, SkyblockValues.FAIRY_SOULS, MINIONS, CRAFT)) {
            context.own(values.observe(key, ignored -> show()));
        }
        for (var setting : List.of(PINNED, MARKS, TIPS, PANEL)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> {
                show();
                repaint();
            }));
        }
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equals("Skills")) skills(event.widget());
        });
        skills(sky.tabList().widget("Skills"));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), BingoPatterns.COMPLETE,
                match -> finished(match.group("name").strip())));

        context.own(slots.addMenuSlots(context.featureId(), (item, menu) ->
                view != null && menu.equals(view.menu) && settings.get(MARKS) ? view.mark(item.slot()) : Optional.empty()));
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), (menu, item) ->
                view != null && menu.equals(view.menu) && settings.get(TIPS) ? view.tips(item.slot()) : List.of()));
        context.own(panels.add(context.featureId(), contents -> view != null && settings.get(PANEL)
                && view.menu.equals(contents.menu().orElse(null)) ? view.panel() : Element.EMPTY,
                element -> view == null ? Optional.empty() : view.part(element, this::pin)));
        context.on(MenuChanged.class, event -> menu(event.menu()));
        menu(sky.menu());

        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Bingo")
                .takesTurns("everyday.mayor", 10).rows(2).show(Show.ALWAYS).content(BingoCard::content)
                .preview(CARD, new BingoCard(12, 20, List.of(
                        new BingoCard.Open("Obtain level 5 in the Mining Skill", "3/5", true),
                        new BingoCard.Open("Reach 60,000 Bone Collection", "", false)), "", "", -1, "")).build()));
        context.scheduler().every(20, this::tick);
    }

    private boolean bingo() {
        return values.get(SkyblockValues.PROFILE_MODE).filter("Bingo"::equalsIgnoreCase).isPresent();
    }

    /** A warp hides the profile for a moment: only another id changes the card. */
    private void profile(Optional<String> id) {
        if (id.isEmpty() || id.get().equals(profile)) return;
        // Right after a warp the menu can be read before the profile is known.
        BingoSheet early = profile.isEmpty() ? sheet : BingoSheet.EMPTY;
        if (!profile.isEmpty()) skills.clear();
        profile = id.get();
        sheet = BingoSheet.decode(tracker.label(SHEET_LABEL).orElse(""));
        pins.clear();
        tracker.label(PINS_LABEL).filter(p -> !p.isBlank()).ifPresent(p -> pins.addAll(List.of(p.split("\t"))));
        if (sheet.old(clock.millis())) forget();
        if (!early.empty()) {
            sheet = early.since(sheet, true);
            save();
        }
        look(view == null ? null : view.menu);
        show();
    }

    private void forget() {
        sheet = BingoSheet.EMPTY;
        pins.clear();
        tracker.removeLabel(SHEET_LABEL);
        tracker.removeLabel(PINS_LABEL);
    }

    private void save() {
        if (profile.isEmpty()) return;
        if (sheet.empty()) {
            forget();
            return;
        }
        tracker.setLabel(SHEET_LABEL, sheet.encode());
        if (pins.isEmpty()) tracker.removeLabel(PINS_LABEL);
        else tracker.setLabel(PINS_LABEL, String.join("\t", pins));
    }

    private void menu(Optional<Menu> current) {
        Menu menu = current.filter(m -> bingo() && BingoSheet.card(m)).orElse(null);
        if (menu == null) {
            if (view != null) {
                view = null;
                panels.refresh();
            }
            show();
            return;
        }
        if (view != null && menu.equals(view.menu)) return;
        var read = BingoSheet.read(menu, clock.millis());
        if (read.empty()) return;
        sheet = read.since(sheet, view == null);
        tidyPins();
        save();
        look(menu);
        show();
    }

    private void tidyPins() {
        pins.removeIf(title -> sheet.personal().noneMatch(g -> sheet.title(g).equals(title) && !g.done()));
    }

    private boolean pinned(BingoGoal goal) {
        return pins.contains(sheet.title(goal));
    }

    private void look(Menu menu) {
        view = menu == null || sheet.empty() ? null : new BingoMenu(menu, sheet, open(), pins);
        repaint();
    }

    private void repaint() {
        panels.refresh();
        slots.refreshMarks();
    }

    private void pin(String title) {
        if (!pins.remove(title)) pins.add(title);
        save();
        if (view != null) look(view.menu);
        show();
    }

    private void finished(String name) {
        if (!bingo()) return;
        triggers.fire(GOAL, Map.of("goal", name));
        sheet.finish(name).ifPresent(next -> {
            sheet = next;
            tidyPins();
            save();
            if (view != null) look(view.menu);
            show();
        });
    }

    private void skills(Optional<TabWidget> widget) {
        widget.ifPresent(w -> w.lines().forEach(line -> SkillReaders.tab(line).ifPresent(s -> skills.put(s.name(), s.level()))));
        show();
    }

    /** What the player chose first, then what is known, easy before hard. */
    private List<BingoGoal> open() {
        return sheet.personal().filter(g -> !g.done())
                .sorted(Comparator.comparing((BingoGoal g) -> !pinned(g))
                        .thenComparing(BingoGoal::hidden)
                        .thenComparing(g -> BingoGuides.find(g).map(BingoGuides.Guide::rank)
                                .orElse(BingoGuides.Difficulty.MEDIUM))
                        .thenComparing(BingoGoal::slot)).toList();
    }

    static String bonus(BingoSheet.Near near) {
        return near.left().size() + (near.left().size() == 1 ? " goal" : " goals")
                + (near.community() ? " + community" : " left")
                + (near.line().points() > 0 ? ", +" + near.line().points() : "");
    }

    private void tick() {
        if (!bingo() || sheet.empty()) return;
        if (sheet.old(clock.millis())) {
            forget();
            look(null);
            show();
        } else if (sheet.nextHint() > 0) show();
    }

    private void show() {
        if (!bingo()) {
            set(done, DONE, null);
            set(left, LEFT, null);
            set(card, CARD, null);
            return;
        }
        boolean read = !sheet.empty();
        set(done, DONE, read ? sheet.done() : null);
        set(left, LEFT, read ? sheet.total() - sheet.done() : null);
        String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        boolean busy = island.equals("dungeon") || island.equals("kuudras_hollow");
        set(card, CARD, busy ? null : read ? card() : BingoCard.UNREAD);
    }

    private BingoCard card() {
        var open = open();
        if (settings.get(PINNED)) open = open.stream().filter(this::pinned).toList();
        if (open.isEmpty()) return null;
        BingoGoal first = open.getFirst();
        var guide = BingoGuides.find(first);
        String how = guide.map(g -> first.hidden() ? "Back then: " + g.was()
                : g.month() + (g.otherAmount() ? ", for " + g.was() : "") + ": " + g.how()).orElse("");
        long hint = sheet.nextHint() - clock.millis();
        return new BingoCard(sheet.done(), sheet.total(), open.stream().map(this::line).toList(), how,
                sheet.nearest().map(n -> n.line().label() + " · " + bonus(n)).orElse(""),
                sheet.nextHint() == 0 || hint <= 0 ? -1 : (hint + 59_999) / 60_000,
                values.get(CRAFT).orElse(""));
    }

    private BingoCard.Open line(BingoGoal goal) {
        String text = goal.hidden() || goal.text().isEmpty() ? goal.name() + (goal.hidden() ? " (secret)" : "")
                : goal.text().endsWith(".") ? goal.text().substring(0, goal.text().length() - 1) : goal.text();
        return new BingoCard.Open(text, progress(goal.text()), pinned(goal));
    }

    /** Only where the mod reads the same number the goal asks for. */
    private String progress(String text) {
        var skill = BingoPatterns.SKILL.compiled().matcher(text);
        if (skill.matches()) {
            Integer level = skills.get(skill.group("skill"));
            return of(level == null || level < 0 ? OptionalLong.empty() : OptionalLong.of(level), skill.group("level"));
        }
        for (var entry : Map.of(BingoPatterns.HEALTH, SkyblockValues.MAX_HEALTH, BingoPatterns.SOULS, SkyblockValues.FAIRY_SOULS,
                BingoPatterns.UNIQUE_MINIONS, MINIONS).entrySet()) {
            var match = entry.getKey().compiled().matcher(text);
            if (match.matches()) {
                var have = values.get(entry.getValue());
                return of(have.isPresent() ? OptionalLong.of(have.get()) : OptionalLong.empty(), match.group("amount"));
            }
        }
        return "";
    }

    private static String of(OptionalLong have, String need) {
        return have.isEmpty() ? "" : String.format(Locale.US, "%,d", have.getAsLong()) + "/" + need;
    }

    private <T> void set(ValuePublisher<T> publisher, ValueKey<T> key, T next) {
        if (Objects.equals(values.get(key).orElse(null), next)) return;
        if (next == null) publisher.clear();
        else publisher.set(next);
    }
}
