package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** The Bestiary mobs to highlight. They live as whole names in the list behind {@code /sbu highlight}. */
final class BestiaryPicks {
    private static final Setting<Boolean> HIGHLIGHT = Setting.toggle("combat.mob_highlight.enabled", true);

    private final Settings settings;
    /** Kept over warps: the page is read on one island and the mob picked on another. */
    private static final AcrossWarps<Map<String, List<String>>> VARIANTS = new AcrossWarps<>(HashMap::new);
    /** Names on a family's own page that differ from the family's, until the game closes. */
    private final Map<String, List<String>> variants;
    private Map<String, String> picked = Map.of();

    BestiaryPicks(Settings settings, Values values) {
        this.settings = settings;
        variants = VARIANTS.of(values);
    }

    void reload() {
        var next = new java.util.LinkedHashMap<String, String>();
        for (var entry : HighlightNames.read(settings.get(MobHighlight.NAMES))) {
            if (entry.exact()) next.putIfAbsent(entry.key(), entry.names().getFirst());
        }
        picked = java.util.Collections.unmodifiableMap(next);
    }

    boolean isEmpty() {
        return picked.isEmpty();
    }

    /** @param key a family's key, or null */
    boolean has(String key) {
        return key != null && picked.containsKey(key);
    }

    List<String> names() {
        return List.copyOf(picked.values());
    }

    /** A family's own page shows what its mobs are called. A family already picked gets the new names. */
    void learn(BestiaryPage page) {
        if (page.kind() != BestiaryPage.Kind.VARIANTS || page.families().isEmpty()) return;
        Family family = page.families().getFirst();
        variants.put(family.key(), page.variants());
        if (!has(family.key())) return;
        var next = new ArrayList<HighlightNames.Entry>();
        for (var entry : HighlightNames.read(settings.get(MobHighlight.NAMES))) {
            if (entry.exact() && entry.key().equals(family.key())) {
                var all = Stream.concat(entry.names().stream(), page.variants().stream()).toList();
                next.add(HighlightNames.family(entry.names().getFirst(), all));
            } else next.add(entry);
        }
        save(next);
    }

    private void save(List<HighlightNames.Entry> entries) {
        String text = HighlightNames.write(entries);
        if (!text.equals(settings.get(MobHighlight.NAMES))) settings.set(MobHighlight.NAMES, text);
    }

    private boolean toggle(Family family) {
        var next = new ArrayList<>(HighlightNames.read(settings.get(MobHighlight.NAMES)));
        boolean on = !next.removeIf(entry -> entry.exact() && entry.key().equals(family.key()));
        if (on) next.add(HighlightNames.family(family.name(), variants.getOrDefault(family.key(), List.of())));
        save(next);
        return on;
    }

    String run(String input, Collection<Family> known, BestiaryPage page) {
        if (input.isEmpty()) {
            return picked.isEmpty() ? "No Bestiary mobs highlighted. Example: /sbu bestiary Crypt Ghoul"
                    : "Highlighted: " + String.join(", ", picked.values());
        }
        if (input.equalsIgnoreCase("off")) {
            save(HighlightNames.read(settings.get(MobHighlight.NAMES)).stream().filter(e -> !e.exact()).toList());
            return "No Bestiary mobs highlighted anymore";
        }
        Family family = find(input, known, page);
        boolean on = toggle(family);
        if (!on) return family.name() + " is no longer highlighted";
        return settings.get(HIGHLIGHT) ? "Highlighting " + family.name() + " where you can see it"
                : family.name() + " picked. Turn on Mob highlight in /sbu settings to see it";
    }

    private Family find(String input, Collection<Family> known, BestiaryPage page) {
        String key = Family.key(input);
        var all = new HashMap<String, Family>();
        known.forEach(f -> all.put(f.key(), f));
        if (page != null) page.families().forEach(f -> all.putIfAbsent(f.key(), f));
        if (all.containsKey(key) && HighlightNames.safe(all.get(key).name())) return all.get(key);
        // One that is on can always go off again, also on a profile that has not seen it.
        if (picked.containsKey(key)) return named(key, picked.get(key));
        throw new IllegalArgumentException("Open the Bestiary page with " + input + " once, or use /sbu highlight " + input);
    }

    private static Family named(String key, String name) {
        return new Family(key, name, "", java.util.OptionalInt.empty(), -1, false, java.util.OptionalLong.empty(),
                java.util.OptionalLong.empty(), java.util.OptionalInt.empty(), java.util.OptionalLong.empty(), false, false, 0);
    }

    List<String> suggest(Collection<Family> known) {
        var names = Stream.concat(picked.values().stream(), known.stream().map(Family::name).sorted()).distinct();
        return Stream.concat(names, Stream.of("next", "off")).toList();
    }
}
