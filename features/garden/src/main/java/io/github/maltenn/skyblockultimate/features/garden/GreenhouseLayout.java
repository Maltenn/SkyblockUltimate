package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.*;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.garden.GreenhousePlan.Spot;
import java.time.InstantSource;
import java.util.*;
import java.util.function.UnaryOperator;

/** Shows a Greenhouse layout in the beds, one of ours or a pasted one. Each plot has its own, so several Greenhouses can differ. */
@RegisterFeature(id = "garden.greenhouse_layout")
public final class GreenhouseLayout implements Feature, ModCommands.Command {
    private static final String ID = "garden.greenhouse_layout";
    public static final Setting<Boolean> SPOTS = Setting.toggle(ID + ".spots", true);
    public static final Setting<Boolean> FOCUS = Setting.toggle(ID + ".focus", true);
    public static final Setting<Boolean> CARD = Setting.toggle(ID + ".card", true);
    public static final Setting<Long> OPACITY = Setting.wholeNumber(ID + ".opacity", 60, 20, 100);
    public static final Setting<String> SAVED = Setting.text(ID + ".saved", "").more();
    /** Crops still to plant or in the wrong place, while the player is by the beds of a layout that is not finished. */
    public static final ValueKey<Long> LEFT = ValueKey.of(ID + "_left", Long.class);
    public static final Id DONE = Id.of(ID + "_done");

    private static final String LAST = "last";
    private static final int GREEN = 0xff4fd6a8, RED = 0xffff6b6b, AMBER = 0xffffc870, EDGE = 0x50ffffff;
    /** Blocks from a plot's centre: where marks show, and where a layout can be put down. */
    private static final int NEAR = 24, BY_THE_BEDS = 14;
    /** After a warp or a plot teleport the stands of planted crops come in a little after the ground. */
    private static final long MARKS_AFTER = 2000, NEWS_AFTER = 6000;
    private static final int MOST_LABELS = 6;
    private static final int BRIGHT = 90, FAINT = 25;
    private static final String HELP = "See your layouts with /sbu greenhouse edit";
    private static final String NONE = "Name a mutation: /sbu greenhouse show gloomgourd. Or copy a layout's link, then /sbu greenhouse paste";
    private static final List<String> WORDS = List.of("show", "paste", "here", "save", "left", "right", "mirror", "need", "hide", "edit");

    /** For shopping elsewhere: what the beds looked like when last seen. */
    private static final class Memory {
        GreenhouseCheck check;
    }

    private static final Kept<Memory> KEPT = new Kept<>(Memory::new);
    private FeatureContext context;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private Mobs mobs;
    private PlayerPosition player;
    private Hud hud;
    private GreenhouseShelf shelf;
    private ValuePublisher<Long> left;
    private WorldShapes.Handle marks, next;
    private Subscription loop;
    private List<Subscription> watches = List.of();
    private InventorySnapshot carried = new InventorySnapshot(Map.of());
    /** When the player came to this plot, and which that is. */
    private long arrived;
    private Optional<PlotGrid.Cell> near = Optional.empty();
    /** The plot whose beds are being read, and its layout as saved. */
    private PlotGrid.Cell plot;
    private String text = "";
    private GreenhousePlan plan;
    private GreenhouseCheck check;
    private boolean unfinished;
    private Spot target;
    private Optional<GreenhouseCrop> shownFor = Optional.empty();

