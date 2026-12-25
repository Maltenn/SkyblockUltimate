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
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.ButtonSpots.Spot;
import io.github.maltenn.skyblockultimate.features.world.SoulCatalog.Soul;
import io.github.maltenn.skyblockultimate.features.world.collect.Lead;
import io.github.maltenn.skyblockultimate.features.world.collect.LeadLine;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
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
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 0, 0, 500);
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", true);
    public static final Setting<Boolean> SHOW_FOUND = Setting.toggle(PREFIX + "show_found", false).more();
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> MENU_MARKS = Setting.toggle(PREFIX + "menu_marks", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false).more();
    public static final Setting<Boolean> BUTTONS = Setting.toggle(PREFIX + "buttons", true);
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
    static final ValueKey<Boolean> GUIDING = ValueKey.of("world.enigma_guiding", Boolean.class);
    static final ValueKey<Long> BUTTONS_HIT = ValueKey.of("world.enigma_buttons", Long.class);
    static final ValueKey<Long> BUTTONS_HERE = ValueKey.of("world.enigma_buttons_here", Long.class);
    static final Id SOUL_FOUND = Id.of("world.enigma_soul_found");
    static final Id ALL_FOUND = Id.of("world.enigma_all_found");
    private static final int PURPLE = 0xFFBB9AF7;
    private static final int DIM = 0x80A9B1D6;
    static final long LASTS = Duration.ofMinutes(30).toMillis();
    /** How close a missing soul has to be for a mark while nobody looks for souls. */
    static final int PASSING_BY = 24;
    private static final String BLOWGUN = "BERBERIS_BLOWGUN";
    /** How long the buttons lead after the last one, how close the guide has to come first, and where they are drawn. */
    static final long PRESSING = Duration.ofMinutes(10).toMillis();
    private static final double BUTTONS_NEAR = 48, BUTTONS_SEEN = 15, IN_PLACE = 2.5;
    /** A shot reaches its button and the button is let go again within this. */
    private static final long SHOT = 2500;
    private static final Kept<ButtonBook> PRESSED = new Kept<>(ButtonBook::new);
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
    private Lead<Spot> places;
    private LeadLine line;
    /** While the player hunts, and for a line that is there on every visit because they want it so. */
    private GuideLines.Line hunting, always;
    private InstantSource clock;
    private AtomicLong until;
    private boolean hunts;
    /** Whether the guide leads now, and so draws the way to the next one. */
    private boolean leads;
    private ButtonBook buttons;
    private Mobs mobs;
    private Subscription scan;
    private long pressing, shot;
    /** Until when the guide's own arrival leads to the buttons; past and not 0, they rest until the player has left. */
    private long led;
    /** Whether the way goes from button to button, and not to a soul. */
    private boolean pressesNow;
    private Subscription timer;
    private Subscription widget;
    private Subscription marks;
    private SoulBook book;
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
    private ValuePublisher<Boolean> guiding;
    private ValuePublisher<Long> buttonsHit, buttonsHere;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_enigma"));
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        lead = new Lead<>(context.service(WalkedPaths.class), settings, s -> s.pos().orElseThrow().center(), Soul::distance, false);
        places = new Lead<>(context.service(WalkedPaths.class), settings, Spot::feet, Spot::distance, false);
        line = new LeadLine(context);
        mobs = context.service(Mobs.class);
        var lines = context.service(GuideLines.class);
        hunting = context.own(lines.join(context.featureId(), GuideLines.Rank.STARTED, this::refresh));
        always = context.own(lines.join(context.featureId(), GuideLines.Rank.COLLECTIBLE, this::refresh));
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        UNTIL.open(context);
        PRESSED.open(context);
        found = context.own(values.publish(FOUND));
        total = context.own(values.publish(TOTAL));
        missing = context.own(values.publish(MISSING));
        known = context.own(values.publish(KNOWN));
        nearest = context.own(values.publish(NEAREST));
        nearestDistance = context.own(values.publish(NEAREST_DISTANCE));
        zoneLeft = context.own(values.publish(ZONE_LEFT));
        guiding = context.own(values.publish(GUIDING));
        buttonsHit = context.own(values.publish(BUTTONS_HIT));
        buttonsHere = context.own(values.publish(BUTTONS_HERE));
        context.own(this::close);
        load();
        applyImport(settings.get(IMPORT));
        context.own(settings.onChange(IMPORT, this::applyImport));
        context.own(settings.onChange(LEARNED, text -> {
            if (!text.equals(book.learned())) load();
        }));
        for (var setting : List.of(HUNTING_ONLY, MARKERS, MAX_MARKERS, ZONE_ONLY, RANGE, BEAM, SHOW_FOUND, COLOR, BUTTONS))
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
        context.own(chat.on(context.featureId(), EnigmaPatterns.BUTTON, m -> counted(m.number("count"))));
        context.own(chat.on(context.featureId(), EnigmaPatterns.BUTTONS_DONE, m -> counted(ButtonBook.TOTAL)));
        context.on(BlockUsed.class, use -> {
            if (settings.get(BUTTONS)) buttons.press(SoulCatalog.Pos.block(use.position()), true, clock.millis());
        });
        context.on(ItemUsed.class, use -> {
            if (use.item().id().equals(BLOWGUN)) shoot(use.eye());
        });
        context.on(MobsUpdated.class, ignored -> shots());
        context.on(MenuChanged.class, e -> e.menu().ifPresent(this::read));
        context.service(SkyblockState.class).menu().ifPresent(this::read);
    }

    /** The player deals with souls now. */
    private void look() { until.set(clock.millis() + LASTS); }

    private Optional<Soul> buttonSoul() {
        return book.named("Dreadfarm", "Buttons").filter(s -> s.pos().isPresent() && !book.done(s));
    }

    private void counted(long number) {
        if (!settings.get(BUTTONS)) return;
        boolean complete = buttons.complete();
        buttons.counted(number, clock.millis());
        if (buttonSoul().isEmpty()) return;
        look();
        pressing = clock.millis() + PRESSING;
        if (!complete && buttons.complete() && settings.get(ALERT)) alerts.line("All 56 buttons hit · now the soul", 3);
        refresh();
    }

    /** Buttons are only read for a moment after a shot beside them. */
    private void shoot(Vec3 eye) {
        if (!settings.get(BUTTONS) || buttons.complete() || buttonSoul().isEmpty()
                || ButtonSpots.ALL.stream().noneMatch(s -> s.distance(eye) <= BUTTONS_SEEN)) return;
        shot = clock.millis() + SHOT;
        if (scan != null) return;
        var need = mobs.need();
        var watch = mobs.watchBlocks(Set.of("minecraft:oak_button"), 24, 12);
        scan = () -> {
            watch.close();
            need.close();
        };
    }

    private void shots() {
        if (scan == null) return;
        if (clock.millis() >= shot) {
            endShot();
            return;
        }
        boolean seen = false;
        for (var button : ButtonSpots.BUTTONS) {
            if (!mobs.blockPowered(new Vec3(button.x(), button.y(), button.z())).orElse(false)) continue;
            buttons.press(button, false, clock.millis());
            seen = true;
        }
        if (seen) refresh();
    }

    private void endShot() {
        if (scan != null) scan.close();
        scan = null;
    }

    /**
     * From a counted button on, or while the player is beside them because the guide led there. Ten minutes without a
     * button end either, until the next one counts or the player has been away.
     */
    private boolean pressing(Optional<Vec3> feet) {
        if (!settings.get(BUTTONS) || !leads || feet.isEmpty() || buttonSoul().isEmpty()) return false;
        long now = clock.millis();
        if (now < pressing) return true;
        Vec3 at = feet.get();
        if (ButtonSpots.ALL.stream().noneMatch(s -> s.distance(at) <= BUTTONS_NEAR)) {
            led = 0;
            return false;
        }
        // While buttons lead, the next soul is always theirs: only the soul line may start this.
        if (led == 0 && pressesNow) led = now;
        else if (led == 0 && next.equals(buttonSoul())) led = now + PRESSING;
        return now < led;
    }

    /** Where buttons are left, or the soul once all are hit. */
    private List<Spot> spots(Vec3 feet) {
        if (buttons.complete()) return List.of(new Spot("", buttonSoul().orElseThrow().pos().orElseThrow().center(), List.of()));
        return ButtonSpots.ALL.stream().filter(s -> !buttons.left(s).isEmpty())
                .sorted(Comparator.comparingDouble(s -> s.distance(feet))).toList();
    }

    private void load() {
        until = UNTIL.of(values);
        buttons = PRESSED.of(values);
        pressing = led = 0;
        Map<String, String> labels = new HashMap<>();
        for (String key : List.of("found", "found_at", "zones", "count", "guide", "pending"))
            tracker.label(key).ifPresent(value -> labels.put(key, value));
        lead.clear();
        book = SoulBook.restore(SoulCatalog.BUNDLED.souls(), settings.get(LEARNED), labels);
        refresh();
        updateWidget();
        updateMarks();
    }

    private void applyImport(String text) {
        if (text.isEmpty()) return;
        var result = SoulCatalog.imports(text);
        book.merge(result.souls());
        if (!result.souls().isEmpty()) look();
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
        look();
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
        look();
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
        buttons.settle(clock.millis());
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
        leads = markers && guides;
        boolean presses = pressing(feet);
        if (presses != pressesNow) {
            pressesNow = presses;
            if (presses) lead.follow(null, false);
            else places.clear();
        }
        // When a hunt ends, a guide that goes before our line without one takes it here, before we look.
        if (!hunts) hunting.rest();
        if (presses) {
            var left = spots(feet.orElseThrow());
            if (ground().waits()) places.pause(feet.get(), left);
            else places.choose(feet.get(), left, true);
        } else if (feet.isEmpty()) lead.rest();
        // Nobody looks for souls, or another guide leads: the nearest counts, our line waits.
        else if (!leads || ground().waits()) lead.pause(feet.get(), missing);
        else lead.choose(feet.get(), missing, true);
        List<Soul> ahead = presses ? buttonSoul().stream().toList() : lead.marked(missing, settings.get(MAX_MARKERS).intValue());
        next = ahead.stream().findFirst();
        if (!presses) {
            buttonsHit.clear();
            buttonsHere.clear();
        }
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
            int color = color(settings.get(COLOR));
            for (Soul s : ahead) if (guides || s.distance(feet.get()) <= PASSING_BY) shown.put(s, waypoint(s, color));
            if (settings.get(SHOW_FOUND)) {
                for (Soul s : book.nearbyFound(feet.get()))
                    shown.put(s, waypoint(s, color == PURPLE ? DIM : 0x80000000 | (color & 0xFFFFFF)));
            }
        }
        List<Shape> marks = presses ? marks(feet.get(), color(settings.get(COLOR))) : List.of();
        if (presses && !buttons.complete()) shown.remove(ahead.getFirst());
        draw(shown, guides, marks);
    }

    /** The buttons left around the player, and how many wait at the next place. */
    private List<Shape> marks(Vec3 feet, int color) {
        buttonsHit.set((long) buttons.count());
        List<Shape> looks = new ArrayList<>();
        long here = 0;
        if (!buttons.complete()) {
            for (Spot spot : ButtonSpots.ALL) {
                if (spot.distance(feet) > BUTTONS_SEEN) continue;
                for (var b : buttons.left(spot)) looks.add(new Shape.Outline(Box.block(b.x(), b.y(), b.z()), color, false, true));
            }
            Spot to = places.target();
            if (to != null) {
                int left = buttons.left(to).size();
                if (to.distance(feet) <= BUTTONS_SEEN) here = left;
                if (to.distance(feet) > IN_PLACE) {
                    if (settings.get(BEAM)) looks.add(new Shape.Beam(to.feet(), color));
                    looks.add(new Shape.Label(to.feet().add(0, 1.5, 0), left == 1 ? "1 button" : left + " buttons", color, true, true));
                }
            }
        }
        if (here > 0) buttonsHere.set(here);
        else buttonsHere.clear();
        return looks;
    }

    /** Also while the player stands still: ways load in the background. */
    private void follow() {
        Vec3 feet = leads ? context.service(PlayerPosition.class).feet().orElse(null) : null;
        Lead<?> now = pressesNow ? places : lead;
        var way = now.follow(feet, feet != null);
        if (feet == null) {
            hunting.rest();
            always.rest();
        } else {
            ground().lead(!way.isEmpty() || ground().leads() && now.there(feet));
            if (hunts) always.rest();
        }
        line.show(way, color(settings.get(COLOR)));
    }

    private GuideLines.Line ground() { return hunts ? hunting : always; }

    private void step() {
        follow();
        if ((pressesNow ? places : lead).news()) refresh();
    }

    private static int color(String text) {
        String hex = text.strip();
        if (!HexColor.valid(hex)) return PURPLE;
        return Integer.parseUnsignedInt(hex.length() == 6 ? "FF" + hex : hex, 16);
    }

    /** A question mark until the Rift Guide has said that this profile still needs the soul. */
    private String doubt(Soul soul) { return book.checked(soul) ? "" : "?"; }

    private Waypoint waypoint(Soul soul, int argb) {
        var p = soul.pos().orElseThrow();
        return new Waypoint(soul.label() + (book.done(soul) ? "" : doubt(soul)), p.x(), p.y(), p.z(), argb);
    }

    private void draw(Map<Soul, Waypoint> shown, boolean guides, List<Shape> marks) {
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
                looks.add(new Shape.Label(w.center().add(0, 1.5, 0), w.name(), w.argb(), true, true));
            }
        });
        looks.addAll(marks);
        if (!drawn.equals(looks)) {
            drawn = List.copyOf(looks);
            shapes.set(drawn);
        }
    }

    private void updateWidget() {
        if (widget != null) widget.close();
        widget = settings.get(HUD) ? context.service(Hud.class).add(HudWidget.builder("world.enigma_souls")
                .name("Enigma Souls").show(Show.WHEN_ACTIVE).activity(FOUND, GUIDING).content(this::card)
                .preview(GUIDING, true).preview(FOUND, 31L).preview(TOTAL, 52L).preview(KNOWN, 40L)
                .preview(NEAREST, "Tough Bark Soul").preview(NEAREST_DISTANCE, 24.5)
                .preview(SkyblockValues.AREA, "Wyld Woods").preview(ZONE_LEFT, 3L).build()) : null;
    }

    private Element card(ValueReader reader) {
        if (reader.get(FOUND).isEmpty() || !reader.get(GUIDING).orElse(false)) return Element.EMPTY;
        long done = reader.get(FOUND).orElseThrow();
        long max = reader.get(TOTAL).orElse(52L);
        // Quiet until the player has found one, read a Guide page, hit a button or brought places along.
        if (done == 0 && !book.synced() && !book.hasWanted() && reader.get(BUTTONS_HIT).isEmpty()) return Element.EMPTY;
        Tone tone = done == max ? Tone.SUCCESS : Tone.ACCENT;
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Found", done + "/" + max, tone));
        rows.add(Ui.meter((float) done / max, tone));
        reader.get(NEAREST).ifPresent(name -> rows.add(Ui.row(name + next.map(this::doubt).orElse(""),
                reader.get(NEAREST_DISTANCE).map(d -> d + " m").orElse(""), tone)));
        var pressed = reader.get(BUTTONS_HIT);
        var here = reader.get(BUTTONS_HERE);
        if (pressed.isPresent()) {
            rows.add(Ui.row("Buttons", pressed.get() + "/" + ButtonBook.TOTAL, tone));
            here.ifPresent(left -> rows.add(Ui.row("Left here", Long.toString(left), tone)));
            if (buttons.unknown() > 0) rows.add(Ui.hint(buttons.unknown() + " hit before, marked too"));
        }
        String area = reader.get(SkyblockValues.AREA).orElse("");
        reader.get(ZONE_LEFT).ifPresent(left -> book.zone(area).ifPresent(p -> rows.add(Ui.row(area, p.encode(), tone))));
        if (done < max) {
            if (reader.get(KNOWN).orElse(0L) == 0) rows.add(Ui.hint("Find souls or import a list"));
            else if (!book.synced()) rows.add(Ui.hint("Open the Rift Guide to sync"));
            else if (next.isEmpty()) rows.add(Ui.hint("Open more areas in the Rift Guide"));
            else if (!book.checked(next.get())) rows.add(Ui.hint("Not checked in the Rift Guide"));
        }
        return Ui.card("Enigma Souls", rows.toArray(Element[]::new));
    }

    private void close() {
        endShot();
        if (timer != null) timer.close();
        if (marks != null) marks.close();
        if (widget != null) widget.close();
        registered.values().forEach(r -> r.handle.close());
        registered.clear();
    }
}
