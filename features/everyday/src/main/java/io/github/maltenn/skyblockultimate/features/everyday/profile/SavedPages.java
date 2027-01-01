package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileSheet.Page.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.CollectionProgress;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.features.everyday.TierBook;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileSheet.Page;
import io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileSheet.Row;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The museum, bestiary, garden, minion and collection pages, made from what those features saved for this profile. Read when the
 * viewer opens, not while playing. The formats belong to MuseumBook, BestiaryMemory, CropMilestones, GardenLevel,
 * PlotCosts, VisitorTally, MinionBook and TierBook. What does not read as expected is left out.
 */
final class SavedPages {
    static final List<Page> PAGES = List.of(MUSEUM, BESTIARY, GARDEN, MINIONS, COLLECTIONS);
    private static final List<String> CROPS = List.of("Wheat", "Carrot", "Potato", "Pumpkin", "Sugar Cane", "Melon",
            "Cactus", "Cocoa Beans", "Mushroom", "Nether Wart", "Sunflower", "Moonflower", "Wild Rose");
    private static final int PLOTS = 24, ROWS = 30, LINES = 8;

    private final Trackers trackers;
    private final Map<String, Row> rows = new TreeMap<>();

    private SavedPages(Trackers trackers) {
        this.trackers = trackers;
    }

    static Map<String, Row> read(Trackers trackers) {
        var pages = new SavedPages(trackers);
        for (Runnable page : List.<Runnable>of(pages::museum, pages::bestiary, pages::garden, pages::minions, pages::collections)) {
            try {
                page.run();
            } catch (RuntimeException damaged) {
                // One damaged save must not take the other pages along.
            }
        }
        return pages.rows;
    }

    /** @param seen when it was read, 0 when the feature does not keep that */
    private void row(Page page, String name, String icon, List<String> lore, long seen, String source) {
        // Numbered, so that a page keeps this order.
        String id = page.name().toLowerCase(Locale.ROOT) + (100 + rows.size());
        rows.put(id, new Row(page, name, icon, 1, lore, 0, seen, source));
    }

    private Tracker tracker(String id) {
        return trackers.tracker(Id.of(id));
    }

    private static String number(long n) {
        return String.format(Locale.US, "%,d", n);
    }

    private static String percent(long part, long whole) {
        return part >= whole ? "Complete" : Math.min(99, part * 100 / whole) + "%";
    }

    private void museum() {
        var saved = tracker("items.museum").label("museum").orElse("");
        if (saved.isEmpty()) return;
        JsonObject book = JsonParser.parseString(saved).getAsJsonObject();
        record Count(long done, long all, long seen) {}
        var categories = new TreeMap<String, Count>();
        long newest = 0;
        for (var entry : book.getAsJsonObject("seen").entrySet()) {
            var seen = entry.getValue().getAsJsonObject();
            long at = seen.get("seenAt").getAsLong();
            newest = Math.max(newest, at);
            if (!seen.has("category")) continue;
            boolean done = seen.get("status").getAsString().equals("DONATED");
            categories.merge(seen.get("category").getAsString(), new Count(done ? 1 : 0, 1, at),
                    (a, b) -> new Count(a.done + b.done, a.all + b.all, Math.max(a.seen, b.seen)));
        }
        long done = whole(book, "done"), total = whole(book, "total");
        if (done >= 0 && total > 0) {
            row(MUSEUM, "Donated " + number(done) + "/" + number(total), "museum",
                    List.of(percent(done, total)), newest, "Museum");
        }
        if (whole(book, "milestone") >= 0) row(MUSEUM, "Milestone " + whole(book, "milestone"), "overview",
                whole(book, "xpTotal") > 0 ? List.of(number(whole(book, "xp")) + "/" + number(whole(book, "xpTotal")) + " XP") : List.of(),
                newest, "Museum");
        if (whole(book, "special") >= 0) row(MUSEUM, "Special items " + number(whole(book, "special")), "essence", List.of(), newest, "Museum");
        categories.forEach((name, count) -> row(MUSEUM, name + " " + count.done + "/" + count.all, "gear",
                List.of(percent(count.done, count.all), "Of the items on the pages you opened"), count.seen, "Museum"));
    }

