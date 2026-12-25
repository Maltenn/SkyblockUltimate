package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

/** Reads only what the Thaumaturgy and Stats Tuning menus show. Nothing is clicked or sent. */
@RegisterFeature(id = "items.tuning")
public final class TuningOverview implements Feature {
    public static final Setting<Boolean> PANEL = Setting.toggle("items.tuning.panel", true);
    public static final Setting<Boolean> HOVER = Setting.toggle("items.tuning.hover", true);
    public static final Setting<Boolean> HIGHLIGHT = Setting.toggle("items.tuning.highlight_template", true);
    public static final Setting<Boolean> BUTTON_TEXT = Setting.toggle("items.tuning.button_text", true);
    public static final Setting<Boolean> LOADOUTS = Setting.toggle("items.tuning.loadouts", true);
    static final int SELECTED_TINT = 0x6035CF76; // Matches Loadouts.

    public static final ValueKey<Long> ASSIGNED = ValueKey.of("items.tuning_assigned", Long.class);
    public static final ValueKey<Long> UNSPENT = ValueKey.of("items.tuning_unspent", Long.class);
    public static final ValueKey<Boolean> EXACT = ValueKey.of("items.tuning_unspent_exact", Boolean.class);
    public static final ValueKey<String> BONUS = ValueKey.of("items.tuning_bonus", String.class);
    public static final ValueKey<String> TOP = ValueKey.of("items.tuning_top_stat", String.class);
    public static final ValueKey<Long> TEMPLATES = ValueKey.of("items.tuning_templates", Long.class);
    public static final ValueKey<Long> SELECTED = ValueKey.of("items.tuning_selected_template", Long.class);
    public static final ValueKey<Boolean> STALE = ValueKey.of("items.tuning_stale", Boolean.class);

    private static final ValueKey<Long> TOTAL = ValueKey.of("accessory.tuning_points", Long.class);
    private static final ValueKey<Long> FREE = ValueKey.of("accessory.tuning_unassigned", Long.class);
    private static final ValueKey<Boolean> KNOWN = ValueKey.of("accessory.tuning_exact", Boolean.class);
    private static final ValueKey<Boolean> AUTO = ValueKey.of("accessory.tuning_stale", Boolean.class);
    private static final ValueKey<Long> MP = ValueKey.of("accessory.magical_power", Long.class);
    private static final ValueKey<Long> NEXT = ValueKey.of("accessory.mp_to_next_point", Long.class);
    private static final Setting<Boolean> POWERS = Setting.toggle("items.power_stones.enabled", true);

