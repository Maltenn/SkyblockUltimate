package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.dungeons.LeapRoster.Sort;
import io.github.maltenn.skyblockultimate.features.dungeons.LeapRoster.Status;
import io.github.maltenn.skyblockultimate.features.dungeons.LeapRoster.Target;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

@RegisterFeature(id = "dungeons.leap", islands = {"dungeon"})
public final class SpiritLeap implements Feature {
    private static final TitleMatch TITLE_MATCH = new TitleMatch(LeapPatterns.TITLE);
    public static final Setting<Boolean> PANEL = Setting.toggle("dungeons.leap.panel", true);
    public static final Setting<Boolean> SLOTS = Setting.toggle("dungeons.leap.slots", true);
    public static final Setting<Boolean> SLOT_LEVEL = Setting.toggle("dungeons.leap.slot_level", false).more().onlyIf(SLOTS);
    public static final Setting<Boolean> NUMBERS = Setting.toggle("dungeons.leap.numbers", false).more().onlyIf(SLOTS);
    public static final Setting<Boolean> DIM_UNAVAILABLE = Setting.toggle("dungeons.leap.dim_unavailable", true).onlyIf(SLOTS);
    public static final Setting<Boolean> CHIPS = Setting.toggle("dungeons.leap.chips", true).onlyIf(PANEL);
    public static final Setting<String> SORT = Setting.choice("dungeons.leap.sort", "class", "class", "ready_first", "menu");
    public static final Setting<String> CLASS_ORDER = Setting.text("dungeons.leap.class_order", LeapRoster.DEFAULT_ORDER).more();
    public static final Setting<Boolean> KEYS = Setting.toggle("dungeons.leap.keys", true);
    public static final Setting<Boolean> DEATHS = Setting.toggle("dungeons.leap.deaths", true);
    public static final Setting<Boolean> ROOMS = Setting.toggle("dungeons.leap.rooms", true);
    public static final Setting<Boolean> MAP = Setting.toggle("dungeons.leap.map", true);
    public static final Setting<Boolean> TALL = Setting.toggle("dungeons.leap.tall", false);
    public static final Setting<Boolean> LAST = Setting.toggle("dungeons.leap.last", true).more();
    public static final ValueKey<Long> TARGETS = ValueKey.of("dungeon.leap_targets", Long.class);
    public static final ValueKey<String> LAST_LEAP = ValueKey.of("dungeon.last_leap", String.class);

