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
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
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
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.SoulCatalog.Soul;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeMap;

/** Local checklist, Guide annotations and temporary destinations on the Rift. */
@RegisterFeature(id = "world.enigma_souls", islands = {"rift"})
public final class EnigmaSouls implements Feature {
    private static final String PREFIX = "world.enigma_souls.";
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<Long> MAX_MARKERS = Setting.wholeNumber(PREFIX + "max_markers", 5, 1, 52);
    public static final Setting<Boolean> ZONE_ONLY = Setting.toggle(PREFIX + "zone_only", false).more();
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 0, 0, 500);
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", true);
    public static final Setting<Boolean> SHOW_FOUND = Setting.toggle(PREFIX + "show_found", false).more();
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> MENU_MARKS = Setting.toggle(PREFIX + "menu_marks", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false).more();
    public static final Setting<String> COLOR = Setting.text(PREFIX + "color", "");
    public static final Setting<String> IMPORT = Setting.text(PREFIX + "import", "");
    static final Setting<String> LEARNED = Setting.text(PREFIX + "learned", "");

    static final ValueKey<Long> FOUND = ValueKey.of("world.enigma_found", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("world.enigma_total", Long.class);
    static final ValueKey<Long> MISSING = ValueKey.of("world.enigma_missing", Long.class);
    static final ValueKey<Long> KNOWN = ValueKey.of("world.enigma_known", Long.class);
    static final ValueKey<String> NEAREST = ValueKey.of("world.enigma_nearest", String.class);
    static final ValueKey<Double> NEAREST_DISTANCE = ValueKey.of("world.enigma_nearest_distance", Double.class);
    static final ValueKey<Long> ZONE_LEFT = ValueKey.of("world.enigma_zone_left", Long.class);
    static final Id SOUL_FOUND = Id.of("world.enigma_soul_found");
    static final Id ALL_FOUND = Id.of("world.enigma_all_found");
    private static final int PURPLE = 0xFFBB9AF7;
    private static final int DIM = 0x80A9B1D6;

    private record Registration(Waypoint waypoint, Subscription handle) {}
    private record Item(String name, boolean done) {}
    private final Map<Soul, Registration> registered = new HashMap<>();
    private List<Shape> drawn = List.of();
    private FeatureContext context;
    private Settings settings;
    private Tracker tracker;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private Subscription timer;
    private Subscription widget;
    private Subscription marks;
    private SoulBook book;
    private ValuePublisher<Long> found;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> missing;
    private ValuePublisher<Long> known;
    private ValuePublisher<String> nearest;
    private ValuePublisher<Double> nearestDistance;
    private ValuePublisher<Long> zoneLeft;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_enigma"));
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        values = context.service(Values.class);
        found = context.own(values.publish(FOUND));
        total = context.own(values.publish(TOTAL));
        missing = context.own(values.publish(MISSING));
        known = context.own(values.publish(KNOWN));
        nearest = context.own(values.publish(NEAREST));
        nearestDistance = context.own(values.publish(NEAREST_DISTANCE));
        zoneLeft = context.own(values.publish(ZONE_LEFT));
        context.own(this::close);
        load();
        applyImport(settings.get(IMPORT));
        context.own(settings.onChange(IMPORT, this::applyImport));
        context.own(settings.onChange(LEARNED, text -> {
            if (!text.equals(book.learned())) load();
        }));
        for (var setting : List.of(MARKERS, MAX_MARKERS, ZONE_ONLY, RANGE, BEAM, SHOW_FOUND, COLOR))
            context.own(settings.onChange(setting, ignored -> refresh()));
        context.own(settings.onChange(HUD, ignored -> updateWidget()));
        context.own(settings.onChange(MENU_MARKS, ignored -> updateMarks()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> refresh()));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), EnigmaPatterns.FOUND, m -> find(false)));
        context.own(chat.on(context.featureId(), EnigmaPatterns.ALREADY, m -> find(true)));
        context.own(chat.on(context.featureId(), EnigmaPatterns.COUNT, m -> {
            boolean complete = book.missing() == 0;
            book.count(m.number("found"), m.number("total"));
            save();
            if (!complete && book.missing() == 0) complete();
        }));
        context.on(MenuChanged.class, e -> e.menu().ifPresent(this::read));
        context.service(SkyblockState.class).menu().ifPresent(this::read);
    }

    private void load() {
        Map<String, String> labels = new HashMap<>();
        for (String key : List.of("found", "found_at", "zones", "count", "guide", "pending"))
            tracker.label(key).ifPresent(value -> labels.put(key, value));
        book = SoulBook.restore(SoulCatalog.BUNDLED.souls(), settings.get(LEARNED), labels);
        refresh();
        updateWidget();
        updateMarks();
    }

    private void applyImport(String text) {
        if (text.isEmpty()) return;
        var result = SoulCatalog.imports(text);
        book.merge(result.souls());
        save();
        settings.reset(IMPORT);
        if (settings.get(ALERT)) alerts.line("Imported " + result.souls().size() + " souls (" + result.skipped() + " skipped)", 3);
    }

    private void save() {
        book.labels().forEach((key, value) -> {
            if (!tracker.label(key).orElse("").equals(value)) {
                if (value.isEmpty()) tracker.removeLabel(key);
                else tracker.setLabel(key, value);
            }
        });
        String global = book.learned();
        if (!settings.get(LEARNED).equals(global)) settings.set(LEARNED, global);
        refresh();
        updateMarks();
    }

    private String area() { return values.get(SkyblockValues.AREA).orElse(""); }

    private void find(boolean already) {
        boolean complete = book.missing() == 0;
        var hit = book.find(context.service(PlayerPosition.class).feet(), area(), already);
        save();
        if (!hit.fresh()) return;
        String name = hit.soul().map(Soul::name).orElse("");
        Map<String, Object> fields = new HashMap<>();
        fields.put("name", name);
        fields.put("zone", hit.soul().map(Soul::zone).filter(z -> !z.isEmpty()).orElse(area()));
        fields.put("found", (long) book.found());
        fields.put("total", (long) book.total());
        fields.put("learned", hit.learned());
        hit.soul().flatMap(Soul::pos).ifPresent(p -> {
            fields.put("x", p.x());
            fields.put("y", p.y());
            fields.put("z", p.z());
        });
        triggers.fire(SOUL_FOUND, Map.copyOf(fields));
        if (!complete && book.missing() == 0) complete();
        else if (settings.get(ALERT)) alerts.line("Enigma Soul " + book.found() + "/" + book.total()
                + (name.isEmpty() ? "" : ": " + name), 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void complete() {
        triggers.fire(ALL_FOUND, Map.of("total", (long) book.total()));
        if (settings.get(ALERT)) alerts.line("All Enigma Souls found", 3);
    }

    private static Optional<Item> item(MenuItem item) {
        var match = EnigmaPatterns.ITEM.compiled().matcher(item.name());
        if (!match.matches()) return Optional.empty();
        String name = match.group("name");
        try {
            name = SoulCatalog.clean(name);
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
        if (name.isEmpty()) return Optional.empty();
        // SkyHanni: a soul is missing only while its lore says so; every other soul item is found.
        for (String line : item.lore()) {
            if (EnigmaPatterns.MISSING.compiled().matcher(line).matches()) return Optional.of(new Item(name, false));
        }
        return Optional.of(new Item(name, true));
    }

    private static String navigationZone(Menu menu) {
        // The back arrow carries "To Rift Guide ➜ <zone>" in its lore (SkyHanni reads slot 39's first lore line).
        for (MenuItem item : menu.items()) {
            var texts = new ArrayList<String>(item.lore());
            texts.add(0, item.name());
            for (String text : texts) {
                var nav = RiftGuidePatterns.NAV.compiled().matcher(text);
                if (nav.matches() && nav.group("category") != null) return nav.group("category");
            }
        }
        for (MenuItem item : menu.items()) {
            if (EnigmaPatterns.ITEM.compiled().matcher(item.name()).matches()) continue;
            var zone = GuideBook.zone(item.name(), true);
            if (zone.isPresent()) return zone.get();
        }
        return "";
    }

    private void read(Menu menu) {
        var title = EnigmaPatterns.TITLE.compiled().matcher(menu.title());
        if (!title.matches()) return;
        // The generic Bazaar arrow title also matches these pages and reports "Enigma Souls" as detail.
        String zone = menu.titleDetail().filter(s -> !s.isBlank() && !EnigmaPatterns.TITLE.compiled().matcher(s).matches())
                .orElse(title.group("zone"));
        if (zone == null || RiftGuidePatterns.ROOT.compiled().matcher(zone).matches()) zone = navigationZone(menu);
        zone = GuideBook.zone(zone, true).orElse(zone);
        Map<String, Boolean> page = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (MenuItem slot : menu.items()) item(slot).ifPresent(i -> page.put(i.name, i.done));
        if (page.isEmpty()) return;
        try {
            zone = SoulCatalog.clean(zone);
        } catch (IllegalArgumentException invalid) {
            zone = "";
        }
        book.page(zone, page);
        save();
        updateWidget();
    }

    private void updateMarks() {
        if (marks != null) marks.close();
        marks = settings.get(MENU_MARKS) ? context.service(SlotOverlays.class)
                .addMenuSlots(context.featureId(), this::decorate) : null;
    }

    private Optional<SlotDecoration> decorate(MenuItem slot, Menu menu) {
        if (!EnigmaPatterns.TITLE.compiled().matcher(menu.title()).matches()) return Optional.empty();
        return item(slot).filter(i -> !i.done).map(i -> {
            boolean placed = book.named(i.name).flatMap(Soul::pos).isPresent();
            return new SlotDecoration(Optional.of(placed ? "●" : "?"), (placed ? PURPLE : DIM) & 0xFFFFFF,
                    OptionalInt.of(placed ? 0x50BB9AF7 : 0x35A9B1D6));
        });
    }

    private void refresh() {
        found.set((long) book.found());
        total.set((long) book.total());
        missing.set((long) book.missing());
        known.set(book.known());
        book.zone(area()).ifPresentOrElse(p -> zoneLeft.set((long) p.total() - p.done()), zoneLeft::clear);
        boolean rift = values.get(SkyblockValues.ISLAND).filter(RiftTime.ISLAND::equals).isPresent();
        boolean markers = rift && settings.get(MARKERS);
        boolean tick = markers && book.known() > 0 && (book.missing() > 0 || settings.get(SHOW_FOUND));
        if (tick && timer == null) timer = context.scheduler().every(20, this::refresh);
        if (!tick && timer != null) {
            timer.close();
            timer = null;
        }

        Optional<Vec3> feet = rift ? context.service(PlayerPosition.class).feet() : Optional.empty();
        Optional<String> zone = settings.get(ZONE_ONLY) ? Optional.of(area()) : Optional.empty();
        List<Soul> next = feet.map(p -> book.nearestMissing(p, settings.get(MAX_MARKERS).intValue(),
                zone, settings.get(RANGE))).orElse(List.of());
        if (next.isEmpty()) {
            nearest.clear();
            nearestDistance.clear();
        } else {
            Soul first = next.getFirst();
            nearest.set(first.label());
            nearestDistance.set(Math.round(first.distance(feet.orElseThrow()) * 10) / 10.0);
        }
        Map<Soul, Waypoint> shown = new LinkedHashMap<>();
        if (markers && feet.isPresent()) {
            int color = color(settings.get(COLOR));
            for (Soul s : next) shown.put(s, waypoint(s, color));
            if (settings.get(SHOW_FOUND)) {
                for (Soul s : book.nearbyFound(feet.get()))
                    shown.put(s, waypoint(s, color == PURPLE ? DIM : 0x80000000 | (color & 0xFFFFFF)));
            }
        }
        draw(shown);
    }

    private static int color(String text) {
        String hex = text.strip();
        if (!hex.matches("(?i)[a-f0-9]{6}(?:[a-f0-9]{2})?")) return PURPLE;
        return Integer.parseUnsignedInt(hex.length() == 6 ? "FF" + hex : hex, 16);
    }

    private static Waypoint waypoint(Soul soul, int argb) {
        var p = soul.pos().orElseThrow();
        return new Waypoint(soul.label(), p.x(), p.y(), p.z(), argb);
    }

    private void draw(Map<Soul, Waypoint> shown) {
        registered.entrySet().removeIf(e -> {
            if (e.getValue().waypoint.equals(shown.get(e.getKey()))) return false;
            e.getValue().handle.close();
            return true;
        });
        List<Shape> next = new ArrayList<>();
        shown.forEach((soul, w) -> {
            registered.computeIfAbsent(soul, key -> new Registration(w, context.service(Waypoints.class)
                    .temporary(RiftTime.ISLAND, w)));
            next.add(new Shape.Outline(Box.block(w.x(), w.y(), w.z()), w.argb(), false, true));
            if (!book.done(soul)) {
                if (settings.get(BEAM)) next.add(new Shape.Beam(w.center(), w.argb()));
                next.add(new Shape.Label(w.center().add(0, 1.5, 0), w.name(), w.argb(), true, true));
            }
        });
        if (!drawn.equals(next)) {
            drawn = List.copyOf(next);
            shapes.set(drawn);
        }
    }

    private void updateWidget() {
        if (widget != null) widget.close();
        widget = settings.get(HUD) ? context.service(Hud.class).add(HudWidget.builder("world.enigma_souls")
                .name("Enigma Souls").show(Show.WHEN_ACTIVE).activity(FOUND).content(this::card)
                .preview(FOUND, 31L).preview(TOTAL, 52L).preview(KNOWN, 40L)
                .preview(NEAREST, "Tough Bark Soul").preview(NEAREST_DISTANCE, 24.5)
                .preview(SkyblockValues.AREA, "Wyld Woods").preview(ZONE_LEFT, 3L).build()) : null;
    }

    private Element card(ValueReader reader) {
        if (reader.get(FOUND).isEmpty()) return Element.EMPTY;
        long done = reader.get(FOUND).orElseThrow();
        long max = reader.get(TOTAL).orElse(52L);
        // Quiet until the player has found one or has a list.
        if (done == 0 && reader.get(KNOWN).orElse(0L) == 0) return Element.EMPTY;
        Tone tone = done == max ? Tone.SUCCESS : Tone.ACCENT;
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Found", done + "/" + max, tone));
        rows.add(Ui.meter((float) done / max, tone));
        reader.get(NEAREST).ifPresent(name -> rows.add(Ui.row(name,
                reader.get(NEAREST_DISTANCE).map(d -> d + " m").orElse(""), tone)));
        String area = reader.get(SkyblockValues.AREA).orElse("");
        reader.get(ZONE_LEFT).ifPresent(left -> book.zone(area).ifPresent(p -> rows.add(Ui.row(area, p.encode(), tone))));
        if (done < max) {
            if (reader.get(KNOWN).orElse(0L) == 0) rows.add(Ui.hint("Find souls or import a list"));
            else if (!book.synced()) rows.add(Ui.hint("Open the Rift Guide to sync"));
        }
        return Ui.card("Enigma Souls", rows.toArray(Element[]::new));
    }

    private void close() {
        if (timer != null) timer.close();
        if (marks != null) marks.close();
        if (widget != null) widget.close();
        registered.values().forEach(r -> r.handle.close());
        registered.clear();
    }
}
