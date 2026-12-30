package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.AccessoryBag.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.*;

final class AccessoryBook {
    private static final long WEEK = 7 * 86_400;
    final Map<Integer, Page> pages = new TreeMap<>();
    int count;
    String sort = "";
    Optional<Slots> slots = Optional.empty();
    long readAt;
    /** When each page was read, in epoch seconds. Pages saved by an earlier version are missing here. */
    final Map<Integer, Long> times = new TreeMap<>();

    void put(Page page, long now) {
        if (page.page() < 1 || page.page() > page.pages()) return;
        // The bag's own search shows fewer pages for a moment: that is not a new bag.
        if (count > 0 && page.pages() < count - 1 && now - readAt < WEEK) return;
        if (page.pages() != count || !sort.equals(page.sort())) {
            pages.clear();
            times.clear();
            slots = Optional.empty();
        }
        count = page.pages();
        sort = page.sort();
        pages.put(page.page(), page);
        if (page.slots().isPresent()) slots = page.slots();
        readAt = now;
        times.put(page.page(), now);
    }

    boolean complete() { return count > 0 && pages.size() == count; }

    void save(Tracker tracker) {
        int old = count(tracker);
        for (int n = 1; n <= Math.max(old, count); n++) {
            String key = "page." + n;
            Page page = pages.get(n);
            if (page == null) {
                tracker.removeLabel(key);
                continue;
            }
            var rows = new JsonArray();
            for (var item : page.owned()) {
                var row = new JsonArray();
                row.add(item.id() + ":" + item.mp() + ":" + (item.recomb() ? 1 : 0) + (item.plain() ? ":plain" : ""));
                row.add(item.slot());
                row.add(item.rarity().map(Enum::name).orElse(""));
                row.add(item.estimated());
                if (item.hint().isEmpty()) tracker.removeLabel("hint." + item.id());
                else tracker.setLabel("hint." + item.id(), item.hint());
                rows.add(row);
            }
            for (var item : page.missing()) {
                var row = new JsonArray();
                row.add(item.id());
                row.add(item.slot());
                row.add(item.name());
                row.add(item.stage());
                row.add(item.howTo());
                rows.add(row);
            }
            tracker.setLabel(key, rows.toString());
        }
        tracker.setLabel("pages", Integer.toString(count));
        tracker.setLabel("sort", sort);
        tracker.setLabel("read_at", Long.toString(readAt));
        var read = new StringBuilder();
        times.forEach((page, seconds) -> read.append(page).append('=').append(seconds).append(';'));
        tracker.setLabel("page_times", read.toString());
        if (slots.isPresent()) tracker.setLabel("slots", slots.get().used() + "/" + slots.get().total());
        else tracker.removeLabel("slots");
    }

    private static int count(Tracker tracker) {
        try { return Math.clamp(Integer.parseInt(tracker.label("pages").orElse("0")), 0, 999); }
        catch (NumberFormatException invalid) { return 0; }
    }

    static AccessoryBook restore(Tracker tracker) {
        var book = new AccessoryBook();
        book.count = count(tracker);
        book.sort = tracker.label("sort").orElse("");
        try {
            book.readAt = Long.parseLong(tracker.label("read_at").orElse("0"));
            if (tracker.label("slots").isPresent()) {
                var s = tracker.label("slots").orElseThrow().split("/");
                book.slots = Optional.of(new Slots(Integer.parseInt(s[0]), Integer.parseInt(s[1])));
            }
        } catch (RuntimeException ignored) { /* Pages are independently recoverable. */ }
        for (String row : tracker.label("page_times").orElse("").split(";")) {
            String[] fields = row.split("=");
            try {
                if (fields.length == 2) book.times.put(Integer.parseInt(fields[0]), Long.parseLong(fields[1]));
            } catch (NumberFormatException damaged) { /* Its age stays unknown. */ }
        }
        for (int n = 1; n <= book.count; n++) {
            var label = tracker.label("page." + n);
            if (label.isEmpty()) continue;
            try {
                var owned = new ArrayList<Owned>();
                var missing = new ArrayList<Missing>();
                for (var element : JsonParser.parseString(label.get()).getAsJsonArray()) {
                    var row = element.getAsJsonArray();
                    String key = row.get(0).getAsString();
                    int slot = row.get(1).getAsInt();
                    if (slot < 9 || slot > 44) throw new IllegalArgumentException("Invalid slot");
                    if (row.size() == 5) {
                        missing.add(new Missing(slot, row.get(2).getAsString(), key,
                                row.get(3).getAsString(), row.get(4).getAsString()));
                    } else {
                        String[] fields = key.split(":");
                        if (row.size() != 4 || fields.length < 3 || fields.length > 4 || fields[0].isBlank()
                                || !(fields[2].equals("0") || fields[2].equals("1"))) {
                            throw new IllegalArgumentException("Invalid accessory");
                        }
                        owned.add(new Owned(slot, fields[0], Rarity.parse(row.get(2).getAsString()),
                                fields[2].equals("1"), Integer.parseInt(fields[1]), row.get(3).getAsBoolean(),
                                tracker.label("hint." + fields[0]).orElse(""), fields.length == 4));
                    }
                }
                book.pages.put(n, new Page(owned, missing, book.slots, n, book.count, book.sort));
            } catch (RuntimeException ignored) { /* Re-read just this page. */ }
        }
        return book;
    }
}
