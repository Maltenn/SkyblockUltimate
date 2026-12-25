package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CompactorReading.*;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.*;

/** What the compactors of single skills are set to. Only their menus tell, so each page is remembered per profile. */
final class SkillCompactors {
    static final String UNOPENED = "Open it once to see its items";
    static final String MORE_PAGES = "Open its other pages too";
    static final String NONE_ON = "No enabled items seen in it";

    private final Tracker store;
    private final Prices prices;

    SkillCompactors(Tracker store, Prices prices) {
        this.store = store;
        this.prices = prices;
    }

    /** Whether this menu told something new. */
    boolean read(Menu menu) {
        var title = CompactorPatterns.SKILL_TITLE.compiled().matcher(menu.title().strip());
        if (!title.matches()) return false;
        var enabled = new LinkedHashSet<String>();
        boolean items = false;
        for (var item : menu.items()) {
            int column = item.slot() % 9;
            boolean inside = column > 0 && column < 8 && item.slot() > 8 && item.slot() < menu.slots() - 9;
            if (!inside) continue;
            var id = item.skyblockId().or(() -> prices.idForName(item.name()));
            if (id.isEmpty()) continue;
            items = true;
            if (item.lore().stream().anyMatch(l -> CompactorPatterns.SKILL_ENABLED.compiled().matcher(l.strip()).matches())) {
                enabled.add(id.get());
            }
        }
        // The contents arrive after the title.
        if (!items) return false;
        String skill = title.group("skill").toUpperCase(Locale.ROOT);
        boolean paged = title.group("page") != null;
        boolean news = set(skill + ".pages", paged ? title.group("pages") : "1");
        return set(skill + "." + (paged ? title.group("page") : "1"), String.join(",", enabled)) || news;
    }

    private boolean set(String key, String value) {
        if (store.label(key).filter(value::equals).isPresent()) return false;
        store.setLabel(key, value);
        return true;
    }

    /** The device with what its menu showed; any other device as it is. */
    Device fill(Device device) {
        if (!device.ofSkill()) return device;
        int pages = store.label(device.skill() + ".pages").map(SkillCompactors::pages).orElse(0);
        var ids = new LinkedHashSet<String>();
        int seen = 0;
        for (int page = 1; page <= pages; page++) {
            var saved = store.label(device.skill() + "." + page);
            if (saved.isEmpty()) continue;
            seen++;
            for (String id : saved.get().split(",")) if (!id.isBlank()) ids.add(id.strip());
        }
        var entries = new ArrayList<Entry>();
        for (String id : ids) entries.add(new Entry(entries.size(), id));
        String hint = seen == 0 ? UNOPENED : seen < pages ? MORE_PAGES : entries.isEmpty() ? NONE_ON : "";
        return new Device(device.kind(), device.skill(), device.tier(), entries, device.status(), device.capacity(), hint);
    }

    private static int pages(String saved) {
        try {
            return Math.clamp(Integer.parseInt(saved), 0, 20);
        } catch (NumberFormatException damaged) {
            return 0;
        }
    }
}