    private static long whole(JsonObject from, String key) {
        return from.has(key) && from.get(key).isJsonPrimitive() ? from.get(key).getAsLong() : -1;
    }

    private record Mob(String name, int tier, long kills, long max, boolean complete, long seen) {
        long left() {
            return max > 0 && kills >= 0 ? Math.max(0, max - kills) : Long.MAX_VALUE;
        }

        String line() {
            return name + (tier > 0 ? " " + tier : "") + (max > 0 && kills >= 0
                    ? " · " + number(left()) + " " + Plural.of(left(), "kill") + " to max" : kills >= 0 ? " · " + number(kills) + " " + Plural.of(kills, "kill") : "");
        }
    }

    private void bestiary() {
        var tracker = tracker("bestiary");
        var areas = new TreeMap<String, List<Mob>>();
        int known = 0, complete = 0;
        long newest = 0;
        for (String key : tracker.label("index").orElse("").split(";")) {
            String[] f = tracker.label("family." + key).orElse("").split(";", 13);
            if (f.length != 13 || !f[0].equals("1") || f[10].equals("true")) continue;
            var mob = new Mob(f[12], Integer.parseInt(f[2]), Long.parseLong(f[3]), Long.parseLong(f[6]),
                    f[9].equals("true"), Long.parseLong(f[1]));
            known++;
            if (mob.complete) complete++;
            newest = Math.max(newest, mob.seen);
            areas.computeIfAbsent(f[11].isBlank() ? "Seen in the tab list" : f[11], ignored -> new ArrayList<>()).add(mob);
        }
        var milestone = tracker.label("milestone");
        if (milestone.isPresent()) row(BESTIARY, "Milestone " + milestone.get(), "overview", List.of(), 0, "Bestiary");
        if (known == 0) return;
        row(BESTIARY, "Maxed " + complete + "/" + known, "combat",
                List.of(percent(complete, known), "Of the mobs you have looked at"), newest, "Bestiary");
        areas.entrySet().stream().limit(ROWS).forEach(area -> {
            var open = area.getValue().stream().filter(m -> !m.complete).sorted(Comparator.comparingLong(Mob::left)).toList();
            int all = area.getValue().size();
            var lore = new ArrayList<String>();
            lore.add(percent(all - open.size(), all));
            open.stream().limit(LINES).forEach(m -> lore.add(m.line()));
            if (open.size() > LINES) lore.add((open.size() - LINES) + " more");
            row(BESTIARY, area.getKey() + " " + (all - open.size()) + "/" + all, "sword", lore,
                    area.getValue().stream().mapToLong(Mob::seen).max().orElse(0), "Bestiary");
        });
    }

    private void garden() {
        var level = tracker("garden_level");
        var xp = level.label("total").filter(t -> t.startsWith("v1:")).map(t -> Long.parseLong(t.substring(3)));
        var title = level.label("level").map(l -> "Garden level " + l);
        if (title.isPresent() || xp.isPresent()) {
            row(GARDEN, title.orElse("Garden"), "farming", xp.map(n -> List.of(number(n) + " XP")).orElse(List.of()), 0, "Garden");
        }
        var plots = tracker("garden.plot_cost");
        int open = 0, read = 0;
        for (int i = 1; i <= PLOTS; i++) {
            String state = plots.label("state_" + i).orElse("");
            if (!state.isEmpty()) read++;
            if (state.equals("OPEN") || state.equals("GREENHOUSE")) open++;
        }
        if (read == PLOTS) row(GARDEN, "Plots " + open + "/" + PLOTS, "plots", List.of(percent(open, PLOTS)), 0, "Configure Plots");
        var visitors = tracker("garden_visitors");
        long accepted = Math.round(visitors.total("accepted")), refused = Math.round(visitors.total("refused"));
        if (accepted + refused > 0) {
            row(GARDEN, "Visitors served " + number(accepted), "head", List.of("Refused " + number(refused)), 0, "Counted by the visitor log");
        }
        var milestones = tracker("garden.milestones");
        for (String crop : CROPS) {
            // Both are saved one higher, so that zero means unknown.
            long count = Math.round(milestones.total(crop)) - 1, tier = Math.round(milestones.total(crop + ".tier")) - 1;
            if (count < 0) continue;
            row(GARDEN, crop + (tier < 0 ? "" : " milestone " + tier), crop.toLowerCase(Locale.ROOT).replace(' ', '_'),
                    List.of(number(count) + " harvested"), 0, "Crop Milestones");
        }
    }

