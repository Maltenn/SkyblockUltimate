package io.github.maltenn.skyblockultimate.features.everyday;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Outcome;
import java.util.TreeMap;
import java.util.TreeSet;

final class RabbitBook {
    private static final Gson CODEC = new Gson();
    record Rabbit(Rarity rarity, boolean found, Long duplicates, long seenAt, RabbitMenuRead.Tie tie) {}

    final TreeMap<String, Rabbit> rabbits = new TreeMap<>();
    RabbitMenuRead.Summary summary;
    long seenAt;
    long added;
    boolean completed;
    String last;
    /** Pages of the collection menu, and which of them were open once. */
    int pages;
    TreeSet<Integer> opened = new TreeSet<>();

    void read(RabbitMenuRead menu, long now) {
        if (menu.summary() != null) {
            summary = menu.summary();
            seenAt = now;
            added = 0;
            completed |= found() == summary.total();
        }
        if (menu.page() > 0) {
            if (pages != menu.pages()) opened.clear();
            pages = menu.pages();
            opened.add(menu.page());
        }
        for (var head : menu.heads()) {
            Rabbit old = rabbits.get(head.name());
            Rarity rarity = old != null && old.rarity != null ? old.rarity : head.rarity();
            Long count = head.duplicates() == null && old != null ? old.duplicates : head.duplicates();
            rabbits.put(head.name(), new Rabbit(rarity, head.found(), count, now, head.tie()));
        }
    }

    long found() {
        return summary.found() + added;
    }

    double percent() {
        return added == 0 ? summary.percent() : Math.round(1000.0 * found() / summary.total()) / 10.0;
    }

    boolean apply(RabbitFind find) {
        last = find.description();
        Rabbit old = rabbits.get(find.name());
        Long count = old == null ? null : old.duplicates;
        boolean found = old != null && old.found;
        if (find.outcome() == Outcome.DUPLICATE) count = count == null ? 1L : count + 1;
        if (find.outcome() == Outcome.NEW) {
            if (count == null) count = 0L;
            if (summary != null && found() < summary.total()) added++;
        }
        found |= find.outcome() == Outcome.NEW || find.outcome() == Outcome.DUPLICATE;
        rabbits.put(find.name(), new Rabbit(find.rarity(), found, count, find.at().toEpochMilli(),
                old == null ? null : old.tie));
        if (!completed && summary != null && found() == summary.total()) {
            completed = true;
            return true;
        }
        return false;
    }

    int unread() {
        return Math.max(0, pages - opened.size());
    }

    long counted() {
        return rabbits.values().stream().filter(r -> r.found && r.duplicates != null).count();
    }

    long capped(long cap) {
        return rabbits.values().stream().filter(r -> r.found && r.duplicates != null && r.duplicates >= cap).count();
    }

    String encode() {
        return CODEC.toJson(this);
    }

    static RabbitBook decode(String label) {
        try {
            RabbitBook book = CODEC.fromJson(label, RabbitBook.class);
            if (book != null && book.rabbits != null && book.opened != null) return book;
        } catch (JsonParseException ignored) {
            // A damaged label must not disable live tracking.
        }
        return new RabbitBook();
    }
}
