package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** The index preserves eviction order. Page coverage is deliberately session-only. */
final class MinionBook {
    private static final int CAP = 128;
    private final Tracker tracker;
    private CraftedMinions crafted = CraftedMinions.EMPTY;

    MinionBook(Tracker tracker) {
        this.tracker = tracker;
        if (tracker == null) return;
        // Requirements were kept per minion until the recipe catalogue replaced them.
        if (tracker.label("req").isPresent()) {
            for (String slug : index("req")) tracker.removeLabel("req." + slug);
            tracker.removeLabel("req");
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
        saved.store(saved.crafted.merge(crafted));
        return saved;
    }

    private String[] index(String key) {
        return tracker.label(key).orElse("").split(",");
    }

    CraftedMinions crafted() {
        return crafted;
    }

    void merge(CraftedMinions.Page page) {
        store(crafted.merge(page));
    }

    private void store(CraftedMinions next) {
        var icons = new LinkedHashMap<>(next.icons());
        icons.keySet().removeIf(name -> !MinionCodec.valid(name));
        trim(icons);
        if (!icons.equals(crafted.icons())) {
            icons.forEach((name, icon) -> {
                if (!icon.equals(crafted.icons().get(name))) {
                    save("crafted." + MinionCodec.slug(name), MinionCodec.encode(icon));
                }
            });
            save("crafted", icons.keySet().stream().map(MinionCodec::slug).collect(Collectors.joining(",")));
        }
        crafted = new CraftedMinions(Collections.unmodifiableMap(icons), next.pages(), next.seen(), next.stated());
    }

    private void trim(LinkedHashMap<String, ?> entries) {
        while (entries.size() > CAP) {
            String name = entries.pollFirstEntry().getKey();
            if (tracker != null) tracker.removeLabel("crafted." + MinionCodec.slug(name));
        }
    }

    private void save(String key, String value) {
        if (tracker != null && tracker.label(key).filter(value::equals).isEmpty()) tracker.setLabel(key, value);
    }
}
