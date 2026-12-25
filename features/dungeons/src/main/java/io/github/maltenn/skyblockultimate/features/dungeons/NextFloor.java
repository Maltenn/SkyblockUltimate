package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Matcher;

/**
 * Getting to the next floor: the level it needs and the clears left, today's bonus clears, a level check at Malik and
 * a gear check for M4 and M5. It has no card of its own. The facts join the run's summary, the Catacombs Gate and the
 * Party Finder's hover card.
 */
@RegisterFeature(id = "dungeons.next_floor")
public final class NextFloor implements Feature {
    public static final Setting<Boolean> SUMMARY = Setting.toggle("dungeons.next_floor.summary", true);
    public static final Setting<Boolean> GATE = Setting.toggle("dungeons.next_floor.gate", true);
    public static final Setting<Boolean> CONVERT = Setting.toggle("dungeons.next_floor.convert", true);
    public static final Setting<Boolean> GEAR = Setting.toggle("dungeons.next_floor.gear", true);
    /** Present while the summary may show the rows. */
    static final ValueKey<Boolean> ROWS = ValueKey.of("dungeon.next_floor_rows", Boolean.class);
    private static final AcrossWarps<Set<String>> WARNED = new AcrossWarps<>(HashSet::new);
    private static final List<ValueKey<SkyblockItem>> ARMOR = List.of(SkyblockValues.ARMOR_HELMET,
            SkyblockValues.ARMOR_CHESTPLATE, SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS);

    private final TitleMatch levels = new TitleMatch(PartyFinderPatterns.LEVELS);
    private final TitleMatch convert = new TitleMatch(ProgressPatterns.CONVERT);
    private final RunClock clock = new RunClock();
    private FeatureContext context;
    private Settings settings;
    private Values values;
    private InstantSource time;
    private ItemUpgrades upgrades;
    private CataBook book;
    private ValuePublisher<CataProgress> progress;
    private ValuePublisher<GearNotes> gear;
    private ValuePublisher<Boolean> rows;
    private TabList lastTab;
    private Collection<SkyblockItem> carried = List.of();
    private boolean won;
    private boolean first;
    private double gained;
    private String opened = "";

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        time = context.service(InstantSource.class);
        try {
            upgrades = context.service(ItemUpgrades.class);
        } catch (IllegalStateException noItemList) {
            // Then the check at Malik stays away.
        }
        book = new CataBook(context.service(Trackers.class).tracker(context.featureId()));
        progress = context.own(values.publish(CataProgress.KEY));
        gear = context.own(values.publish(GearNotes.KEY));
        rows = context.own(values.publish(ROWS));

