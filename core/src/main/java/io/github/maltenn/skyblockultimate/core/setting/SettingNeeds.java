package io.github.maltenn.skyblockultimate.core.setting;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Which settings count for nothing now because another one is off ({@link Setting#onlyIf}), and the line that says so.
 * Only the settings screen asks; features read their settings as ever.
 */
public final class SettingNeeds {
    private final SettingsCatalog catalog;

    public SettingNeeds(SettingsCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog);
    }

    /**
     * "Needs Play a sound", or empty while the setting counts. With a chain (volume needs the sound, the sound needs
     * the alert) it names the first link that is missing: the one to change first.
     */
    Optional<String> why(SettingsCatalog.Row row, Settings settings) {
        if (row.setting() == null || row.setting().needs().isEmpty()) {
            return Optional.empty();
        }
        return why(row, settings, new LinkedHashSet<>());
    }

    private Optional<String> why(SettingsCatalog.Row row, Settings settings, Set<Id> seen) {
        if (!seen.add(row.setting().id())) {
            return Optional.empty();
        }
        for (Setting.Need need : row.setting().needs()) {
            SettingsCatalog.Row other = catalog.row(need.setting()).orElse(null);
            if (other == null) {
                continue; // SettingsWordsTest finds these; a player must never be told of a setting that is not there.
            }
            boolean elsewhere = other.kind() == SettingsCatalog.Kind.OPTION && !other.feature().id().equals(row.feature().id());
            if (elsewhere) {
                Id home = Id.of(other.feature().id().value() + ".enabled");
                if (!settings.get(Setting.toggle(home.value(), other.feature().enabledByDefault()))) {
                    return Optional.of("Needs " + catalog.row(home).map(SettingsCatalog.Row::label).orElse(""));
                }
            }
            Optional<String> deeper = why(other, settings, seen);
            if (deeper.isPresent()) {
                return deeper;
            }
            if (!met(need, settings.get(other.setting()))) {
                String where = elsewhere ? catalog.row(Id.of(other.feature().id().value() + ".enabled"))
                        .map(r -> r.label() + ", ").orElse("") : "";
                return Optional.of("Needs " + where + other.label() + values(need, other.setting()));
            }
        }
        return Optional.empty();
    }

    private static boolean met(Setting.Need need, Object value) {
        return need.values().isEmpty() ? Boolean.TRUE.equals(value) : need.values().contains(String.valueOf(value));
    }

    /** ": Custom", ": Bar or Both", or " other than Off" when all but one or two choices fit. */
    private String values(Setting.Need need, Setting<?> other) {
        if (need.values().isEmpty()) {
            return "";
        }
        List<String> rest = new ArrayList<>(other.choices());
        rest.removeAll(need.values());
        boolean fewer = rest.size() < need.values().size();
        List<String> names = (fewer ? rest : need.values()).stream().map(v -> catalog.choiceName(other, v)).toList();
        return (fewer ? " other than " : ": ") + String.join(" or ", names);
    }

    /** What is wrong with the needs in the catalog: settings that are not there, values they never have, circles. */
    public List<String> problems() {
        List<String> out = new ArrayList<>();
        for (SettingsCatalog.Row row : catalog.rows("")) {
            if (row.setting() == null) {
                continue;
            }
            String id = row.setting().id().value();
            for (Setting.Need need : row.setting().needs()) {
                Setting<?> other = catalog.row(need.setting()).map(r -> (Setting<?>) r.setting()).orElse(null);
                if (other == null) {
                    out.add(id + " needs " + need.setting() + ", which is not on the settings screen");
                } else if (need.values().isEmpty() ? other.kind() != Setting.Kind.TOGGLE
                        : other.kind() != Setting.Kind.CHOICE || !other.choices().containsAll(need.values())) {
                    out.add(id + " needs " + need.setting() + " to be " + (need.values().isEmpty() ? "on" : need.values())
                            + ", which it never is");
                }
            }
            if (leadsTo(row.setting().id(), row.setting(), new LinkedHashSet<>())) {
                out.add(id + " needs itself in the end");
            }
        }
        return out;
    }

    private boolean leadsTo(Id goal, Setting<?> from, Set<Id> seen) {
        for (Setting.Need need : from.needs()) {
            if (need.setting().equals(goal)) {
                return true;
            }
            Optional<SettingsCatalog.Row> next = seen.add(need.setting()) ? catalog.row(need.setting()) : Optional.empty();
            if (next.isPresent() && leadsTo(goal, next.get().setting(), seen)) {
                return true;
            }
        }
        return false;
    }
}