    @Override
    public void activate(FeatureContext ctx) {
        context = ctx;
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        tracker = ctx.service(Trackers.class).tracker(Id.of(ID));
        mobs = ctx.service(Mobs.class);
        player = ctx.service(PlayerPosition.class);
        hud = ctx.service(Hud.class);
        shelf = new GreenhouseShelf(settings, SAVED);
        left = ctx.own(values.publish(LEFT));
        marks = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        marks.category(MarkerLook.HELPERS);
        next = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        next.category(MarkerLook.HELPERS);
        KEPT.open(ctx);
        ctx.own((Subscription) this::stop);
        ctx.own(ctx.service(ModCommands.class).add(ctx.featureId(), "greenhouse", this));
        ctx.own(hud.add(HudWidget.builder(ID).name("Greenhouse layout")
                .placement(Placement.below(Id.of("garden.hud"), 4)).takesTurns("garden.phantomleaf", 1)
                .show(Show.WHEN_ACTIVE).activity(LEFT)
                // The hunt has a time limit, the beds do not.
                .happening(v -> v.get(LEFT).isPresent() && v.get(Phantomleaf.SPOTS).isEmpty())
                .content(this::card)
                .preview(LEFT, 12L).build()));
        ctx.on(InventorySnapshot.class, event -> {
            carried = event;
            if (check != null) hud.invalidate(ctx.featureId());
        });
        for (var key : List.of(SPOTS, FOCUS, OPACITY)) ctx.own(settings.onChange(key, ignored -> draw()));
        ctx.own(settings.onChange(CARD, ignored -> hud.invalidate(ctx.featureId())));
        ctx.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> {
            // A tool that counts what it breaks changes with every block.
            if (check == null || held().equals(shownFor)) return;
            draw();
            lead();
            hud.invalidate(ctx.featureId());
        }));
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> rest()));
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> place()));
        ctx.own(values.observe(SkyblockValues.GUEST, ignored -> place()));
        place();
    }

    private Element card(ValueReader reader) {
        if (reader.get(LEFT).isEmpty() || reader.get(Phantomleaf.SPOTS).isPresent() || !settings.get(CARD)) return Element.EMPTY;
        return check == null ? GreenhouseLayoutCard.preview() : GreenhouseLayoutCard.draw(check, held(), this::have);
    }

    /** Beds are read only in the player's own Garden. */
    private void place() {
        boolean here = home();
        if (here == (loop != null)) return;
        if (!here) {
            stop();
            return;
        }
        arrived = context.service(InstantSource.class).millis();
        near = within(NEAR);
        loop = context.scheduler().every(10, this::look);
    }

    private boolean home() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("garden"::equals).isPresent()
                && !values.get(SkyblockValues.GUEST).orElse(false);
    }

    private void stop() {
        if (loop != null) loop.close();
        loop = null;
        rest();
    }

    /** Forgets the beds that were being read. */
    private void rest() {
        watches.forEach(Subscription::close);
        watches = List.of();
        if (plot == null) return;
        plot = null;
        text = "";
        plan = null;
        check = null;
        unfinished = false;
        target = null;
        left.clear();
        marks.set(List.of());
        next.set(List.of());
        hud.invalidate(context.featureId());
    }

    private static String key(PlotGrid.Cell cell) {
        return "plot_" + PlotGrid.number(cell).orElseThrow();
    }

    /** The plot the player is in, within this many blocks of its centre. */
    private Optional<PlotGrid.Cell> within(int blocks) {
        return player.feet().flatMap(feet -> PlotGrid.locate(feet.x(), feet.z()).filter(cell -> {
            var corner = GreenhouseCheck.corner(cell);
            double half = GreenhousePlan.SIDE / 2.0;
            return Math.abs(feet.x() - corner.x() - half) <= blocks && Math.abs(feet.z() - corner.z() - half) <= blocks;
        }));
    }

    private void look() {
        var here = within(NEAR);
        long millis = context.service(InstantSource.class).millis();
        if (!here.equals(near)) {
            near = here;
            arrived = millis;
        }
        String saved = here.flatMap(cell -> tracker.label(key(cell))).orElse("");
        if (!here.equals(Optional.ofNullable(plot)) || !saved.equals(text)) {
            rest();
            var found = GreenhousePlan.load(saved);
            if (found.isEmpty()) return;
            plot = here.orElseThrow();
            text = saved;
            plan = found.get();
            var last = KEPT.of(values);
            if (last.check != null && !last.check.plan().equals(plan)) last.check = null;
            var corner = GreenhouseCheck.corner(plot);
            int side = GreenhousePlan.SIDE - 1;
            watches = List.of(mobs.need(), mobs.watchHeadNames(), mobs.watchArea(corner, corner.add(side, 0, side)));
        }
        if (plan == null) return;
        long since = millis - arrived;
        if (since < MARKS_AFTER) return;
        var corner = GreenhouseCheck.corner(plot);
        var beds = mobs.areas().stream().filter(area -> area.min().equals(corner)
                && area.sizeX() == GreenhousePlan.SIDE && area.sizeZ() == GreenhousePlan.SIDE).findFirst();
        if (beds.isEmpty()) return;
        var now = GreenhouseCheck.of(plan, GreenhouseCheck.look(corner, mobs, beds.get()));
        if (!now.equals(check)) {
            check = now;
            KEPT.of(values).check = now;
            if (now.complete()) {
                left.clear();
                if (unfinished && since >= NEWS_AFTER) {
                    context.service(Triggers.class).fire(DONE, Map.of());
                    context.service(Alerts.class).line("Greenhouse layout planted", 3);
                }
            } else {
                left.set((long) now.total(false) - now.done(false) + now.spots(true, GreenhouseCheck.State.WRONG).size());
            }
            unfinished = !now.complete();
            draw();
            hud.invalidate(context.featureId());
        }
        lead();
    }

    private Optional<GreenhouseCrop> held() {
        return values.get(SkyblockValues.HELD_ITEM).flatMap(item -> GreenhouseCrop.item(item.id()));
    }

    /** The crop in hand, when some of it is still to plant and the others should step back. */
    private Optional<GreenhouseCrop> focus() {
        return settings.get(FOCUS) ? held().filter(crop -> check.missing().keySet().stream().anyMatch(c -> plan.same(c, crop))) : Optional.empty();
    }

    private Vec3 at(Spot spot) {
        return GreenhouseCheck.corner(plot).add(spot.x(), 0, spot.z());
    }

    private void draw() {
        if (check == null) return;
        shownFor = held();
        var shapes = new ArrayList<Shape>();
        var focus = focus();
        var places = new LinkedHashMap<GreenhouseCrop, List<Vec3>>();
        for (var spot : check.spots(false, GreenhouseCheck.State.OPEN)) {
            double middle = (spot.size() - 1) / 2.0;
            places.computeIfAbsent(spot.crop(), ignored -> new ArrayList<>()).add(at(spot).add(middle, 0, middle));
            if (spot.size() > 1) shapes.add(flat(spot, AMBER));
        }
        places.forEach((crop, corners) -> {
            long percent = focus.isEmpty() ? settings.get(OPACITY) : plan.same(crop, focus.get()) ? BRIGHT : FAINT;
            shapes.add(crop.block()
                    ? new Shape.Ghost(crop.look(), corners, percent / 100.0,
                            List.of(new Box(new Vec3(.1, 0, .1), new Vec3(.9, .9, .9))), EDGE)
                    : new Shape.GhostHead(crop.look(), corners, percent / 100.0, EDGE));
        });
        var wrong = new ArrayList<>(check.spots(false, GreenhouseCheck.State.WRONG));
        wrong.addAll(check.spots(true, GreenhouseCheck.State.WRONG));
        for (var spot : wrong) {
            var min = at(spot);
            shapes.add(new Shape.Outline(new Box(min, min.add(spot.size(), 1, spot.size())), RED, true, false));
            if (wrong.size() <= MOST_LABELS) {
                shapes.add(label(spot, spot.grows() ? "Keep free" : "Should be " + spot.crop().name(), RED));
            }
        }
        if (settings.get(SPOTS)) {
            var named = new HashSet<GreenhouseCrop>();
            for (var spot : check.spots(true, GreenhouseCheck.State.OPEN)) {
                shapes.add(flat(spot, GREEN));
                // One name for each kind: a field of the same words hides the beds.
                if (named.add(spot.crop())) shapes.add(label(spot, spot.crop().name(), GREEN));
            }
        }
        marks.set(shapes);
    }

    private Shape flat(Spot spot, int color) {
        var min = at(spot);
        return new Shape.Outline(new Box(min.add(.05, 0, .05), min.add(spot.size() - .05, .06, spot.size() - .05)), color, true, false);
    }

    private Shape label(Spot spot, String words, int color) {
        double middle = spot.size() / 2.0;
        return new Shape.Label(at(spot).add(middle, 1.2, middle), words, color, false, false);
    }

    /** Marks the nearest block to plant, of the crop in hand if that is wanted. */
    private void lead() {
        if (check == null) return;
        var focus = focus();
        var open = check.spots(false, GreenhouseCheck.State.OPEN).stream()
                .filter(spot -> focus.isEmpty() || plan.same(spot.crop(), focus.get())).toList();
        var feet = player.feet();
        Spot nearest = feet.isEmpty() ? null : open.stream()
                .min(Comparator.comparingDouble(spot -> distance(spot, feet.get()))).orElse(null);
        // Two places at the same distance do not take turns while the player moves.
        if (nearest != null && open.contains(target) && distance(target, feet.get()) < distance(nearest, feet.get()) + 1) nearest = target;
        if (Objects.equals(nearest, target)) return;
        target = nearest;
        if (target == null) {
            next.set(List.of());
            return;
        }
        var min = at(target);
        next.set(List.of(new Shape.Outline(new Box(min, min.add(target.size(), 1, target.size())), AMBER, false, false),
                label(target, target.crop().name(), AMBER)));
    }

    private double distance(Spot spot, Vec3 feet) {
        var min = at(spot);
        return Math.hypot(min.x() + spot.size() / 2.0 - feet.x(), min.z() + spot.size() / 2.0 - feet.z());
    }

    /** How many the player carries or has in sacks. */
    private long have(GreenhouseCrop crop) {
        long carriedNow = carried.slots().values().stream().filter(item -> crop.item().equals(item.id()))
                .mapToLong(SkyblockItem::count).sum();
        return carriedNow + values.get(SackStock.STOCK).flatMap(stock -> stock.forItem(crop.item()))
                .map(SackStock.Entry::amount).orElse(0L);
    }

    @Override
    public String run(String input) {
        int space = input.indexOf(' ');
        String word = (space < 0 ? input : input.substring(0, space)).toLowerCase(Locale.ROOT);
        String rest = space < 0 ? "" : input.substring(space + 1).strip();
        return switch (word) {
            case "" -> status();
            case "paste" -> paste(rest);
            case "here" -> put(current(), "");
            case "save" -> "Saved as " + shelf.save(rest, current());
            case "show" -> show(rest);
            case "left" -> turn(GreenhousePlan::left);
            case "right" -> turn(GreenhousePlan::right);
            case "mirror" -> turn(GreenhousePlan::mirror);
            case "need" -> need();
            case "hide" -> hide();
            case "edit" -> {
                if (!context.service(ListEditor.class).open(shelf)) throw new IllegalArgumentException("The editor cannot open here");
                yield "";
            }
            default -> throw new IllegalArgumentException(HELP);
        };
    }

    @Override
    public List<String> suggest(String typed) {
        var all = new ArrayList<>(WORDS);
        shelf.all().keySet().forEach(name -> all.add("show " + name));
        GreenhouseReady.names().forEach(name -> all.add("show " + name));
        return all;
    }

    /** A layout the player saved, or else the mod's own for a mutation. */
    private String show(String name) {
        var own = shelf.all();
        if (!name.isEmpty()) {
            var saved = shelf.find(name);
            if (saved.isPresent()) return put(own.get(saved.get()), saved.get() + ": ");
            var mutation = MutationTable.BUNDLED.typed(name);
            if (mutation.isPresent()) {
                var ready = GreenhouseReady.ALL.get(mutation.get().id());
                if (ready == null) throw new IllegalArgumentException(mutation.get().name() + ": " + mutation.get().way());
                return put(ready, GreenhouseReady.ground(mutation.get()));
            }
        }
        throw new IllegalArgumentException("Name a mutation, such as /sbu greenhouse show gloomgourd"
                + (own.isEmpty() ? "" : ". Saved: " + String.join(", ", own.keySet())));
    }

    private String paste(String name) {
        if (!name.isEmpty()) GreenhouseShelf.name(name);
        var pasted = GreenhouseCode.read(context.service(ClipboardText.class).read()
                .orElseThrow(() -> new IllegalArgumentException("The clipboard is empty or too large")));
        String as = name.isEmpty() ? "" : shelf.save(name, pasted) + ": ";
        return put(pasted, as);
    }

    /** The layout in the beds the player stands by, or else the one used last. */
    private Optional<GreenhousePlan> chosen() {
        var here = beds().flatMap(cell -> tracker.label(key(cell))).flatMap(GreenhousePlan::load);
        return here.isPresent() ? here : tracker.label(LAST).flatMap(GreenhousePlan::load);
    }

    private GreenhousePlan current() {
        return chosen().orElseThrow(() -> new IllegalArgumentException(NONE));
    }

    private Optional<PlotGrid.Cell> beds() {
        return home() ? within(BY_THE_BEDS) : Optional.empty();
    }

    /** Keeps the layout, and shows it when the player stands by the beds. */
    private String put(GreenhousePlan next, String before) {
        tracker.setLabel(LAST, next.save());
        var here = beds();
        String what = before + GreenhouseShelf.summary(next);
        if (here.isEmpty()) {
            KEPT.of(values).check = null;
            return what + ". Stand by your Greenhouse beds and use /sbu greenhouse here";
        }
        tracker.setLabel(key(here.get()), next.save());
        look();
        return what + ". Shown in plot " + PlotGrid.number(here.get()).orElseThrow();
    }

    private String turn(UnaryOperator<GreenhousePlan> how) {
        return put(how.apply(current()), "Turned. ");
    }

    private String hide() {
        var here = beds().filter(cell -> tracker.label(key(cell)).isPresent());
        if (here.isEmpty()) throw new IllegalArgumentException("Stand by the beds whose layout should go");
        tracker.removeLabel(key(here.get()));
        look();
        return "Layout hidden. /sbu greenhouse here brings it back";
    }

    private String status() {
        if (check != null) {
            String grown = check.total(true) == 0 ? "" : ", " + check.done(true) + "/" + check.total(true) + " grown";
            return "Planted " + check.done(false) + "/" + check.total(false)
                    + (check.wrong() == 0 ? "" : ", " + check.wrong() + " wrong") + grown;
        }
        return chosen().map(last -> GreenhouseShelf.summary(last) + ". " + HELP).orElse(NONE);
    }

    private String need() {
        var last = check != null ? check : KEPT.of(values).check;
        var wanted = last != null ? last.missing() : current().plants();
        var lacking = new ArrayList<String>();
        wanted.forEach((crop, count) -> {
            // Fire is lit, not carried.
            long bring = crop.name().equals("Fire") ? count : count - have(crop);
            if (bring > 0) lacking.add(bring + " " + crop.name());
        });
        if (lacking.isEmpty()) return wanted.isEmpty() ? "Everything is planted" : "You have everything";
        return "Bring " + String.join(", ", lacking);
    }
}