        var state = context.service(SkyblockState.class);
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            lastTab = null;
            reset();
            entered();
        }));
        context.own(settings.onChange(SUMMARY, ignored -> publish()));
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        context.on(InventorySnapshot.class, event -> {
            carried = event.slots().values();
            gear();
        });
        for (var piece : ARMOR) context.own(values.observe(piece, ignored -> gear()));
        // Player-only tab changes do not emit a widget event.
        context.scheduler().every(20, () -> {
            if (state.tabList() == lastTab || !known() || !is("dungeon")) return;
            lastTab = state.tabList();
            for (String line : DungeonText.lines(lastTab)) {
                var skill = ProgressPatterns.SKILL.compiled().matcher(line);
                if (!skill.matches()) continue;
                book.tab(Integer.parseInt(skill.group("level")), Double.parseDouble(skill.group("percent")));
                publish();
                break;
            }
        });
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.START, m -> reset()));
        context.own(chat.on(context.featureId(), SplitCues.END, m -> cleared()));
        context.own(chat.on(context.featureId(), ProgressPatterns.XP, m -> gained(Double.parseDouble(m.group("xp").replace(",", "")))));
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
        publish();
        sidebar(state.sidebar());
        state.menu().ifPresent(this::menu);
    }

    private boolean known() {
        return values.get(SkyblockValues.PROFILE_ID).isPresent();
    }

    private boolean is(String island) {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals(island);
    }

    private void reset() {
        won = false;
        first = false;
        gained = 0;
        opened = "";
        publish();
    }

    private void publish() {
        if (known()) progress.set(book.progress(time.millis(), opened));
        else progress.clear();
        if (won && settings.get(SUMMARY)) rows.set(true);
        else rows.clear();
    }

    private void menu(Menu menu) {
        if (!known() || !levels.test(menu.title())) return;
        for (var item : menu.items()) {
            var own = PartyFinderPatterns.OWN_LEVEL.compiled().matcher(item.name().strip());
            if (!own.matches() || own.group("cata") == null) continue;
            int level = OwnClasses.number(own.group("level"));
            item.lore().stream().map(line -> ProgressPatterns.MASTERY.compiled().matcher(line.strip())).filter(Matcher::matches)
                    .findFirst().ifPresentOrElse(m -> book.menu(level, Double.parseDouble(m.group("percent"))),
                            () -> book.menu(level));
            publish();
            return;
        }
    }

    private void sidebar(Sidebar sidebar) {
        if (!is("dungeon")) return;
        if (clock.update(DungeonText.lines(sidebar))) {
            entered();
            reset();
        }
        gearLine();
    }

    /** Hypixel lets nobody in who has not cleared the floor before. */
    private void entered() {
        if (known() && clock.floor() != null) book.proves(FloorLadder.index(clock.floor()) - 1);
    }

    private void cleared() {
        int index = FloorLadder.index(clock.floor());
        if (won || index < 0 || !known()) return;
        won = true;
        first = book.best() < index;
        book.cleared(clock.floor(), time.millis());
        if (gained > 0) book.clearGave(clock.floor(), gained);
        if (first) opened(index);
        publish();
    }

    private void gained(double xp) {
        // The extra stats may repeat the line.
        if (gained > 0 || xp <= 0 || clock.floor() == null || !known()) return;
        gained = xp;
        int before = book.level();
        book.gain(xp);
        int index = FloorLadder.index(clock.floor());
        if (won) book.clearGave(clock.floor(), xp);
        // Only the run that got there says so, not every later one.
        if (index >= 0 && (won && first || before < book.level() && FloorLadder.locked(before) == index + 1)) opened(index);
        publish();
    }

    /** Said for the player who just got here, not for one who is far past this floor and new to the mod. */
    private void opened(int index) {
        int level = book.level();
        if (index + 1 < FloorLadder.FLOORS.size() && level >= FloorLadder.level(index + 1)
                && (index + 2 == FloorLadder.FLOORS.size() || level < FloorLadder.level(index + 2))) {
            opened = FloorLadder.FLOORS.get(index + 1);
        }
    }

    private void gear() {
        var worn = new ArrayList<SkyblockItem>();
        for (var piece : ARMOR) values.get(piece).ifPresent(worn::add);
        gear.set(GearNotes.of(carried, worn));
        if (is("dungeon")) gearLine();
    }

    /** Once per session and floor, before the run starts. */
    private void gearLine() {
        if (clock.floor() == null || clock.started() || !settings.get(GEAR)) return;
        String note = values.get(GearNotes.KEY).map(notes -> notes.of(clock.floor())).orElse("");
        if (note.isEmpty() || !WARNED.of(values).add(clock.floor())) return;
        context.service(Alerts.class).line(clock.floor() + " · " + note, 4);
    }

    private Element panel(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (menu == null) return Element.EMPTY;
        if (menu.type().equals("catacombs_gate") && settings.get(GATE)) {
            // The day may have changed since the last run.
            if (!known()) return Element.EMPTY;
            var lines = rows(book.progress(time.millis(), opened));
            return lines.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Catacombs"), lines);
        }
        return settings.get(CONVERT) && upgrades != null && convert.test(menu.title()) ? convert(menu) : Element.EMPTY;
    }

    private Element convert(Menu menu) {
        int needed = menu.items().stream().map(item -> item.skyblockId().map(upgrades::catacombsLevel)
                .orElse(OptionalInt.empty())).filter(OptionalInt::isPresent).mapToInt(OptionalInt::getAsInt).max().orElse(0);
        int level = known() ? book.level() : -1;
        if (needed == 0 || level >= needed) return Element.EMPTY;
        return Ui.card(Ui.header("Once converted"), Ui.row("Needs", "Cata " + needed, Tone.WARNING),
                Ui.row("You have", level < 0 ? "Not seen yet" : "Cata " + level));
    }

    /** What the last clear changed or the next floor needs, and the bonus clears left. */
    private static List<Element> rows(CataProgress now) {
        List<Element> out = new ArrayList<>();
        if (!now.opened().isEmpty()) out.add(Ui.row(now.opened(), "Open now", Tone.SUCCESS));
        else now.next().ifPresent(step -> out.add(Ui.row(step.floor() + " needs", step.needs())));
        // Clears without the mod are not seen, so this is the most there can be.
        if (now.bonus() > 0) out.add(Ui.row("+40% clears today", "up to " + now.bonus() + " left"));
        return out;
    }

    static List<Element> rows(ValueReader values) {
        return values.get(ROWS).isEmpty() ? List.of() : values.get(CataProgress.KEY).map(NextFloor::rows).orElse(List.of());
    }

    /** Why a listing is locked, in our words: {@code Clear F5 first} or {@code Cata 28 · ~12 F7 clears}. */
    static String locked(PartyListing party, ValueReader values) {
        int index = FloorLadder.index(party.floor());
        if (index < 1 || party.blocked().isEmpty()) return "";
        if (PartyFinderPatterns.PREVIOUS.compiled().matcher(party.blocked()).matches()) {
            return "Needs " + CataProgress.clear(index - 1);
        }
        var now = values.get(CataProgress.KEY).orElse(null);
        int needed = Math.max(FloorLadder.level(index), party.dungeonMinimum());
        if (now == null || now.level() < 0 || now.level() >= needed) return "";
        String clears = now.clears(needed);
        return "Cata " + needed + (clears.isEmpty() ? "" : " · " + clears);
    }
}
