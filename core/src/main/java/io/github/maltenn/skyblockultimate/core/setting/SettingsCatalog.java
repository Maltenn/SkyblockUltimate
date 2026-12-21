package io.github.maltenn.skyblockultimate.core.setting;

import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.price.ValuationPolicy;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * The rows of the settings screen: one section per module, one switch per feature, then the
 * feature's own settings (its {@code public static final Setting} fields, listed by the annotation
 * processor). Search keeps a whole feature when its name matches, otherwise only matching
 * settings; a module name match keeps the whole module.
 */
public final class SettingsCatalog {
    /** Turns a translation key into text, or returns the fallback when there is none. */
    @FunctionalInterface
    public interface Labels {
        String label(String key, String fallback);
    }

    public enum Kind {
        SECTION, FEATURE, OPTION
    }

    /**
     * One row. {@code setting} is the feature's on/off switch for {@link Kind#FEATURE} and the
     * option itself for {@link Kind#OPTION}; null for a section. {@code description} is the one
     * line shown while the row is hovered or focused, empty when there is none.
     */
    public record Row(Kind kind, String module, FeatureDescriptor feature, Setting<?> setting, String label,
            String description) {
    }

    /** One area of the settings screen's sidebar: a module. */
    public record Area(String module, String label) {
    }

    /**
     * The sidebar order (design-language.md 9.12): everyday things first, the look last. Modules
     * not listed come after the listed ones, by id, before Appearance.
     */
    static final List<String> AREA_ORDER = List.of("everyday", "combat", "garden", "mining", "dungeons", "fishing",
            "items", "world", "performance");

    private record Item(Row row, String haystack) {
    }

    private record Group(Item section, List<FeatureGroup> features) {
    }

    private record FeatureGroup(Item feature, List<Item> options) {
    }

    private final List<Group> groups = new ArrayList<>();
    private final Labels labels;

    public SettingsCatalog(List<ModuleDescriptor> modules, Labels labels) {
        this.labels = Objects.requireNonNull(labels);
        List<ModuleDescriptor> sorted = new ArrayList<>(modules);
        sorted.sort(java.util.Comparator.comparingInt((ModuleDescriptor a) -> rank(a.id().value()))
                .thenComparing(a -> a.id().value()));
        for (ModuleDescriptor module : sorted) {
            String m = module.id().value();
            String moduleLabel = labels.label("module." + m, humanize(m));
            List<FeatureGroup> features = new ArrayList<>();
            for (FeatureDescriptor feature : module.features()) {
                String f = feature.id().value();
                String featureLabel = labels.label("feature." + f, humanize(after(f, m)));
                Setting<Boolean> toggle = Setting.toggle(f + ".enabled", feature.enabledByDefault());
                List<Item> options = new ArrayList<>();
                if (f.equals("items.value")) {
                    // Global preference, available even when the tooltip feature is off.
                    var choice = ValuationPolicy.SETTING;
                    String label = labels.label("setting.prices.valuation", "Item values");
                    options.add(new Item(new Row(Kind.OPTION, m, feature, choice, label,
                            labels.label("setting.prices.valuation.desc", "")),
                            fold(label + " prices.valuation ironman stranded bingo")));
                }
                for (Setting<?> setting : feature.settings().get()) {
                    String s = setting.id().value();
                    String rest = s.startsWith(f + ".") ? after(s, f) : after(s, m);
                    String label = labels.label("setting." + s, humanize(rest));
                    options.add(new Item(new Row(Kind.OPTION, m, feature, setting, label,
                            labels.label("setting." + s + ".desc", "")), fold(label + " " + s)));
                }
                features.add(new FeatureGroup(
                        new Item(new Row(Kind.FEATURE, m, feature, toggle, featureLabel,
                                labels.label("feature." + f + ".desc", "")), fold(featureLabel + " " + f)),
                        options));
            }
            groups.add(new Group(new Item(new Row(Kind.SECTION, m, null, null, moduleLabel, ""), fold(moduleLabel + " " + m)),
                    features));
        }
    }

    /** All rows, or those matching every word of {@code query} (case ignored). */
    public List<Row> rows(String query) {
        List<String> words = List.of(fold(query).split("\\s+")).stream().filter(w -> !w.isEmpty()).toList();
        List<Row> out = new ArrayList<>();
        for (Group group : groups) {
            boolean moduleHit = matches(group.section().haystack(), words);
            List<Row> body = new ArrayList<>();
            for (FeatureGroup fg : group.features()) {
                boolean featureHit = moduleHit || matches(fg.feature().haystack(), words);
                List<Row> options = new ArrayList<>();
                for (Item option : fg.options()) {
                    if (featureHit || matches(fg.feature().haystack() + " " + option.haystack(), words)) {
                        options.add(option.row());
                    }
                }
                if (featureHit || !options.isEmpty()) {
                    body.add(fg.feature().row());
                    body.addAll(options);
                }
            }
            if (!body.isEmpty()) {
                out.add(group.section().row());
                out.addAll(body);
            }
        }
        return out;
    }

    private static int rank(String module) {
        int at = AREA_ORDER.indexOf(module);
        if (at >= 0) {
            return at;
        }
        return "appearance".equals(module) ? AREA_ORDER.size() + 2 : AREA_ORDER.size() + 1;
    }

    /** The shown name of one value of a choice setting ({@code choice.<setting id>.<value>}). */
    public String choiceName(Setting<?> setting, String value) {
        return labels.label("choice." + setting.id().value() + "." + value, humanize(value));
    }

    /** The areas in sidebar order. */
    public List<Area> areas() {
        List<Area> out = new ArrayList<>();
        for (Group group : groups) {
            out.add(new Area(group.section().row().module(), group.section().row().label()));
        }
        return out;
    }

    /** The area whose name or id is exactly {@code text} (case ignored), if any. */
    public java.util.Optional<Area> areaNamed(String text) {
        String folded = fold(text.strip());
        return areas().stream()
                .filter(a -> fold(a.label()).equals(folded) || a.module().equals(folded))
                .findFirst();
    }

    /** An area's features, each with its options (the feature row first). */
    public List<List<Row>> features(String module) {
        List<List<Row>> out = new ArrayList<>();
        for (Group group : groups) {
            if (!group.section().row().module().equals(module)) {
                continue;
            }
            for (FeatureGroup fg : group.features()) {
                List<Row> rows = new ArrayList<>();
                rows.add(fg.feature().row());
                fg.options().forEach(o -> rows.add(o.row()));
                out.add(rows);
            }
        }
        return out;
    }

    /** Number of settings in the catalog, switches included. */
    public int size() {
        return groups.stream().mapToInt(g -> g.features().stream().mapToInt(f -> 1 + f.options().size()).sum()).sum();
    }

    private static boolean matches(String haystack, List<String> words) {
        for (String w : words) {
            if (!haystack.contains(w)) {
                return false;
            }
        }
        return true;
    }

    private static String fold(String text) {
        return text.toLowerCase(Locale.ROOT);
    }

    private static String after(String id, String prefix) {
        return id.startsWith(prefix + ".") ? id.substring(prefix.length() + 1) : id;
    }

    /** {@code s_plus_alert} as {@code S plus alert}, {@code pests.alert_at} as {@code Pests alert at}. */
    public static String humanize(String id) {
        String spaced = id.replace('.', ' ').replace('_', ' ').strip();
        if (spaced.isEmpty()) {
            return id;
        }
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }
}