    private void collections() {
        var book = TierBook.decode(tracker("everyday.collections").label("tiers").orElse(""));
        if (book.all().isEmpty()) return;
        var closest = book.closest();
        int known = book.all().size();
        var categories = new TreeMap<String, List<CollectionProgress>>();
        for (var entry : book.all()) {
            String category = book.category(entry.id());
            if (!category.isBlank()) categories.computeIfAbsent(category, ignored -> new ArrayList<>()).add(entry);
        }
        String source = "Collections";
        row(COLLECTIONS, "Maxed " + (known - closest.size()) + "/" + known + " · " + closest.size() + " open",
                "collections", List.of("On the pages you opened"), newest(book.all()), source);
        int groups = Math.min(ROWS, categories.size());
        categories.entrySet().stream().limit(groups).forEach(group -> {
            String name = group.getKey();
            var entries = group.getValue();
            long maxed = entries.stream().filter(e -> !e.unfinished()).count();
            var lore = closest.stream().filter(e -> name.equals(book.category(e.id()))).limit(LINES)
                    .map(e -> e.nextName() + " · " + remaining(e)).toList();
            row(COLLECTIONS, name + " · " + maxed + "/" + entries.size() + " maxed",
                    ProfileIcons.collectionCategory(name), lore, newest(entries), source);
        });
        // Four rows between the top tabs and navigation. Leave room for each category before ranking items.
        closest.stream().limit(36 - 1 - groups).forEach(e -> {
            var lore = new ArrayList<String>();
            lore.add(remaining(e) + " to tier " + (e.tier() + 1));
            lore.add((e.exact() ? "" : "~") + number(Math.round(e.have())) + "/" + number(e.goal()));
            if (!e.reward().isBlank()) lore.add(e.reward());
            String icon = e.id().startsWith("@") ? "combat" : ProfileIcons.of(e.id(), "collections");
            row(COLLECTIONS, e.name() + " · Tier " + e.tier(), icon, lore, Math.max(0, e.readAt()), source);
        });
    }

    private static long newest(Collection<CollectionProgress> entries) {
        return Math.max(0, entries.stream().mapToLong(CollectionProgress::readAt).max().orElse(0));
    }

    private static String remaining(CollectionProgress entry) {
        return (entry.exact() ? "" : "~") + number(Math.round(entry.left())) + " left";
    }

    private void minions() {
        record Minion(String name, int tiers, int listed) {
            int highest() { return 32 - Integer.numberOfLeadingZeros(tiers); }
            boolean done() { return tiers == listed; }
        }
        var tracker = tracker("items.minion_helper");
        var minions = new ArrayList<Minion>();
        for (String slug : tracker.label("crafted").orElse("").split(",")) {
            String[] f = tracker.label("crafted." + slug).orElse("").split("\t", -1);
            if (f.length == 3) minions.add(new Minion(f[0], Integer.parseInt(f[1]), Integer.parseInt(f[2])));
        }
        if (minions.isEmpty()) return;
        int crafts = minions.stream().mapToInt(m -> Integer.bitCount(m.tiers)).sum();
        var done = minions.stream().filter(Minion::done).toList();
        String source = "Crafted Minions";
        row(MINIONS, "Unique crafts " + number(crafts), "minions", List.of("On the pages you opened"), 0, source);
        row(MINIONS, "All tiers crafted " + done.size() + "/" + minions.size(), "overview",
                done.stream().limit(LINES).map(Minion::name).toList(), 0, source);
        minions.stream().filter(m -> !m.done()).sorted(Comparator.comparingInt(Minion::highest).reversed().thenComparing(Minion::name))
                .limit(ROWS).forEach(m -> {
                    var missing = new ArrayList<String>();
                    for (int tier = 1; tier <= 12; tier++) {
                        int bit = 1 << (tier - 1);
                        if ((m.listed & bit) != 0 && (m.tiers & bit) == 0) missing.add(Integer.toString(tier));
                    }
                    row(MINIONS, m.name + (m.highest() == 0 ? "" : " " + m.highest()), "minions",
                            List.of("Not crafted: tier " + String.join(", ", missing)), 0, source);
                });
    }
}
