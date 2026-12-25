package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.world.GuideBook.Objective;
import io.github.maltenn.skyblockultimate.features.world.GuideBook.Progress;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/** Reads player-opened Guide snapshots. No polling or menu interaction. */
@RegisterFeature(id = "world.rift_guide", islands = {"rift"})
public final class RiftGuide implements Feature {
    private static final String PREFIX = "world.rift_guide.";
    public static final Setting<Boolean> MENU_MARKS = Setting.toggle(PREFIX + "menu_marks", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> PLACES = Setting.toggle(PREFIX + "places", true);
    public static final Setting<Long> HUD_ROWS = Setting.wholeNumber(PREFIX + "hud_rows", 3, 1, 8);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<String> COLOR = Setting.text(PREFIX + "color", "");

    static final ValueKey<Long> DONE = ValueKey.of("world.rift_guide_done", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("world.rift_guide_total", Long.class);
    static final ValueKey<Long> LEFT = ValueKey.of("world.rift_guide_left", Long.class);
    static final ValueKey<Long> LEFT_HERE = ValueKey.of("world.rift_guide_left_here", Long.class);
    static final ValueKey<Long> CATEGORIES_LEFT = ValueKey.of("world.rift_guide_categories_left", Long.class);
    static final ValueKey<String> NEXT = ValueKey.of("world.rift_guide_next", String.class);
    static final Id OBJECTIVE_DONE = Id.of("world.rift_guide_objective_done");
    static final Id COMPLETE = Id.of("world.rift_guide_complete");

    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private InstantSource clock;
    private GuideBook book;
    private ValuePublisher<Long> done, total, left, here, categories;
    private ValuePublisher<String> next;
    private Subscription widget, marks;
    private RiftGuidePlaces places;
    private int detailPage;
    private final Map<Integer, String> annotations = new HashMap<>();

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_rift_guide"));
        clock = context.service(InstantSource.class);
        done = context.own(values.publish(DONE));
        total = context.own(values.publish(TOTAL));
        left = context.own(values.publish(LEFT));
        here = context.own(values.publish(LEFT_HERE));
        categories = context.own(values.publish(CATEGORIES_LEFT));
        next = context.own(values.publish(NEXT));
        context.own(this::close);
        places = new RiftGuidePlaces(context);
        load();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> publish()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        for (var setting : List.of(MENU_MARKS, HUD, PLACES, HUD_ROWS, ALERT, SOUND, COLOR))
            context.own(settings.onChange(setting, ignored -> refresh()));
        context.on(MenuChanged.class, event -> {
            annotations.clear();
            places.clear();
            event.menu().ifPresent(this::read);
        });
        context.service(SkyblockState.class).menu().ifPresent(this::read);
    }

    private void load() {
        annotations.clear();
        Map<String, String> labels = new HashMap<>();
        for (String key : List.of("categories", "objectives", "synced"))
            tracker.label(key).ifPresent(text -> labels.put(key, text));
        book = GuideBook.restore(labels);
        refresh();
    }

    private void save() {
        book.labels().forEach((key, value) -> {
            if (tracker.label(key).orElse("").equals(value)) return;
            if (value.isEmpty()) tracker.removeLabel(key);
            else tracker.setLabel(key, value);
        });
    }

    private static String label(String text) {
        var match = RiftGuidePatterns.LABEL.compiled().matcher(text.replaceAll("§.", "").strip());
        return match.matches() ? match.group("label").strip() : "";
    }

    private record Entry(int slot, String name, boolean done, Optional<String> zone, List<String> lore) {}

    private void read(Menu menu) {
        if (EnigmaPatterns.TITLE.compiled().matcher(menu.title()).matches() || menu.items().isEmpty()) return;
        var title = RiftGuidePatterns.TITLE.compiled().matcher(menu.title());
        boolean guide = title.matches();
        String category = guide ? title.group("category") : null;
        boolean main = guide && category == null;
        boolean back = false;
        String navCategory = null;
        List<Entry> entries = new ArrayList<>();
        Map<String, Progress> overview = new LinkedHashMap<>();
        Map<Integer, String> categorySlots = new HashMap<>();
        for (MenuItem item : menu.items()) {
            if (item.itemId().endsWith("glass_pane") || RiftGuidePatterns.CLOSE.compiled().matcher(item.name()).matches()) continue;
            String name = label(item.name());
            var nav = RiftGuidePatterns.NAV.compiled().matcher(name);
            boolean navigation = nav.matches();
            if (navigation) {
                back = true;
                navCategory = nav.group("category");
            }
            Boolean status = null;
            Progress count = null;
            for (String line : item.lore()) {
                var link = RiftGuidePatterns.NAV.compiled().matcher(line);
                if (link.matches()) {
                    back = true;
                    if (link.group("category") != null) navCategory = link.group("category");
                }
                if (RiftGuidePatterns.DONE.compiled().matcher(line).matches()) status = true;
                if (RiftGuidePatterns.MISSING.compiled().matcher(line).matches()) status = false;
                if (!main) continue;
                var match = RiftGuidePatterns.PROGRESS.compiled().matcher(line);
                if (!match.matches()) continue;
                if (match.group("percent") != null) {
                    if (count == null) count = new Progress(0, 0, Double.parseDouble(match.group("percent")));
                } else {
                    int d = Integer.parseInt(match.group("done"));
                    int t = Integer.parseInt(match.group("total"));
                    if (d <= t && t > 0) count = new Progress(d, t);
                }
            }
            if (status == null && RiftGuidePatterns.TICK.compiled().matcher(item.name().replaceAll("§.", "")).matches())
                status = true;
            if (navigation || name.isBlank() || EnigmaPatterns.TITLE.compiled().matcher(name).matches()) continue;
            if (count != null) {
                overview.put(name, count);
                categorySlots.put(item.slot(), name);
            } else if (status != null) {
                entries.add(new Entry(item.slot(), name, status, GuideBook.zone(name + "\n" + String.join("\n", item.lore())), item.lore()));
            }
        }
        if ((!guide && !back) || (overview.isEmpty() && entries.isEmpty())) return;
        long before = book.left();
        long now = clock.millis();
        if (!overview.isEmpty()) {
            book.overview(overview, now);
            categorySlots.forEach((slot, key) -> {
                Progress p = book.progress(key);
                if (p.unfinished()) annotations.put(slot, p.remaining());
            });
        }
        List<Objective> fresh = List.of();
        if (!entries.isEmpty()) {
            String fallback = !guide ? menu.title() : "Rift Guide";
            String chapter = menu.titleDetail().map(RiftGuide::label)
                    .filter(s -> !s.isBlank() && !RiftGuidePatterns.ROOT.compiled().matcher(s).matches())
                    .orElse(label(category != null ? category : navCategory != null ? navCategory : fallback));
            if (chapter.isBlank()) chapter = "Rift Guide";
            List<Objective> items = new ArrayList<>();
            for (Entry entry : entries) {
                if (!entry.done()) places.open(entry.name(), entry.lore());
                items.add(new Objective(chapter, entry.name(), entry.done(), entry.zone()));
                if (!entry.done()) annotations.put(entry.slot(), "!");
            }
            fresh = book.page(chapter, items, now);
        }
        save();
        refresh();
        notifyChanges(fresh, before);
    }

    private void notifyChanges(List<Objective> fresh, long before) {
        Triggers triggers = context.service(Triggers.class);
        for (Objective item : fresh)
            triggers.fire(OBJECTIVE_DONE, Map.of("category", item.category(), "name", item.name(),
                    "zone", item.zone().orElse(""), "done", book.done(), "total", book.total()));
        if (before > 0 && book.categoriesByLeft().isEmpty()) triggers.fire(COMPLETE, Map.of("total", book.total()));
        if (fresh.isEmpty()) return;
        Alerts alerts = context.service(Alerts.class);
        if (settings.get(ALERT))
            alerts.line("Rift Guide: " + fresh.size() + " done (" + book.done() + "/" + book.total() + ")", 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void publish() {
        if (book.lastSync() < 0) {
            done.clear();
            total.clear();
            left.clear();
            categories.clear();
            here.clear();
            next.clear();
            return;
        }
        done.set(book.done());
        total.set(book.total());
        left.set(book.left());
        categories.set((long) book.categoriesByLeft().size());
        String area = values.get(SkyblockValues.AREA).orElse("");
        book.leftIn(area).ifPresentOrElse(here::set, here::clear);
        book.next(area).map(Objective::name).ifPresentOrElse(next::set, next::clear);
    }

    private void close() {
        if (widget != null) widget.close();
        if (marks != null) marks.close();
        widget = null;
        marks = null;
    }

    private static int color(String text) {
        String hex = text.strip();
        if (!HexColor.valid(hex)) return 0x50BB9AF7;
        return Integer.parseUnsignedInt(hex.length() == 6 ? "50" + hex : hex, 16);
    }

    private void refresh() {
        detailPage = 0;
        publish();
        close();
        if (values.get(SkyblockValues.ISLAND).filter(RiftTime.ISLAND::equals).isEmpty()) return;
        if (settings.get(MENU_MARKS) && !annotations.isEmpty()) {
            int argb = color(settings.get(COLOR));
            marks = context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, menu) -> {
                if (context.service(SkyblockState.class).menu().orElse(null) != menu) return Optional.empty();
                return Optional.ofNullable(annotations.get(item.slot())).map(text -> new SlotDecoration(
                        Optional.of(text), argb & 0xFFFFFF, text.equals("!") ? OptionalInt.of(argb) : OptionalInt.empty()));
            });
        }
        if (settings.get(HUD)) {
            widget = context.service(Hud.class).add(HudWidget.builder("world.rift_guide")
                    .name("Rift Guide").show(Show.WHEN_ACTIVE).activity(DONE, TOTAL, LEFT_HERE, NEXT)
                    .content(this::card).onClick(() -> detailPage++)
                    .preview(DONE, 5L).preview(TOTAL, 9L).preview(LEFT_HERE, 2L)
                    .preview(CATEGORIES_LEFT, 2L).preview(NEXT, "Visit the Wizard").build());
        }
    }

    private Element card(ValueReader reader) {
        if (reader.get(DONE).isEmpty()) return Element.EMPTY; // the Rift Guide menu was not open yet
        long count = reader.get(DONE).orElseThrow();
        long max = reader.get(TOTAL).orElseThrow();
        Tone tone = reader.get(CATEGORIES_LEFT).orElse(0L) == 0 ? Tone.SUCCESS : Tone.ACCENT;
        List<Element> rows = new ArrayList<>();
        reader.get(NEXT).ifPresent(name -> rows.add(Ui.row("Next",
                name.length() > 30 ? name.substring(0, 29) + "…" : name, tone)));
        reader.get(LEFT_HERE).ifPresent(n -> rows.add(Ui.row("In this area", n + " left")));
        long age = clock.millis() - book.lastSync();
        if (book.lastSync() >= 0 && age > 86_400_000) rows.add(Ui.hint("Synced " + age / 3_600_000 + "h ago"));
        book.categoriesByLeft().stream().limit(settings.get(HUD_ROWS))
                .forEach(c -> rows.add(Ui.row(c, book.progress(c).remaining() + " left")));

        // The expanded HUD fits the header and three lines. Cycle overflow locally in chat.
        int capacity = Ui.MAX_ROWS - 1;
        int pages = Math.max(1, Math.ceilDiv(rows.size(), capacity));
        boolean details = reader.get(HudWidget.EXPANDED).orElse(false) || reader.get(HudWidget.HOVERED).orElse(false);
        int page = details ? Math.floorMod(detailPage, pages) : 0;
        int start = page * capacity;
        var visible = new ArrayList<>(rows.subList(start, Math.min(start + capacity, rows.size())));
        if (max > 0) visible.add(Ui.meter((float) count / max, tone));
        String title = details && pages > 1 ? "Rift Guide " + (page + 1) + "/" + pages : "Rift Guide";
        return Ui.card(Ui.header(title, Ui.value(max > 0 ? count + "/" + max + " done" : "", tone == Tone.ACCENT ? Tone.NEUTRAL : tone)), visible);
    }
}
