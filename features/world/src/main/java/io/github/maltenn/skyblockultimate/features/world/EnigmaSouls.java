package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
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
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.SoulCatalog.Soul;
import io.github.maltenn.skyblockultimate.features.world.collect.Lead;
import io.github.maltenn.skyblockultimate.features.world.collect.LeadLine;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Local checklist, Guide annotations and temporary destinations on the Rift. The card and the way to the next soul
 * come with a find, a Guide page or an import and leave half an hour after the last one, since most visits to the
 * Rift are for something else. Until then a missing soul only gets a small mark when one is near and in sight.
 */
@RegisterFeature(id = "world.enigma_souls", islands = {"rift"})
public final class EnigmaSouls implements Feature {
    private static final String PREFIX = "world.enigma_souls.";
    public static final Setting<Boolean> HUNTING_ONLY = Setting.toggle(PREFIX + "hunting_only", true);
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<Long> MAX_MARKERS = Setting.wholeNumber(PREFIX + "max_markers", 3, 1, 52);
    public static final Setting<Boolean> ZONE_ONLY = Setting.toggle(PREFIX + "zone_only", false).more();
    public static final Setting<Boolean> VISITED_ONLY = Setting.toggle(PREFIX + "visited_only", true).more();
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 0, 0, 500);
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", true);
    /** The name says what a soul needs. */
    public static final Setting<String> MARK = MarkStyle.place(PREFIX + "mark", MarkStyle.BOTH);
    public static final Setting<Boolean> SHOW_FOUND = Setting.toggle(PREFIX + "show_found", false).more();
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> MENU_MARKS = Setting.toggle(PREFIX + "menu_marks", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false).more();
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "FFBB9AF7");
    public static final Setting<String> IMPORT = Setting.text(PREFIX + "import", "");
    static final Setting<String> LEARNED = Setting.text(PREFIX + "learned", "");

    static final ValueKey<Long> FOUND = ValueKey.of("world.enigma_found", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("world.enigma_total", Long.class);
    static final ValueKey<Long> MISSING = ValueKey.of("world.enigma_missing", Long.class);
    static final ValueKey<Long> KNOWN = ValueKey.of("world.enigma_known", Long.class);
    static final ValueKey<String> NEAREST = ValueKey.of("world.enigma_nearest", String.class);
    static final ValueKey<Double> NEAREST_DISTANCE = ValueKey.of("world.enigma_nearest_distance", Double.class);
    static final ValueKey<Long> ZONE_LEFT = ValueKey.of("world.enigma_zone_left", Long.class);
    static final ValueKey<Long> LATER = ValueKey.of("world.enigma_later", Long.class);
    static final ValueKey<Boolean> GUIDING = ValueKey.of("world.enigma_guiding", Boolean.class);
    static final Id SOUL_FOUND = Id.of("world.enigma_soul_found");
    static final Id ALL_FOUND = Id.of("world.enigma_all_found");
    private static final int PURPLE = 0xFFBB9AF7;
    private static final int DIM = 0x80A9B1D6;
    static final long LASTS = Duration.ofMinutes(30).toMillis();
    /** How close a missing soul has to be for a mark while nobody looks for souls. */
    static final int PASSING_BY = 24;
    /** How close a soul has to be for its mark while the player has not brought what it asks for. */
    private static final int NEEDS_BLOCKS = 48;
    /** Until when this profile is looking for souls. */
    private static final Kept<AtomicLong> UNTIL = new Kept<>(AtomicLong::new);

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
    private Lead<Soul> lead;
    private LeadLine line;
    /** While the player hunts, and for a line that is there on every visit because they want it so. */
    private GuideLines.Line hunting, always;
    private InstantSource clock;
    private AtomicLong until;
    private Doing doing;
    private boolean hunts;
    /** Whether the guide leads now, and so draws the way to the next one. */
    private boolean leads;
    private Subscription timer;
    private Subscription widget;
    private Subscription marks;
    private SoulBook book;
    /** The furthest part of the Rift this profile has been to, and what the player carries, null before it was seen. */
    private int stage;
    private InventorySnapshot inventory;
    /** The zone of the Guide page that was read last. */
    private String pageZone = "";
    private Optional<Soul> next = Optional.empty();
    private ValuePublisher<Long> found;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> missing;
    private ValuePublisher<Long> known;
    private ValuePublisher<String> nearest;
    private ValuePublisher<Double> nearestDistance;
    private ValuePublisher<Long> zoneLeft;
    private ValuePublisher<Long> later;
    private ValuePublisher<Boolean> guiding;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_enigma"));
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        shapes.category(MarkerLook.HELPERS);
        lead = new Lead<>(context.service(WalkedPaths.class), settings, s -> s.pos().orElseThrow().center(), Soul::distance, false);
        line = new LeadLine(context);
        var lines = context.service(GuideLines.class);
        hunting = context.own(lines.join(context.featureId(), GuideLines.Rank.STARTED, this::refresh));
        always = context.own(lines.join(context.featureId(), GuideLines.Rank.COLLECTIBLE, this::refresh));
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        doing = context.service(Doing.class);
        UNTIL.open(context);
        found = context.own(values.publish(FOUND));
        total = context.own(values.publish(TOTAL));
        missing = context.own(values.publish(MISSING));
        known = context.own(values.publish(KNOWN));
        nearest = context.own(values.publish(NEAREST));
        nearestDistance = context.own(values.publish(NEAREST_DISTANCE));
        zoneLeft = context.own(values.publish(ZONE_LEFT));
        later = context.own(values.publish(LATER));
        guiding = context.own(values.publish(GUIDING));
        context.own(this::close);
        load();
        applyImport(settings.get(IMPORT));
        context.own(settings.onChange(IMPORT, this::applyImport));
        context.own(settings.onChange(LEARNED, text -> {
            if (!text.equals(book.learned())) load();
        }));
        for (var setting : List.of(HUNTING_ONLY, MARKERS, MAX_MARKERS, ZONE_ONLY, VISITED_ONLY, RANGE, BEAM, SHOW_FOUND, COLOR))
            context.own(settings.onChange(setting, ignored -> refresh()));
        context.own(settings.onChange(HUD, ignored -> updateWidget()));
        context.own(settings.onChange(MENU_MARKS, ignored -> updateMarks()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> refresh()));
        // A tick later: both features refresh each other.
        context.own(values.observe(RiftButtons.HIT, ignored -> context.scheduler().after(1, this::refresh)));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), EnigmaPatterns.FOUND, m -> find(false)));
        context.own(chat.on(context.featureId(), EnigmaPatterns.ALREADY, m -> find(true)));
        context.own(chat.on(context.featureId(), EnigmaPatterns.COUNT, m -> {
            boolean complete = book.missing() == 0;
            book.count(m.number("found"), m.number("total"));
            save();
            if (!complete && book.missing() == 0) complete();
        }));
        context.on(InventorySnapshot.class, e -> inventory = e);
        context.on(MenuChanged.class, e -> e.menu().ifPresent(this::read));
        context.service(SkyblockState.class).menu().ifPresent(this::read);
        context.own(doing.onChange(this::picked));
        picked();
    }

    /** @param clear the player asked, or it is not the first: one soul may be picked up on the way to something else */
    private void look(boolean clear) {
        boolean again = clock.millis() < until.get();
        until.set(clock.millis() + LASTS);
        doing.did(Activity.SOULS, clear || again ? Doing.SURE : Doing.LIKELY);
    }

    private void picked() {
        if (doing.picked().filter(Activity.SOULS::equals).isEmpty() || clock.millis() < until.get()) return;
        look(true);
        refresh();
    }

    private static SoulBook saved(Tracker tracker, Settings settings) {
        Map<String, String> labels = new HashMap<>();
        for (String key : List.of("found", "found_at", "zones", "count", "guide", "pending"))
            tracker.label(key).ifPresent(value -> labels.put(key, value));
        return SoulBook.restore(SoulCatalog.BUNDLED.souls(), settings.get(LEARNED), labels);
    }

    /** Whether this profile is known to have the soul behind the wooden buttons. */
    static boolean buttonsFound(FeatureContext context) {
        var book = saved(context.service(Trackers.class).tracker(Id.of("world_enigma")), context.service(Settings.class));
        return book.named("Dreadfarm", RiftButtons.NAME).filter(book::done).isPresent();
    }

    /** While {@link RiftButtons} leads from button to button, it also marks the soul at their end. */
    private boolean buttonsLead() {
        return values.get(RiftButtons.HIT).isPresent() && settings.get(RiftButtons.MARKERS);
    }

    private void load() {
        until = UNTIL.of(values);
        lead.clear();
        book = saved(tracker, settings);
        stage = Math.max(SoulReach.parse(tracker.label("stage").orElse("")), book.furthest());
        refresh();
        updateWidget();
        updateMarks();
    }

    private void applyImport(String text) {
        if (text.isEmpty()) return;
        var result = SoulCatalog.imports(text);
        book.merge(result.souls());
        if (!result.souls().isEmpty()) look(true);
        save();
        settings.reset(IMPORT);
        alerts.chat(result.souls().isEmpty() ? "No soul in that text. Write them as name=x,y,z"
                : "Added " + result.souls().size() + " Enigma Souls"
                        + (result.skipped() > 0 ? ", " + result.skipped() + " not understood" : ""));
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
        look(false);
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
        try {
            zone = SoulCatalog.clean(zone);
        } catch (IllegalArgumentException invalid) {
            zone = "";
        }
        pageZone = zone;
        if (page.isEmpty()) return;
        book.page(zone, page);
        look(true);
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
            boolean placed = book.named(pageZone, i.name).flatMap(Soul::pos).isPresent();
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
        hunts = rift && clock.millis() < until.get();
        boolean guides = rift && (hunts || !settings.get(HUNTING_ONLY));
        guiding.set(guides);
        // A hunt also has to end where nothing is marked.
        boolean tick = hunts || markers && (book.hasWanted() || settings.get(SHOW_FOUND) && book.known() > 0);
        if (tick && timer == null) {
            var looks = context.scheduler().every(20, this::refresh);
            var steps = context.scheduler().every(10, this::step);
            timer = () -> {
                looks.close();
                steps.close();
            };
        }
        if (!tick && timer != null) {
            timer.close();
            timer = null;
        }

        Optional<Vec3> feet = rift ? context.service(PlayerPosition.class).feet() : Optional.empty();
        Optional<String> zone = settings.get(ZONE_ONLY) ? Optional.of(area()) : Optional.empty();
        List<Soul> missing = feet.map(p -> book.nearestMissing(p, Integer.MAX_VALUE, zone, settings.get(RANGE))).orElse(List.of());
        if (buttonsLead()) missing = missing.stream().filter(s -> !s.name().equals(RiftButtons.NAME)).toList();
        if (rift) reached();
        List<Soul> open = missing;
        // Places the player added themselves always count.
        if (settings.get(VISITED_ONLY)) open = missing.stream().filter(s -> s.source() != SoulCatalog.Source.BUNDLED
                || SoulReach.stage(s.zone()) <= stage).toList();
        // A player whose visits we never saw gets all of them rather than none.
        if (open.isEmpty()) open = missing;
        long behind = missing.size() - open.size();
        if (behind == 0) later.clear();
        else later.set(behind);
        List<Soul> ready = open.stream().filter(s -> needs(s) == null).toList();
        List<Soul> unprepared = ready.isEmpty() ? List.of() : open.stream().filter(s -> needs(s) != null).toList();
        missing = ready.isEmpty() ? open : ready;
        leads = markers && guides;
        // When a hunt ends, a guide that goes before our line without one takes it here, before we look.
        if (!hunts) hunting.rest();
        if (feet.isEmpty()) lead.rest();
        // Nobody looks for souls, or another guide leads: the nearest counts, our line waits.
        else if (!leads || ground().waits()) lead.pause(feet.get(), missing);
        else lead.choose(feet.get(), missing, true);
        List<Soul> ahead = lead.marked(missing, settings.get(MAX_MARKERS).intValue());
        next = ahead.stream().findFirst();
        follow();
        if (next.isEmpty()) {
            nearest.clear();
            nearestDistance.clear();
        } else {
            Soul first = next.get();
            nearest.set(first.label());
            nearestDistance.set(Math.round(first.distance(feet.orElseThrow()) * 10) / 10.0);
        }
        Map<Soul, Waypoint> shown = new LinkedHashMap<>();
        if (markers && feet.isPresent()) {
            int color = ColorCode.of(settings.get(COLOR), COLOR);
            for (Soul s : ahead) if (guides || s.distance(feet.get()) <= PASSING_BY) shown.put(s, waypoint(s, color));
            for (Soul s : unprepared)
                if (s.distance(feet.get()) <= (guides ? NEEDS_BLOCKS : PASSING_BY)) shown.put(s, waypoint(s, DIM));
            if (settings.get(SHOW_FOUND)) {
                for (Soul s : book.nearbyFound(feet.get()))
                    shown.put(s, waypoint(s, color == PURPLE ? DIM : 0x80000000 | (color & 0xFFFFFF)));
            }
        }
        draw(shown, guides);
    }

    /** Being in a part of the Rift proves that it is open, and so are those before it. */
    private void reached() {
        int next = Math.max(SoulReach.reached(area()), book.furthest());
        if (next <= stage) return;
        stage = next;
        tracker.setLabel("stage", Integer.toString(stage));
    }

    private String needs(Soul soul) { return SoulReach.needs(soul.name(), inventory); }

    /** Also while the player stands still: ways load in the background. */
    private void follow() {
        Vec3 feet = leads ? context.service(PlayerPosition.class).feet().orElse(null) : null;
        var way = lead.follow(feet, feet != null);
        if (feet == null) {
            hunting.rest();
            always.rest();
        } else {
            ground().lead(!way.isEmpty() || ground().leads() && lead.there(feet));
            if (hunts) always.rest();
        }
        line.show(way, ColorCode.of(settings.get(COLOR), COLOR));
    }

    private GuideLines.Line ground() { return hunts ? hunting : always; }

    private void step() {
        follow();
        if (lead.news()) refresh();
    }

    /** A note until the Rift Guide has said that this profile still needs the soul. */
    private String doubt(Soul soul) { return book.checked(soul) ? "" : " (not checked)"; }

    private Waypoint waypoint(Soul soul, int argb) {
        var p = soul.pos().orElseThrow();
        return new Waypoint(soul.label(), p.x(), p.y(), p.z(), argb);
    }

    private void draw(Map<Soul, Waypoint> shown, boolean guides) {
        registered.entrySet().removeIf(e -> {
            if (e.getValue().waypoint.equals(shown.get(e.getKey()))) return false;
            e.getValue().handle.close();
            return true;
        });
        List<Shape> looks = new ArrayList<>();
        shown.forEach((soul, w) -> {
            registered.computeIfAbsent(soul, key -> new Registration(w, context.service(Waypoints.class)
                    .temporary(RiftTime.ISLAND, w)));
            looks.add(new Shape.Outline(Box.block(w.x(), w.y(), w.z()), w.argb(), false, guides || book.done(soul)));
            if (guides && !book.done(soul)) {
                if (settings.get(BEAM) && next.filter(soul::equals).isPresent()) looks.add(new Shape.Beam(w.center(), w.argb()));
                // A waypoint's own name has no room for it.
                String needs = needs(soul);
                looks.add(new Shape.Label(w.center().add(0, 1.5, 0), w.name() + (needs == null ? "" : " · needs " + needs) + doubt(soul), w.argb(), true, true));
            }
        });
        if (!drawn.equals(looks)) {
            drawn = List.copyOf(looks);
            shapes.set(drawn);
        }
    }

    private void updateWidget() {
        if (widget != null) widget.close();
        widget = settings.get(HUD) ? context.service(Hud.class).add(HudWidget.builder("world.enigma_souls").hiddenByDefault()
                .name("Enigma Souls").show(Show.WHEN_ACTIVE).activity(FOUND, GUIDING).content(this::card)
                .preview(GUIDING, true).preview(FOUND, 31L).preview(TOTAL, 52L).preview(KNOWN, 40L)
                .preview(NEAREST, "Tough Bark Soul").preview(NEAREST_DISTANCE, 24.5)
                .preview(SkyblockValues.AREA, "Wyld Woods").preview(ZONE_LEFT, 3L).build()) : null;
    }

    private Element card(ValueReader reader) {
        if (reader.get(FOUND).isEmpty() || !reader.get(GUIDING).orElse(false)) return Element.EMPTY;
        long done = reader.get(FOUND).orElseThrow();
        long max = reader.get(TOTAL).orElse(52L);
        // Quiet until the player has found one, read a Guide page or brought places along.
        if (done == 0 && !book.synced() && !book.hasWanted()) return Element.EMPTY;
        Tone tone = done == max ? Tone.SUCCESS : Tone.ACCENT;
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.keyRow("Found", done + "/" + max));
        rows.add(Ui.meter((float) done / max, tone));
        reader.get(NEAREST).ifPresent(name -> rows.add(Ui.row(name + next.map(this::doubt).orElse(""),
                reader.get(NEAREST_DISTANCE).map(d -> Math.round(d) + " m").orElse(""))));
        String area = reader.get(SkyblockValues.AREA).orElse("");
        reader.get(ZONE_LEFT).ifPresent(left -> book.zone(area).ifPresent(p -> rows.add(Ui.row(area, p.encode()))));
        if (done < max) {
            if (reader.get(KNOWN).orElse(0L) == 0) rows.add(Ui.hint("Find a soul, or paste a list in the settings"));
            else if (!book.synced()) rows.add(Ui.hint("Open the Rift Guide to see what you miss"));
            else if (next.isEmpty()) rows.add(Ui.hint("Open more areas in the Rift Guide"));
            else if (!book.checked(next.get())) rows.add(Ui.hint("Open its area in the Rift Guide to check it"));
            else reader.get(LATER).ifPresent(n -> rows.add(Ui.hint(n + " more further in")));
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
