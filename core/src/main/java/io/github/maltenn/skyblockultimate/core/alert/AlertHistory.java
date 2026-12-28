package io.github.maltenn.skyblockultimate.core.alert;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.core.setting.SettingsCatalog;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * What the mod said lately, newest first, for {@code /sbu recent}: a notice that was gone too soon can be read
 * again, and one that should not have come is switched off right there. Beside each stand the feature's own
 * switches, those about alerts first. This session only, nothing is saved.
 */
public final class AlertHistory implements EditList {
    /** The feature's switch and this many of its settings: the editor has room for seven fields. */
    private static final int SWITCHES = 6;
    /** A sound this close to a line of the same feature belongs to it. */
    private static final long TOGETHER_MILLIS = 1_000;
    private static final List<String> ABOUT_ALERTS = List.of("alert", "sound", "notice", "remind", "warn", "title",
            "tell", "message", "chat", "chime", "ending", "ready", "say");

    private record Switch(Setting<Boolean> setting, String label) {}

    private static final class Owner {
        final String label;
        final Setting<Boolean> enabled;
        final List<Switch> switches = new ArrayList<>();

        Owner(String label, Setting<Boolean> enabled) {
            this.label = label;
            this.enabled = enabled;
        }
    }

    private final AlertLog log;
    private final Settings settings;
    private final Runnable changed;
    private final LongSupplier millis;
    private final Map<String, Owner> owners = new LinkedHashMap<>();

    /** @param changed called after a switch, so features start or stop at once */
    public AlertHistory(AlertLog log, SettingsCatalog catalog, Settings settings, Runnable changed, LongSupplier millis) {
        this.log = log;
        this.settings = settings;
        this.changed = changed;
        this.millis = millis;
        for (var row : catalog.rows("")) {
            if (row.setting() == null || row.setting().kind() != Setting.Kind.TOGGLE) continue;
            var setting = Setting.toggle(row.setting().id().value(), (Boolean) row.setting().defaultValue());
            String feature = row.feature().id().value();
            if (row.kind() == SettingsCatalog.Kind.FEATURE) {
                owners.put(feature, new Owner(row.label(), setting));
            } else if (owners.containsKey(feature)) {
                owners.get(feature).switches.add(new Switch(setting, row.label()));
            }
        }
        for (var owner : owners.values()) owner.switches.sort(Comparator.comparing(s -> !aboutAlerts(s.setting())));
    }

    private static boolean aboutAlerts(Setting<Boolean> setting) {
        String id = setting.id().value();
        String last = id.substring(id.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        return ABOUT_ALERTS.stream().anyMatch(last::contains);
    }

    /** The feature that spoke. A sound can carry a longer name than its feature. */
    private Owner owner(String speaker) {
        for (String id = speaker; !id.isEmpty(); id = id.substring(0, Math.max(0, id.lastIndexOf('.')))) {
            if (owners.containsKey(id)) return owners.get(id);
        }
        return null;
    }

    @Override
    public String title() {
        return "Recent alerts";
    }

    @Override
    public String hint() {
        return "Nothing yet. What the mod tells you is listed here until you close the game.";
    }

    @Override
    public boolean removable(String id) {
        return false;
    }

    @Override
    public List<Entry> entries() {
        var all = log.since(0);
        var out = new ArrayList<Entry>();
        for (var said : all) {
            boolean sound = said.kind().equals("sound");
            if (sound && all.stream().anyMatch(other -> !other.kind().equals("sound")
                    && owner(other.feature()) == owner(said.feature())
                    && Math.abs(other.atMillis() - said.atMillis()) <= TOGETHER_MILLIS)) continue;
            var owner = owner(said.feature());
            out.add(new Entry(said.atMillis() + ":" + said.feature() + ":" + said.kind() + ":" + said.text(),
                    sound ? "A sound" : said.text(),
                    ago(millis.getAsLong() - said.atMillis()) + " · " + (owner == null ? "the mod or your own rule" : owner.label),
                    owner == null || settings.get(owner.enabled), owner == null ? List.of() : fields(owner)));
        }
        return out;
    }

    private List<Field> fields(Owner owner) {
        var fields = new ArrayList<Field>();
        fields.add(Field.onOff(owner.enabled.id().value(), owner.label, settings.get(owner.enabled)));
        // Its other settings do nothing while it is off.
        if (settings.get(owner.enabled)) {
            owner.switches.stream().limit(SWITCHES)
                    .forEach(s -> fields.add(Field.onOff(s.setting().id().value(), s.label(), settings.get(s.setting()))));
        }
        return fields;
    }

    @Override
    public void set(String id, String field, String value) {
        for (var owner : owners.values()) {
            if (owner.enabled.id().value().equals(field)) {
                write(owner.enabled, value);
                return;
            }
            for (var option : owner.switches) {
                if (!option.setting().id().value().equals(field)) continue;
                write(option.setting(), value);
                return;
            }
        }
    }

    private void write(Setting<Boolean> setting, String value) {
        settings.set(setting, Boolean.parseBoolean(value));
        changed.run();
    }

    @Override
    public void remove(String id) {}

    private static String ago(long passed) {
        long minutes = Math.max(0, passed) / 60_000;
        return minutes == 0 ? "just now" : SkyblockCalendar.countdown(minutes * 60) + " ago";
    }
}
