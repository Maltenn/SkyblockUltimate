package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;
import java.util.function.*;

/**
 * Egg places left per island on the Fast Travel menu. Hoppity's Collection says how many the server counts, which
 * includes the ones from before this mod. What was visited since then comes on top.
 */
final class EggWarps {
    static final int PLACES = 15;
    private static final String LABEL = "unique1";
    /** The entries of the Fast Travel menu, live 2026-12-14. Other warps to the same island get no mark. */
    private static final Map<String, String> WARPS = Map.ofEntries(Map.entry("hub", "hub"),
            Map.entry("dungeon_hub", "dungeon_hub"), Map.entry("barn", "farming_islands"), Map.entry("park", "the_park"),
            Map.entry("moonglade", "galatea"), Map.entry("torrhus", "torrhus_canyon"), Map.entry("golem", "gold_mine"),
            Map.entry("deep", "deep_caverns"), Map.entry("dwarves", "dwarven_mines"),
            Map.entry("crystals", "crystal_hollows"), Map.entry("spider", "spiders_den"), Map.entry("end", "the_end"),
            Map.entry("nether", "crimson_isle"), Map.entry("bayou", "backwater_bayou"), Map.entry("lotus", "lotus_atoll"));
    /** Other names of the same islands on the Fast Travel menu. Which one the collection writes is not known. */
    private static final Map<String, String> NAMES = Map.of("golemforge", "gold_mine", "moonglade_marsh", "galatea",
            "barn", "farming_islands", "skyblock_hub", "hub");

    /** What the collection said, and how many places this mod had seen visited by then. */
    private record Read(int found, int needed, int own) {}

    /** @param sure the server's own number, nothing visited since */
    record Count(int found, int needed, boolean sure, boolean read) {
        int left() { return needed - found; }
    }

    private final Tracker tracker;
    private final BooleanSupplier shown;
    private final Predicate<String> eggs;
    private final ToIntFunction<String> visited;
    private final SlotOverlays overlays;
    private final Map<String, Read> reads = new TreeMap<>();
    private final Map<String, Count> counts = new HashMap<>();

    /**
     * @param shown whether the Hunt is on and the player wants this
     * @param eggs whether an island has eggs
     * @param visited places on an island that this profile was seen to visit
     */
    EggWarps(FeatureContext context, Tracker tracker, BooleanSupplier shown, Predicate<String> eggs, ToIntFunction<String> visited) {
        this.tracker = tracker;
        this.shown = shown;
        this.eggs = eggs;
        this.visited = visited;
        overlays = context.service(SlotOverlays.class);
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::read));
        context.own(overlays.addMenuSlots(context.featureId(), this::mark));
        context.own(context.service(MenuPanels.class).addHover(context.featureId(), (menu, item, shift) -> hover(menu, item)));
    }

    /** Another profile, or another number of visited places. */
    void changed() {
        counts.clear();
        overlays.refreshMarks();
    }

    void load() {
        reads.clear();
        for (String entry : tracker.label(LABEL).orElse("").split(",")) {
            String[] f = entry.split(":");
            try {
                if (f.length != 4) continue;
                var read = new Read(Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]));
                if (read.found >= 0 && read.needed > 0 && read.own >= 0) reads.put(f[0], read);
            } catch (NumberFormatException damaged) {
                // The next look at the collection repairs it.
            }
        }
        changed();
    }

    Optional<Count> count(String island) {
        return Optional.ofNullable(counts.computeIfAbsent(island, this::work));
    }

    private Count work(String island) {
        int own = visited.applyAsInt(island);
        Read read = reads.get(island);
        if (read == null) return own == 0 ? null : new Count(Math.min(own, PLACES), PLACES, false, false);
        int since = Math.max(0, own - read.own);
        // A place visited since then may be one the server knew already. Only a real count finishes an island.
        int found = Math.max(read.found, own) >= read.needed ? read.needed : Math.min(read.needed - 1, Math.max(own, read.found + since));
        return new Count(found, read.needed, since == 0 || found == read.needed, true);
    }

    private void read(Menu menu) {
        if (!HoppityEggPatterns.COLLECTION_TITLE.compiled().matcher(menu.title()).matches()) return;
        boolean changed = false;
        for (MenuItem item : menu.items()) {
            List<String> lore = item.lore();
            for (int i = 0; i < lore.size(); i++) {
                boolean met = HoppityEggPatterns.REQUIREMENT_MET.compiled().matcher(lore.get(i)).matches();
                var open = HoppityEggPatterns.REQUIREMENT.compiled().matcher(lore.get(i));
                if (!met && !open.matches()) continue;
                // What it asks for follows, wrapped over lines up to an empty one.
                var text = new StringJoiner(" ");
                while (i + 1 < lore.size() && !lore.get(i + 1).isBlank()) text.add(lore.get(++i).strip());
                var place = HoppityEggPatterns.EGG_LOCATIONS.compiled().matcher(text.toString());
                if (!place.matches()) continue;
                String island = island(place.group("island"));
                int needed = Integer.parseInt(place.group("needed"));
                if (island.isEmpty() || needed <= 0) continue;
                int found = met ? needed
                        : Math.min(needed, Integer.parseInt(open.group("found").replace(",", "")));
                var read = new Read(found, needed, visited.applyAsInt(island));
                changed |= !read.equals(reads.put(island, read));
            }
        }
        if (!changed) return;
        var text = new StringJoiner(",");
        reads.forEach((island, r) -> text.add(island + ":" + r.found + ":" + r.needed + ":" + r.own));
        tracker.setLabel(LABEL, text.toString());
        changed();
    }

    /** "Deep Caverns" and "The Park" to our ids, empty for an island without a warp here. */
    private static String island(String name) {
        String plain = plain(name.toLowerCase(Locale.ROOT).replace("'", "").replace(' ', '_'));
        return WARPS.values().stream().filter(id -> plain(id).equals(plain)).findFirst()
                .orElse(NAMES.getOrDefault(plain, ""));
    }

    private static String plain(String id) { return id.startsWith("the_") ? id.substring(4) : id; }

    private Optional<String> island(Menu menu, MenuItem item) {
        // "Hub Warps" and its like have more places of one island. One number per island is enough.
        if (!menu.title().equals("Fast Travel")) return Optional.empty();
        for (String line : item.lore()) {
            var command = WarpPatterns.MENU_COMMAND.compiled().matcher(line);
            if (command.matches())
                return Optional.ofNullable(WARPS.get(command.group("id").toLowerCase(Locale.ROOT))).filter(eggs);
        }
        return Optional.empty();
    }

    private Optional<SlotDecoration> mark(MenuItem item, Menu menu) {
        if (!shown.getAsBoolean()) return Optional.empty();
        return island(menu, item).flatMap(this::count).filter(c -> c.left() > 0)
                .map(c -> SlotDecoration.corner((c.sure() ? "" : "~") + c.left(), 0xFFC857));
    }

    private Element hover(Menu menu, MenuItem item) {
        if (!shown.getAsBoolean()) return Element.EMPTY;
        var island = island(menu, item).orElse(null);
        if (island == null) return Element.EMPTY;
        var count = count(island).orElse(null);
        var rows = new ArrayList<Element>();
        if (count != null) {
            String text = (count.sure() ? "" : "~") + count.found() + "/" + count.needed();
            rows.add(count.left() == 0 ? Ui.row("Egg places", text, Tone.SUCCESS) : Ui.row("Egg places", text));
        }
        if (count == null || !count.read() && count.left() > 0)
            rows.add(Ui.hint("Open Hoppity's Collection for the exact count"));
        return Ui.card(Ui.header("Hoppity"), rows);
    }
}