    private ValuePublisher<Long> assignedValue;
    private ValuePublisher<Long> unspentValue;
    private ValuePublisher<Boolean> exactValue;
    private ValuePublisher<String> bonusValue;
    private ValuePublisher<String> topValue;
    private ValuePublisher<Long> templatesValue;
    private ValuePublisher<Long> selectedValue;
    private ValuePublisher<Boolean> staleValue;
    private Tracker tracker;
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Triggers triggers;
    // Keep only the latest split, template list and summary until the profile tracker is known.
    private final SequencedMap<String, TuningReading.Reading> pending = new LinkedHashMap<>();
    private String profile;
    private TuningBook book;
    private boolean comparedStats;
    private boolean comparedTemplates;
    /** What each numbered template gives, from the pages of the loadouts that use it. */
    private final Map<Integer, List<String>> numbered = new TreeMap<>();
    private MenuItem hovered;
    private List<Tooltips.MenuLine> hoveredLines = List.of();
    private MenuPanels panels;
    private SlotOverlays overlays;
    private Id owner;
    private Menu current;
    private Subscription panel;
    private Subscription hover;
    private Subscription slots;

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        panels = context.service(MenuPanels.class);
        overlays = context.service(SlotOverlays.class);
        context.own((Subscription) this::removeDisplays);
        tracker = context.service(Trackers.class).tracker(owner);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        assignedValue = context.own(values.publish(ASSIGNED));
        unspentValue = context.own(values.publish(UNSPENT));
        exactValue = context.own(values.publish(EXACT));
        bonusValue = context.own(values.publish(BONUS));
        topValue = context.own(values.publish(TOP));
        templatesValue = context.own(values.publish(TEMPLATES));
        selectedValue = context.own(values.publish(SELECTED));
        staleValue = context.own(values.publish(STALE));
        current = null;
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent() && profile == null) identify(null);
        });
        context.own(values.observe(AUTO, stale -> {
            if (stale.orElse(false) && Objects.equals(profile, values.get(SkyblockValues.PROFILE_ID).orElse(null))) {
                invalidate();
            }
        }));
        context.own(values.observe(TOTAL, total -> {
            if (total.isPresent() && book.unassigned.isPresent() && book.assigned().isPresent()
                    && total.get() != book.assigned().getAsLong() + book.unassigned.getAsLong()
                    && Objects.equals(profile, values.get(SkyblockValues.PROFILE_ID).orElse(null))) {
                book.unassigned = OptionalLong.empty();
                save();
            }
            refreshFree();
        }));
        context.own(values.observe(FREE, ignored -> refreshFree()));
        context.own(values.observe(KNOWN, ignored -> refreshFree()));
        context.own(values.observe(NEXT, ignored -> refreshDisplays()));
        for (var option : List.of(PANEL, HOVER, HIGHLIGHT, BUTTON_TEXT)) {
            context.own(settings.onChange(option, ignored -> refreshDisplays()));
        }
        context.on(MenuChanged.class, event -> {
            current = event.menu().orElse(null);
            if (current == null) removeDisplays();
            else menu(current);
        });
        context.service(SkyblockState.class).menu().ifPresent(this::menu);

        context.own(context.service(Tooltips.class).addMenu(owner, this::loadoutLines));
        context.own(context.service(Hud.class).add(HudWidget.builder("items.tuning")
                .name("hud.items.tuning").hiddenByDefault().placement(Placement.below(Id.of("everyday.magical_power"), 4))
                .activity(ASSIGNED, UNSPENT).content(TuningOverview::content)
                .preview(ASSIGNED, 54L).preview(UNSPENT, 3L).preview(EXACT, true)
                .preview(BONUS, "+68 ❁ Strength, +20 ⚔ Attack Speed").preview(TOP, "Strength")
                .preview(TEMPLATES, 2L).preview(SELECTED, 12L).preview(STALE, false)
                .preview(SkyblockValues.ISLAND, "hub").build()));
    }

    private List<Tooltips.MenuLine> loadoutLines(Menu menu, MenuItem item) {
        if (numbered.isEmpty() || !menu.type().equals("loadouts") || item.slot() >= menu.slots()
                || !settings.get(LOADOUTS)) return List.of();
        if (item.equals(hovered)) return hoveredLines;
        hovered = item;
        hoveredLines = List.of();
        for (int i = 0; i < item.lore().size(); i++) {
            var template = TuningPatterns.LOADOUT_TEMPLATE.compiled().matcher(item.lore().get(i).strip());
            if (!template.matches()) continue;
            int after = i;
            hoveredLines = numbered.getOrDefault(Integer.valueOf(template.group("number")), List.of()).stream().limit(8)
                    .map(line -> new Tooltips.MenuLine(after, new TooltipLine("  " + line, TooltipLine.GREEN))).toList();
            break;
        }
        return hoveredLines;
    }

    /** A page saved before the profile is known would land in the wrong one, so it waits for the next visit. */
    private void learn(Menu menu) {
        if (profile == null) return;
        TuningReading.loadout(menu).ifPresent(template -> {
            if (template.getValue().equals(numbered.put(template.getKey(), template.getValue()))) return;
            hovered = null;
            tracker.setLabel("templates", String.join(";", numbered.entrySet().stream()
                    .map(entry -> entry.getKey() + "=" + String.join("|", entry.getValue())).toList()));
        });
    }

    private void recall(String saved) {
        numbered.clear();
        hovered = null;
        for (String entry : saved.split(";")) {
            int cut = entry.indexOf('=');
            if (cut < 1 || cut > 2 || !entry.substring(0, cut).chars().allMatch(c -> c >= '0' && c <= '9')) continue;
            numbered.put(Integer.valueOf(entry.substring(0, cut)), List.of(entry.substring(cut + 1).split("\\|")));
        }
    }

    static Element content(ValueReader values) {
        return TuningCard.content(values);
    }

    private void removeDisplays() {
        if (panel != null) panel.close();
        if (hover != null) hover.close();
        if (slots != null) slots.close();
        panel = hover = slots = null;
    }

    // Both registries cache answers, even when a setting or the split changes under the same slot.
    private void refreshDisplays() {
        removeDisplays();
        if (current == null) return;
        boolean tuning = current.type().equals("stats_tuning");
        if (!tuning && !current.type().equals("thaumaturgy")) return;
        slots = overlays.addMenuSlots(owner, this::decorate);
        // Thaumaturgy lists the powers: one card there, and the Powers card is the one about them.
        boolean powers = !tuning && settings.get(POWERS) && settings.get(PowerStones.PANEL);
        if (settings.get(PANEL) && !powers) {
            panel = panels.add(owner, contents -> contents.menu().filter(current::equals).isPresent()
                    ? TuningCard.panel(book, values, values.get(TOTAL).or(() -> values.get(MP).map(mp -> mp / 10)),
                            values.get(NEXT)) : Element.EMPTY);
        }
        if (tuning && settings.get(HOVER)) {
            hover = panels.addHover(owner, (menu, item, shift) -> current.equals(menu)
                    && book.loads.contains(item.slot()) && TuningReading.matches(TuningPatterns.LOAD_BUTTON, item.name())
                    ? TuningCard.hover(book, book.templates.get(item.slot())) : Element.EMPTY);
        }
    }

    private void identify(String id) {
        profile = id;
        comparedStats = false;
        comparedTemplates = false;
        var prior = book;
        recall(id == null ? "" : tracker.label("templates").orElse(""));
        book = id == null ? new TuningBook() : TuningBook.decode(tracker.label("book").orElse(""));
        if (id != null && !pending.isEmpty()) {
            // A summary seen before identification must not erase the profile's precise split.
            for (var reading : pending.values()) book.apply(reading, prior.readAt);
            if (prior.stale) book.invalidate();
            save();
        }
        pending.clear();
        if (id != null && values.get(AUTO).orElse(false)) invalidate();
        else publish();
    }

    private void invalidate() {
        book.invalidate();
        save();
        publish();
    }

    private void save() {
        if (profile != null) tracker.setLabel("book", book.encode());
    }

    private void menu(Menu menu) {
        current = menu;
        var reading = TuningReading.read(menu).orElse(null);
        if (reading == null) {
            learn(menu);
            removeDisplays();
            return;
        }
        var previous = Map.copyOf(book.stats);
        int slot = book.selectedSlot;
        if (profile == null) {
            if (!reading.loads().isEmpty()) pending.putLast("loads", reading);
            if (!reading.stats().isEmpty()) pending.putLast("stats", reading);
            if (!reading.statsMenu() || reading.unassigned().isPresent()) pending.putLast("summary", reading);
        }
        book.apply(reading, clock.millis());
        save();
        publish();
        if (!reading.statsMenu()) return;
        if (!reading.stats().isEmpty()) {
            if (comparedStats) {
                for (var stat : reading.stats().values()) {
                    var old = previous.get(stat.key());
                    if (old == null || old.points().isEmpty() || stat.points().isEmpty()) continue;
                    long before = old.points().getAsLong();
                    long after = stat.points().getAsLong();
                    if (before != after) triggers.fire(Id.of("items.tuning_changed"),
                            Map.of("stat", stat.key(), "before", before, "after", after, "delta", after - before));
                }
            }
            comparedStats = true;
        }
        if (comparedTemplates && book.selectedSlot >= 0 && slot != book.selectedSlot) {
            triggers.fire(Id.of("items.tuning_template_selected"),
                    Map.of("slot", (long) book.selectedSlot, "previous", (long) slot));
        }
        comparedTemplates = true;
    }

    private static <T> void update(ValuePublisher<T> publisher, T value) {
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private void refreshFree() {
        publishFree();
        refreshDisplays();
    }

    private void publishFree() {
        Long free = book.unassigned.isPresent() ? Long.valueOf(book.unassigned.getAsLong()) : values.get(FREE).orElse(null);
        boolean exact = book.unassigned.isPresent() || values.get(KNOWN).orElse(false);
        if (book.stale && !exact) free = null;
        if (free == null && !book.stale && book.assigned().isPresent()) {
            free = values.get(TOTAL).map(total -> Math.max(0, total - book.assigned().getAsLong())).orElse(null);
            exact = false;
        }
        update(unspentValue, free);
        update(exactValue, free == null ? null : exact);
    }

    private void publish() {
        update(assignedValue, book.assigned().isPresent() ? book.assigned().getAsLong() : null);
        publishFree();
        var ranked = TuningCard.ranked(book);
        String summary = TuningCard.summary(book, ranked);
        update(bonusValue, summary.isEmpty() || book.stale ? null : summary);
        update(topValue, ranked.isEmpty() || ranked.getFirst().points().isEmpty() || book.stale
                ? null : ranked.getFirst().name());
        update(templatesValue, book.loads.isEmpty() && book.stats.isEmpty() ? null : (long) book.loads.size());
        update(selectedValue, book.selectedSlot < 0 ? null : (long) book.selectedSlot);
        update(staleValue, book.stale || !book.stats.isEmpty() ? book.stale : null);
        refreshDisplays();
    }

    private Optional<SlotDecoration> decorate(MenuItem item, Menu menu) {
        if (menu.type().equals("stats_tuning") && settings.get(HIGHLIGHT)
                && TuningReading.find(item, TuningPatterns.TEMPLATE_SELECTED).isPresent()
                && TuningReading.find(item, SlotLabelPatterns.TUNING_STAT).isEmpty()
                && TuningReading.find(item, SlotLabelPatterns.TUNING_UNASSIGNED).isEmpty()) {
            return Optional.of(SlotDecoration.highlight(SELECTED_TINT));
        }
        if (!menu.type().equals("thaumaturgy") || !settings.get(BUTTON_TEXT)
                || !TuningReading.matches(TuningPatterns.BUTTON, item.name())) return Optional.empty();
        long free = values.get(UNSPENT).orElse(0L);
        long count = free > 0 ? free : book.stale ? -1 : book.assigned().orElse(-1);
        if (count < 0) return Optional.empty();
        return Optional.of(SlotDecoration.text(count > 999 ? "999+" : Long.toString(count),
                free > 0 ? SlotText.GOLD : SlotText.WHITE));
    }
}
