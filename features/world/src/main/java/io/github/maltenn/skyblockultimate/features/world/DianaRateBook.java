package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MagicFind;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.world.DianaRateInputs.Reading;
import java.util.List;
import java.util.Locale;

/**
 * The player's Tracking, Magic Find and Griffin as last read, saved per profile. Diana odds publishes them;
 * the gear advice reads them itself while the odds are switched off.
 */
final class DianaRateBook {
    private final Values values;
    private final Settings settings;
    private final Tracker tracker;
    private Reading tracking = Reading.UNKNOWN, general = Reading.UNKNOWN;
    private Rarity saved;

    DianaRateBook(Values values, Settings settings, Tracker tracker) {
        this.values = values;
        this.settings = settings;
        this.tracker = tracker;
    }

    void load(long now) {
        tracking = load("tracking", tracker.label("tracking_source").filter("tab"::equals).orElse("menu"), now);
        general = load("menu_magic_find", "menu", now);
        saved = DianaRateInputs.rarity(tracker.label("griffin").orElse(null)).orElse(null);
    }

    private Reading load(String key, String source, long now) {
        if (tracker.label(key).isEmpty()) return Reading.UNKNOWN;
        try {
            double value = Double.parseDouble(tracker.label(key).orElseThrow());
            long at = Long.parseLong(tracker.label(key + "_at").orElse("0"));
            if (value >= 0 && Double.isFinite(value) && at >= 0 && at <= now) return new Reading(value, at, source);
        } catch (NumberFormatException ignored) {
            // A damaged profile entry is replaced by the next reading.
        }
        return Reading.UNKNOWN;
    }

    /** Whether the menu said something new. */
    boolean menu(Menu menu, long now) {
        return menu.type().equals("equipment_and_stats") && menu.item(25)
                .filter(item -> item.name().equals("Miscellaneous Stats"))
                .filter(item -> read(item.lore(), false, now)).isPresent();
    }

    /** Whether these lines said something new. */
    boolean read(List<String> lines, boolean tab, long now) {
        // The Rift has stats of its own.
        if (values.get(SkyblockValues.ISLAND).map(Islands::id).filter("the_rift"::equals).isPresent()) return false;
        var previous = tracking;
        var oldFind = general;
        for (String line : lines) {
            var stat = DianaRatePatterns.read(tab ? DianaRatePatterns.TAB_TRACKING : DianaRatePatterns.MENU_TRACKING, line);
            if (stat.isPresent()) tracking = tracking.update(stat.getAsDouble(), now, tab ? "tab" : "menu");
            var mf = DianaRatePatterns.read(tab ? MagicFind.TAB : MagicFind.MENU, line);
            if (mf.isPresent()) general = general.update(mf.getAsDouble(), now, "menu");
        }
        if (previous == tracking && oldFind == general) return false;
        if (previous != tracking) {
            save("tracking", tracking);
            tracker.setLabel("tracking_source", tracking.source());
        }
        if (oldFind != general) save("menu_magic_find", general);
        return true;
    }

    private void save(String key, Reading reading) {
        tracker.setLabel(key, Double.toString(reading.value()));
        tracker.setLabel(key + "_at", Long.toString(reading.at()));
    }

    DianaRateInputs inputs() {
        var active = DianaRateInputs.active(values.get(DianaCreatures.GRIFFIN).orElse(null),
                values.get(DianaCreatures.PET).orElse(""), values.get(DianaCreatures.RARITY).orElse(null)).orElse(null);
        if (active != null && saved != active) {
            saved = active;
            tracker.setLabel("griffin", saved.name().toLowerCase(Locale.ROOT));
        }
        return DianaRateInputs.choose(tracking, general, values.get(DianaMagicFind.LAST).orElse(null), active, saved,
                settings.get(DianaRates.TRACKING), settings.get(DianaRates.BURROW), settings.get(DianaRates.MF),
                settings.get(DianaRates.GRIFFIN));
    }
}