    private final LeapRoster roster = new LeapRoster();
    private SkyblockState game;
    private Values values;
    private InstantSource clock;
    private Settings settings;
    private Triggers triggers;
    private ValuePublisher<Long> ready;
    private ValuePublisher<String> last;
    private Id owner;
    private SlotOverlays overlays;
    private MenuPanels panels;
    private Subscription slots;
    private Subscription panel;
    private TabList previous;
    private Menu menu;
    private List<Target> targets = List.of();
    private boolean pending;

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        game = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        ready = context.own(values.publish(TARGETS));
        last = context.own(values.publish(LAST_LEAP));
        overlays = context.service(SlotOverlays.class);
        panels = context.service(MenuPanels.class);
        panel = panels.add(owner, this::panel);
        context.own((Subscription) () -> {
            removeSlots();
            panel.close();
        });
        roster.reset();
        previous = null;
        menu = null;
        pending = false;
        tab();
        var run = new RunClock();
        run.update(DungeonText.lines(game.sidebar()));
        context.on(SidebarChanged.class, change -> {
            boolean hadFloor = run.floor() != null;
            if (run.update(DungeonText.lines(change.sidebar())) && hadFloor) {
                roster.reset();
                previous = game.tabList();
                last.clear();
                refresh();
            }
        });
        context.on(TabWidgetChanged.class, change -> {
            if (tab()) refresh();
        });
        context.on(MenuChanged.class, change -> update(change.opened()));
        subscribeChat(context);
        for (var setting : List.of(PANEL, SLOTS, SLOT_LEVEL, NUMBERS, DIM_UNAVAILABLE, CHIPS, KEYS, DEATHS,
                ROOMS, MAP, TALL, LAST, SORT, CLASS_ORDER)) {
            context.own(settings.onChange(setting, ignored -> {
                if (menu == null) return;
                // Both registries cache answers for identical contents.
                panel.close();
                panel = panels.add(owner, this::panel);
                refresh();
            }));
        }
        update(false);
    }

    private void subscribeChat(FeatureContext context) {
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, DungeonCallouts.KEY_OBTAINED,
                match -> roster.key(match.group("player"), match.group("key"), clock.millis())));
        context.own(chat.on(owner, DungeonCallouts.KEY_PICKED, match -> {
            if (match.group("key").equals("Wither")) roster.unnamedWither(clock.millis());
        }));
        context.own(chat.on(owner, DoorPatterns.WITHER_DOOR_OPEN, match -> roster.witherUsed(match.group("player"))));
        context.own(chat.on(owner, SplitCues.OPEN, match -> roster.bloodUsed()));
        context.own(chat.on(owner, DungeonCallouts.DEATH, match -> {
            String player = match.group("text").strip().split(" ", 2)[0];
            if (!player.equalsIgnoreCase("You")) roster.died(player, clock.millis());
        }));
        context.own(chat.on(owner, LeapPatterns.LEAPED, match -> {
            String player = match.group("player");
            if (tab()) refresh();
            roster.leaped(player, clock.millis());
            last.set(player);
            triggers.fire(Id.of("dungeon.leaped"), Map.of("player", player,
                    "class", roster.classOf(player).map(cls -> cls.id).orElse("unknown"),
                    "seconds", DungeonText.seconds(DungeonText.lines(game.sidebar())).orElse(-1)));
        }));
    }

    private boolean tab() {
        TabList current = game.tabList();
        if (previous == current) return false;
        previous = current;
        roster.tab(DungeonText.lines(current));
        return true;
    }

    private void update(boolean opened) {
        menu = game.menu().filter(m -> TITLE_MATCH.test(m.title())).orElse(null);
        if (menu == null) {
            removeSlots();
            targets = List.of();
            pending = false;
            ready.clear();
            return;
        }
        if (opened) pending = true;
        tab();
        refresh();
        if (pending && !menu.items().isEmpty()) {
            pending = false;
            triggers.fire(Id.of("dungeon.leap_menu_opened"), Map.of("ready", count(Status.READY),
                    "dead", count(Status.DEAD), "offline", count(Status.OFFLINE)));
        }
    }

    private void refresh() {
        if (menu == null) return;
        Sort sort = Sort.valueOf(settings.get(SORT).toUpperCase(Locale.ROOT));
        targets = roster.targets(menu, sort, LeapRoster.order(settings.get(CLASS_ORDER)), clock.millis());
        ready.set(count(Status.READY));
        removeSlots();
        if (settings.get(SLOTS)) slots = overlays.addMenuSlots(owner, this::decorate);
    }

    private long count(Status status) {
        return targets.stream().filter(t -> t.status() == status).count();
    }

    private void removeSlots() {
        if (slots != null) slots.close();
        slots = null;
    }

    private Optional<SlotDecoration> decorate(MenuItem item, Menu snapshot) {
        if (!snapshot.equals(game.menu().orElse(null))) return Optional.empty();
        for (int index = 0; index < targets.size(); index++) {
            Target target = targets.get(index);
            if (target.slot() != item.slot()) continue;
            if (target.status() != Status.READY) {
                String text = target.status() == Status.DEAD ? "DEAD" : "OFF";
                return Optional.of(new SlotDecoration(Optional.of(text), 0xFFFFFF,
                        settings.get(DIM_UNAVAILABLE) ? OptionalInt.of(0xA0000000) : OptionalInt.empty()));
            }
            if (target.cls().isEmpty()) return Optional.of(SlotDecoration.text("?", 0xFFFFFF));
            DungeonClass cls = target.cls().get();
            String text = cls.letter;
            if (settings.get(NUMBERS)) text = (index + 1) + text;
            else if (settings.get(SLOT_LEVEL) && target.level().isPresent()) text += target.level().getAsInt();
            return Optional.of(new SlotDecoration(Optional.of(text), 0xFFFFFF, OptionalInt.of(cls.tint)));
        }
        return Optional.empty();
    }

    private Element panel(MenuContents contents) {
        if (menu == null || !menu.equals(contents.menu().orElse(null))) return Element.EMPTY;
        // A players-only tab update may not have changed a named widget.
        if (tab()) refresh();
        if (!settings.get(PANEL)) return Element.EMPTY;
        var header = Ui.header("Spirit Leap", Ui.value(count(Status.READY) + "/" + targets.size() + " ready"));
        long now = clock.millis();
        // Hidden in the boss room, where the map says nothing any more.
        var known = values.get(MapCard.KEY).orElse(null);
        var rows = new ArrayList<Element>();
        for (var t : targets) rows.add(row(roster.details(t, now), known));
        if (known != null && settings.get(MAP)) rows.add(MapCard.picture(known.leaping()));
        return Ui.card(header, rows);
    }

    /** Two lines for each player, the name in the colour of the class, so the right one is found at a glance. */
    private Element tall(Target t, List<Span> facts) {
        boolean ready = t.status() == Status.READY;
        var name = Span.of(t.name(), ready ? t.cls().map(MapCard::tint).orElse(ThemeTokens.TEXT) : ThemeTokens.TEXT_MUTED);
        var lines = Element.column(1, List.of(Ui.flat(name), Ui.flat(TeamCard.joined(facts))));
        if (!settings.get(CHIPS)) return lines;
        return Element.row(Ui.ROW_GAP, Ui.chip(t.cls().map(cls -> cls.letter).orElse("?"), Tone.ACCENT), lines);
    }

    private Element row(Target t, MapCard map) {
        var spans = new ArrayList<Span>();
        boolean badge = settings.get(CHIPS) && t.cls().isPresent();
        String role = badge ? "" : t.cls().map(cls -> cls.display).orElse("Class unknown");
        if (t.level().isPresent()) role += (badge ? "Lv " : " ") + t.level().getAsInt();
        if (!role.isEmpty()) spans.add(Span.of(" · " + role, Tone.NEUTRAL.text()));
        if (t.status() == Status.DEAD) {
            var seconds = t.deadSeconds();
            String age = settings.get(DEATHS) && seconds.isPresent() ? " " + seconds.getAsLong() + "s" : "";
            spans.add(Span.of(" · Dead" + age, Tone.DANGER.text()));
        } else if (t.status() == Status.OFFLINE) {
            spans.add(Span.of(" · Offline", Tone.NEUTRAL.text()));
        } else if (map != null && settings.get(ROOMS)) {
            String where = map.where(t.name());
            if (!where.isEmpty()) spans.add(Span.of(" · " + where, Tone.NEUTRAL.text()));
        }
        if (settings.get(KEYS)) {
            if (t.witherKeys() > 0) {
                String amount = t.witherKeys() > 1 ? " ×" + t.witherKeys() : "";
                spans.add(Span.of(" · Wither key" + amount, Tone.WARNING.text()));
            }
            if (t.bloodKey()) spans.add(Span.of(" · Blood key", Tone.WARNING.text()));
        }
        if (settings.get(LAST) && t.last()) spans.add(Span.of(" · Last leap", Tone.NEUTRAL.text()));
        if (settings.get(TALL)) return tall(t, spans);
        Element row = Ui.row(t.name(), TeamCard.joined(spans));
        if (!settings.get(CHIPS)) return row;
        return Element.row(Ui.ROW_GAP, Ui.chip(t.cls().map(cls -> cls.letter).orElse("?"), Tone.ACCENT), row);
    }
}
