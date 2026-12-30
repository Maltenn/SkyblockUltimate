package io.github.maltenn.skyblockultimate.core.setting;

import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.core.price.ValuationPolicy;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * The rows of the settings screen: one section per module, one switch per feature, then the
 * feature's own settings (its {@code public static final Setting} fields, listed by the annotation
 * processor). Search ({@link SettingsSearch}) lists the best matches first.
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

    private record Item(Row row, SettingsSearch.Text text) {
    }

    private record Group(Item section, List<FeatureGroup> features) {
    }

    private record FeatureGroup(Item feature, List<Item> options) {
    }

    private final List<Group> groups = new ArrayList<>();
    private final java.util.Map<io.github.maltenn.skyblockultimate.api.Id, Row> byId = new java.util.HashMap<>();
    private final Labels labels;
    private final SettingsSearch search;

    public SettingsCatalog(List<ModuleDescriptor> modules, Labels labels) {
        this(modules, labels, feature -> feature.settings().get());
    }

    /** @param settingsOf the settings to list for a feature, for a screen that adds rows of its own */
    public SettingsCatalog(List<ModuleDescriptor> modules, Labels labels,
            java.util.function.Function<FeatureDescriptor, List<Setting<?>>> settingsOf) {
        this.labels = Objects.requireNonNull(labels);
        this.search = new SettingsSearch(labels.label("settings.same_words", ""));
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
                    options.add(option(m, feature, ValuationPolicy.SETTING, "Item values", "ironman stranded bingo"));
                }
                for (Setting<?> setting : settingsOf.apply(feature)) {
                    String s = setting.id().value();
                    String rest = s.startsWith(f + ".") ? after(s, f) : after(s, m);
                    // Settings many features share ("hud", "sound") are named once, by the last part of their id.
                    String leaf = s.substring(s.lastIndexOf('.') + 1);
                    options.add(option(m, feature, setting,
                            labels.label("setting_word." + leaf, humanize(rest)), ""));
                }
                String line = labels.label("feature." + f + ".desc", "");
                features.add(new FeatureGroup(new Item(new Row(Kind.FEATURE, m, feature, toggle, featureLabel, line),
                        SettingsSearch.Text.of(featureLabel, labels.label("feature." + f + ".words", ""),
                                spaced(f) + " " + moduleLabel, "", line)), options));
            }
            groups.add(new Group(new Item(new Row(Kind.SECTION, m, null, null, moduleLabel, ""),
                    SettingsSearch.Text.of(moduleLabel, "", m, "", "")),
                    features));
        }
        for (Group group : groups) {
            for (FeatureGroup fg : group.features()) {
                byId.put(fg.feature().row().setting().id(), fg.feature().row());
                fg.options().forEach(o -> byId.putIfAbsent(o.row().setting().id(), o.row()));
            }
        }
    }

    private Item option(String module, FeatureDescriptor feature, Setting<?> setting, String fallback, String words) {
        String id = setting.id().value();
        String label = labels.label("setting." + id, fallback);
        boolean mark = MarkStyle.is(setting);
        String line = labels.label("setting." + id + ".desc", mark
                ? labels.label(MarkStyle.mayShowThroughWalls(setting) ? "mark.place" : "mark.seen", "")
                : SettingText.typed(setting) ? SettingText.range(setting) : "");
        StringBuilder choices = new StringBuilder();
        setting.choices().forEach(value -> choices.append(choiceName(setting, value)).append(' '));
        return new Item(new Row(Kind.OPTION, module, feature, setting, label, line), SettingsSearch.Text.of(label,
                labels.label("setting." + id + ".words", mark ? labels.label("mark.words", words) : words), spaced(id), choices.toString(), line));
    }

    /** With at most this many features found, their settings are listed too. */
    private static final int FEW = 3;

    private record FoundOption(Row row, int score) {
    }

    /** @param options the settings that fit better than the feature itself, or null when none does */
    private record Found(Item feature, List<FoundOption> options, int score) {
        Found from(int least) {
            if (options == null) return this;
            var good = options.stream().filter(o -> o.score() >= least).toList();
            return new Found(feature, good.isEmpty() ? null : good, score);
        }
    }

    private record FoundGroup(Row section, List<Found> features, int score) {
    }

    /** All rows, or those that fit {@code query}, the best area and feature first. */
    public List<Row> rows(String query) {
        if (query.isBlank()) {
            List<Row> out = new ArrayList<>();
            for (Group group : groups) {
                if (!group.features().isEmpty()) {
                    out.add(group.section().row());
                }
                for (FeatureGroup fg : group.features()) {
                    out.add(fg.feature().row());
                    fg.options().forEach(o -> out.add(o.row()));
                }
            }
            return out;
        }
        List<SettingsSearch.Term> terms = search.terms(query);
        for (SettingsSearch.Mode mode : SettingsSearch.Mode.values()) {
            List<Row> out = find(SettingsSearch.split(query), terms, mode);
            if (!out.isEmpty()) {
                return out;
            }
        }
        return List.of();
    }

    /** The settings that {@code changed} says are not at their default, under their features and areas. */
    List<Row> changed(java.util.function.Predicate<Row> changed) {
        List<Row> out = new ArrayList<>();
        for (Group group : groups) {
            boolean named = false;
            for (FeatureGroup fg : group.features()) {
                List<Row> options = fg.options().stream().map(Item::row).filter(changed).toList();
                if (options.isEmpty() && !changed.test(fg.feature().row())) {
                    continue;
                }
                if (!named) {
                    out.add(group.section().row());
                    named = true;
                }
                out.add(fg.feature().row());
                out.addAll(options);
            }
        }
        return out;
    }

    private List<Row> find(List<String> query, List<SettingsSearch.Term> terms, SettingsSearch.Mode mode) {
        if (terms.isEmpty()) {
            return List.of();
        }
        boolean typos = mode == SettingsSearch.Mode.TYPOS;
        int asked = (int) terms.stream().filter(t -> !t.generic()).count();
        int missing = switch (mode) {
            case ALL, TYPOS -> 0;
            case BUT_ONE -> asked < 3 ? 0 : 1;
            case ANY -> asked - 1;
        };
        double[] weights = weights(terms, typos);
        List<FoundGroup> found = new ArrayList<>();
        for (Group group : groups) {
            List<Found> features = new ArrayList<>();
            for (FeatureGroup fg : group.features()) {
                int[] own = new int[terms.size()];
                for (int i = 0; i < own.length; i++) {
                    own[i] = SettingsSearch.score(fg.feature().text(), terms.get(i), typos);
                }
                int best = total(own, terms, weights, missing);
                best += best * SettingsSearch.phrase(fg.feature().text(), query) / 4;
                boolean named = best > 0;
                List<FoundOption> options = new ArrayList<>();
                for (Item option : fg.options()) {
                    int[] both = own.clone();
                    boolean itself = false;
                    for (int i = 0; i < both.length; i++) {
                        int score = SettingsSearch.score(option.text(), terms.get(i), typos);
                        // The option's id repeats the feature's: only a better fit is its own.
                        if (score > both[i]) {
                            both[i] = score;
                            itself = true;
                        }
                    }
                    int score = itself ? total(both, terms, weights, missing) : 0;
                    if (score > 0) {
                        options.add(new FoundOption(option.row(), score * 8 / 10));
                        best = Math.max(best, score * 8 / 10);
                    }
                }
                if (best > 0) {
                    features.add(new Found(fg.feature(), named && options.isEmpty() ? null : options, best));
                }
            }
            if (!features.isEmpty()) {
                features.sort(java.util.Comparator.comparingInt((Found f) -> -f.score()));
                found.add(new FoundGroup(group.section().row(), features, features.getFirst().score()));
            }
        }
        // Far weaker matches than the best one only push it out of sight.
        int most = found.stream().mapToInt(FoundGroup::score).max().orElse(0);
        long many = found.stream().flatMap(g -> g.features().stream()).filter(f -> f.score() >= most * WEAK / 100).count();
        int least = most * (many > CROWD ? WEAK_IN_A_CROWD : WEAK) / 100;
        found.replaceAll(g -> new FoundGroup(g.section(), g.features().stream().filter(f -> f.score() >= least)
                .map(f -> f.from(least)).toList(), g.score()));
        found.removeIf(g -> g.features().isEmpty());
        found.sort(java.util.Comparator.comparingInt((FoundGroup g) -> -g.score()));
        boolean few = found.stream().mapToInt(g -> g.features().size()).sum() <= FEW;
        List<Row> out = new ArrayList<>();
        for (FoundGroup group : found) {
            out.add(group.section());
            for (Found f : group.features()) {
                out.add(f.feature().row());
                if (f.options() != null) {
                    f.options().forEach(o -> out.add(o.row()));
                } else if (few) {
                    out.addAll(split(optionsOf(f.feature().row())).main());
                }
            }
        }
        return out;
    }

    /** Matches under this share of the best one's score, in percent, are left out. */
    private static final int WEAK = 40;
    /** With more features than this only the good matches are listed: a long list hides them. */
    private static final int CROWD = 12;
    private static final int WEAK_IN_A_CROWD = 60;

    /** How much each word tells: one that fits few features says more than one that fits a hundred. */
    private double[] weights(List<SettingsSearch.Term> terms, boolean typos) {
        double[] out = new double[terms.size()];
        for (int i = 0; i < out.length; i++) {
            if (terms.get(i).generic()) {
                out[i] = 0.5;
                continue;
            }
            int all = 0;
            int fits = 0;
            for (Group group : groups) {
                for (FeatureGroup fg : group.features()) {
                    all++;
                    fits += SettingsSearch.score(fg.feature().text(), terms.get(i), typos) > 0 ? 1 : 0;
                }
            }
            out[i] = 1 + Math.log((1.0 + all) / (1 + fits));
        }
        return out;
    }

    /** The sum of a row's scores, or 0 when more than {@code missing} words are not found. */
    private static int total(int[] scores, List<SettingsSearch.Term> terms, double[] weights, int missing) {
        double sum = 0;
        int lost = 0;
        for (int i = 0; i < scores.length; i++) {
            // With words missing, the others must be names or search words, not any word of a description.
            if (terms.get(i).generic()) {
                sum += scores[i] * weights[i];
            } else if (scores[i] == 0 || missing > 0 && scores[i] < SettingsSearch.STRONG) {
                lost++;
            } else {
                sum += scores[i] * weights[i];
            }
        }
        return lost > missing ? 0 : (int) Math.round(sum * 10);
    }

    private List<Row> optionsOf(Row featureRow) {
        for (Group group : groups) {
            for (FeatureGroup fg : group.features()) {
                if (fg.feature().row().equals(featureRow)) {
                    return fg.options().stream().map(Item::row).toList();
                }
            }
        }
        return List.of();
    }

    /** A feature's settings in two parts: {@code main} in sight, {@code more} behind one row. */
    public record Split(List<Row> main, List<Row> more) {
    }

    /** A feature with up to this many settings shows them all. */
    static final int FEW_OPTIONS = 6;
    /** Fewer than this are not worth a row that hides them. */
    static final int LEAST_MORE = 3;

    /**
     * Splits a feature's settings so the ones players come for stand alone (Marc: "worried about many
     * options"): {@link Setting.Place} decides, and without one, switches and choices come first and
     * numbers, colours and free text are fine tuning. The Appearance page is a list of looks and stays whole.
     */
    public static Split split(List<Row> options) {
        if (options.size() <= FEW_OPTIONS || "appearance".equals(options.getFirst().module())) {
            return new Split(List.copyOf(options), List.of());
        }
        List<Row> main = new ArrayList<>();
        List<Row> more = new ArrayList<>();
        for (Row option : options) {
            boolean tuning = switch (option.setting().place()) {
                case MAIN -> false;
                case MORE -> true;
                case AUTO -> switch (option.setting().kind()) {
                    case TOGGLE, CHOICE -> false;
                    case NUMBER, WHOLE_NUMBER, TEXT, COLOR -> true;
                };
            };
            (tuning ? more : main).add(option);
        }
        return more.size() < LEAST_MORE || main.isEmpty() ? new Split(List.copyOf(options), List.of())
                : new Split(List.copyOf(main), List.copyOf(more));
    }

    private static String spaced(String id) {
        return id.replace('.', ' ').replace('_', ' ');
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
        // How a thing is marked in the world is the same choice everywhere.
        return labels.label("choice." + setting.id().value() + "." + value, MarkStyle.is(setting)
                ? labels.label("mark." + value, humanize(value)) : humanize(value));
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

    /** The row of a setting or a feature's switch, by the setting's id. */
    java.util.Optional<Row> row(io.github.maltenn.skyblockultimate.api.Id id) {
        return java.util.Optional.ofNullable(byId.get(id));
    }

    /** Number of settings in the catalog, switches included. */
    public int size() {
        return groups.stream().mapToInt(g -> g.features().stream().mapToInt(f -> 1 + f.options().size()).sum()).sum();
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
