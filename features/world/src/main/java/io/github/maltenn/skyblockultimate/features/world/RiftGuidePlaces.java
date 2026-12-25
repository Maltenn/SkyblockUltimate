package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.features.world.AreaPlaces.Kind;
import io.github.maltenn.skyblockultimate.features.world.AreaPlaces.Place;
import io.github.maltenn.skyblockultimate.features.world.AreaReach.Reach;
import io.github.maltenn.skyblockultimate.features.world.AreaSearch.Goal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Where the open objectives of the Guide page on the screen are: a small list beside the menu, and a click starts the
 * line of the area guide. Only an objective that says to do something at exactly one known place has one.
 */
final class RiftGuidePlaces {
    static final String ISLAND = "the_rift";
    private static final int ROWS = 5;
    private static final Setting<Boolean> AREAS = Setting.toggle("world.areas.enabled", true);
    private static final Setting<Boolean> LINE = Setting.toggle("world.guide_line.enabled", true);

    private record Stop(Goal goal, Reach to) {}

    private final FeatureContext context;
    private final Settings settings;
    private final Values values;
    private final List<Goal> asked = new ArrayList<>();
    private final Map<Element, Goal> parts = new IdentityHashMap<>();
    private List<Stop> stops;
    private String leading = "";

    RiftGuidePlaces(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents -> panel(),
                element -> Optional.ofNullable(parts.get(element)).map(goal -> PanelPart.local(() -> lead(goal)))));
    }

    void clear() {
        asked.clear();
        stops = null;
        leading = "";
    }

    /** An unfinished objective of the page that is being read. */
    void open(String name, List<String> lore) {
        find(name, lore).filter(goal -> !asked.contains(goal)).ifPresent(asked::add);
        stops = null;
    }

    private Element panel() {
        parts.clear();
        if (asked.isEmpty() || !settings.get(RiftGuide.PLACES) || !settings.get(AREAS) || !settings.get(LINE)
                || values.get(SkyblockValues.ALPHA).orElse(false)) return Element.EMPTY;
        if (stops == null) measure();
        var rows = new ArrayList<Element>();
        for (Stop stop : stops.subList(0, Math.min(ROWS, stops.size()))) {
            boolean now = stop.goal.name().equals(leading);
            Element row = Ui.row(stop.goal.name(), now ? "On the way" : AreaReach.metres(stop.to), now ? Tone.SUCCESS : Tone.NEUTRAL);
            parts.put(row, stop.goal);
            rows.add(row);
        }
        if (rows.isEmpty()) return Element.EMPTY;
        rows.add(Ui.hint("Click for the way"));
        return Ui.card(Ui.header("Still to do"), rows);
    }

    /** Once a page: nobody walks while a menu is open. */
    private void measure() {
        stops = List.of();
        Vec3 feet = context.service(PlayerPosition.class).feet().orElse(null);
        if (feet == null) return;
        var search = new AreaSearch(AreaAtlas.decode(settings.get(AreaGuide.LEARNED)), true);
        var reach = new AreaReach(context.service(WalkedPaths.class));
        String here = values.get(SkyblockValues.AREA).orElse("");
        var found = new ArrayList<Stop>();
        for (Goal goal : asked) {
            if (goal.is(here)) continue;
            // The player's own points win, as everywhere.
            Goal real = search.on(ISLAND).stream().filter(g -> g.name().equals(goal.name()) && (g.own() ? goal.kind().area()
                    : g.kind() == goal.kind())).findFirst().orElse(null);
            if (real != null) found.add(new Stop(real, reach.best(feet, search.points(real), 2)));
        }
        found.sort(Comparator.comparingDouble(stop -> stop.to.cost()));
        stops = List.copyOf(found);
    }

    private void lead(Goal goal) {
        leading = goal.name();
        context.service(Triggers.class).fire(AreaGuide.LEAD, Map.of("kind", goal.kind().name(), "name", goal.name(),
                "own", goal.own(), "source", "rift_guide"));
        context.service(MenuPanels.class).refresh();
    }

    /** The one place an objective is about, by its name, else by its description. Several, or none it is sent to: empty. */
    static Optional<Goal> find(String name, List<String> lore) {
        var places = named(name);
        if (places.isEmpty()) places = named(String.join(" ", lore));
        return places.size() == 1 ? Optional.of(places.iterator().next()) : Optional.empty();
    }

    private static Set<Goal> named(String text) {
        String plain = plain(text);
        var found = new HashSet<Goal>();
        var go = RiftGuidePatterns.GO.compiled().matcher(plain);
        while (go.find()) {
            Place best = null;
            boolean shared = false;
            for (Place place : AreaPlaces.on(ISLAND)) {
                String name = plain(place.name());
                // "Visit the Prince" and "The Prince" are one, "Find deer" and "Deer" are not.
                if (!starts(plain, go.end(), name) && !(name.startsWith("The ") && starts(plain, go.end(), name.substring(4)))) continue;
                if (best != null && name.length() < plain(best.name()).length()) continue;
                shared = best != null && name.length() == plain(best.name()).length();
                best = place;
            }
            // Two of one name, or one person at several places: not clear which.
            if (best == null || shared || best.kind() == Kind.NPC && best.points().size() > 1) continue;
            found.add(new Goal(ISLAND, best.kind(), best.name(), false));
        }
        return found;
    }

    private static boolean starts(String text, int from, String name) {
        int end = from + name.length();
        return text.startsWith(name, from) && (end == text.length() || !Character.isLetterOrDigit(text.charAt(end))
                && !(text.charAt(end) == '\'' || text.charAt(end) == '-'));
    }

    private static String plain(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replace('’', '\'')
                .replaceAll("\\s+", " ");
    }
}
