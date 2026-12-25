package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class ChestSearch {
    /** Marks in the world and chests in the answer. Every line more pushes older chat away. */
    static final int MOST = 16;
    private static final int BLUE = 0xff55bbff;
    private final String[] words;
    private final long now;
    private final long stale;

    ChestSearch(String query, long now, long days) {
        words = query.toLowerCase(Locale.ROOT).split("\\s+");
        this.now = now;
        stale = days * 86_400_000L;
    }

    private boolean matches(String id, String name) {
        String text = (id + " " + name).toLowerCase(Locale.ROOT);
        for (String word : words) {
            boolean exclude = word.length() > 1 && word.startsWith("-");
            if (text.contains(exclude ? word.substring(1) : word) == exclude) return false;
        }
        return true;
    }

    private String age(long seen) {
        long ms = Math.max(0, now - seen);
        String time = ms < 60_000 ? "just now" : ms < 3_600_000 ? ms / 60_000 + " min ago"
                : ms < 86_400_000 ? ms / 3_600_000 + " h ago" : ms / 86_400_000 + " d ago";
        return ms >= stale ? "§8seen " + time + "§r" : "seen " + time;
    }

    record Hit(Chest chest, long count) {
        void mark(List<Shape> shapes) {
            shapes.add(new Shape.Outline(new Box(chest.min(), chest.max().add(1, 1, 1)), BLUE, false, true));
            shapes.add(new Shape.Label(chest.center().add(0, .8, 0), "Chest · " + count, BLUE, true, true));
        }
    }

    record Result(String text, List<Hit> marks) {}

    Result find(List<Chest> chests, List<StorageStock.Page> pages, Vec3 feet) {
        var hits = new ArrayList<Hit>();
        long total = 0;
        for (Chest chest : chests) {
            long count = chest.entries().stream().filter(e -> matches(e.id(), e.name())).mapToLong(e -> e.count()).sum();
            if (count > 0) {
                hits.add(new Hit(chest, count));
                total += count;
            }
        }
        if (feet != null) hits.sort(Comparator.comparingDouble(h -> h.chest().center().distanceTo(feet)));
        var lines = new StringBuilder();
        for (Hit hit : hits.subList(0, Math.min(MOST, hits.size()))) {
            Chest chest = hit.chest();
            Vec3 p = chest.min();
            lines.append("\nChest ");
            if (feet == null) lines.append("at ").append((int) p.x()).append(' ').append((int) p.y()).append(' ').append((int) p.z());
            else lines.append(Math.round(chest.center().distanceTo(feet))).append(" blocks away");
            lines.append(" · ").append(hit.count()).append(" · ").append(age(chest.seenMillis()));
        }
        if (hits.size() > MOST) lines.append("\n+").append(hits.size() - MOST).append(" more chests");
        for (var page : pages) {
            long count = page.entries().stream().filter(e -> matches(e.priceKey(), e.name())).mapToLong(e -> e.count()).sum();
            if (count <= 0) continue;
            total += count;
            lines.append(page.storage().equals("backpack") ? "\nBackpack " : "\nEnder Chest ")
                    .append(page.number()).append(" · ").append(count).append(" · ").append(age(page.readMillis()));
        }
        String text = total == 0 && chests.isEmpty() && pages.isEmpty() ? "No chests seen yet. Open your island chests and storage once."
                : total == 0 ? "Not found in " + chests.size() + (chests.size() == 1 ? " chest" : " chests") + " and "
                        + pages.size() + (pages.size() == 1 ? " storage page." : " storage pages.")
                : total + " found" + lines;
        return new Result(text, feet == null ? List.of() : hits.stream().limit(MOST).toList());
    }
}
