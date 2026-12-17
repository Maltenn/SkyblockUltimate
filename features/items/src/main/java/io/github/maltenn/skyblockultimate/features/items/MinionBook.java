package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.features.items.MinionCosts.Requirement;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** The two indexes preserve eviction order. Page coverage is deliberately session-only. */
final class MinionBook {
    private static final int CAP = 128;
    private final Tracker tracker;
    private final LinkedHashMap<String, Requirement> learned = new LinkedHashMap<>();
    private CraftedMinions crafted = CraftedMinions.EMPTY;

    MinionBook(Tracker tracker) {
        this.tracker = tracker;
        if (tracker == null) return;
        for (String slug : index("req")) {
            tracker.label("req." + slug).flatMap(MinionCodec::requirement)
                    .filter(r -> slug.equals(MinionCodec.slug(r.minion())))
                    .ifPresent(r -> learned.put(r.minion(), r));
            if (learned.size() == CAP) break;
        }
        var saved = new LinkedHashMap<String, CraftedMinions.Icon>();
        for (String slug : index("crafted")) {
            tracker.label("crafted." + slug).flatMap(MinionCodec::icon)
                    .filter(i -> slug.equals(MinionCodec.slug(i.name())))
                    .ifPresent(i -> saved.put(i.name(), i));
            if (saved.size() == CAP) break;
        }
        crafted = new CraftedMinions(Collections.unmodifiableMap(saved), 0, Set.of());
    }

    boolean pending() {
        return tracker == null;
    }

    /** Profile identification can arrive after the first menu. Keep its readings in memory until then. */
    MinionBook attach(Tracker identified) {
        var saved = new MinionBook(identified);
        learned.values().forEach(saved::learn);
        saved.store(saved.crafted.merge(crafted));
        return saved;
    }

    private String[] index(String key) {
        return tracker.label(key).orElse("").split(",");
    }

    Map<String, Requirement> learned() {
        return Collections.unmodifiableMap(learned);
    }

    CraftedMinions crafted() {
        return crafted;
    }

    void learn(Requirement r) {
        if (!MinionCodec.valid(r.minion()) || r.equals(learned.get(r.minion()))) return;
        learned.putLast(r.minion(), r);
        trim("req", learned);
        save("req." + MinionCodec.slug(r.minion()), MinionCodec.encode(r));
        saveIndex("req", learned);
    }

    void merge(CraftedMinions.Page page) {
        store(crafted.merge(page));
    }

    private void store(CraftedMinions next) {
        var icons = new LinkedHashMap<>(next.icons());
        icons.keySet().removeIf(name -> !MinionCodec.valid(name));
        trim("crafted", icons);
        if (!icons.equals(crafted.icons())) {
            icons.forEach((name, icon) -> {
                if (!icon.equals(crafted.icons().get(name))) {
                    save("crafted." + MinionCodec.slug(name), MinionCodec.encode(icon));
                }
            });
            saveIndex("crafted", icons);
        }
        crafted = new CraftedMinions(Collections.unmodifiableMap(icons), next.pages(), next.seen());
    }

    private void trim(String key, LinkedHashMap<String, ?> entries) {
        while (entries.size() > CAP) {
            String name = entries.pollFirstEntry().getKey();
            if (tracker != null) tracker.removeLabel(key + "." + MinionCodec.slug(name));
        }
    }

    private void saveIndex(String key, Map<String, ?> entries) {
        save(key, entries.keySet().stream().map(MinionCodec::slug).collect(Collectors.joining(",")));
    }

    private void save(String key, String value) {
        if (tracker != null && tracker.label(key).filter(value::equals).isEmpty()) tracker.setLabel(key, value);
    }
}
