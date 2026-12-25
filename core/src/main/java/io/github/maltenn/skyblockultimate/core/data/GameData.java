package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.core.item.MenuLayout;
import io.github.maltenn.skyblockultimate.core.pack.FeaturedPack;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One loaded, validated copy of the data repository. Immutable, so a background job can build it
 * and the client thread can swap it in.
 *
 * @param sequence the data release it came from; 0 for data bundled in the jar
 * @param origin where it was loaded from, for the debug report
 * @param menus confirmed SkyBlock menu layouts (buttons or storage, filler slots), for the menu
 *     look of design-language.md section 9.5; empty until the data repository carries the
 *     {@code menus} data set
 * @param ways corrections to the ways that come with the mod
 * @param packs setups people have shared with us, for the Featured page
 * @param problems data sets that could not be read from this copy and were kept from the
 *     previous one, with the reason
 */
public record GameData(long sequence, Origin origin, List<IslandInfo> islands,
        List<PatternOverrideEntry> patternOverrides, List<KillSwitchEntry> killSwitch, List<Notice> notices,
        List<MenuLayout> menus, List<ModRelease> releases, List<WayFix> ways, List<FeaturedPack> packs,
        Map<String, String> problems) {
    public enum Origin {
        EMPTY,
        BUNDLED,
        CACHE,
        DOWNLOAD
    }

    public static final GameData EMPTY =
            new GameData(-1, Origin.EMPTY, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

    public GameData(long sequence, Origin origin, List<IslandInfo> islands,
            List<PatternOverrideEntry> patternOverrides, List<KillSwitchEntry> killSwitch, List<Notice> notices,
            List<MenuLayout> menus, Map<String, String> problems) {
        this(sequence, origin, islands, patternOverrides, killSwitch, notices, menus, List.of(), problems);
    }

    public GameData(long sequence, Origin origin, List<IslandInfo> islands,
            List<PatternOverrideEntry> patternOverrides, List<KillSwitchEntry> killSwitch, List<Notice> notices,
            List<MenuLayout> menus, List<ModRelease> releases, Map<String, String> problems) {
        this(sequence, origin, islands, patternOverrides, killSwitch, notices, menus, releases, List.of(), List.of(), problems);
    }

    public GameData {
        islands = List.copyOf(islands);
        patternOverrides = List.copyOf(patternOverrides);
        killSwitch = List.copyOf(killSwitch);
        notices = List.copyOf(notices);
        menus = List.copyOf(menus);
        releases = List.copyOf(releases);
        ways = List.copyOf(ways);
        packs = List.copyOf(packs);
        problems = Map.copyOf(problems);
    }

    /** The island a Mod API mode string belongs to. */
    public Optional<IslandInfo> islandByMode(String mode) {
        return islands.stream().filter(i -> i.modes().contains(mode)).findFirst();
    }

    /** Applies version ranges and expiry dates: what this data means for this mod version today. */
    public RemoteDirectives directivesFor(ModVersion version, LocalDate today) {
        List<KillSwitchEntry> features = new ArrayList<>();
        List<KillSwitchEntry> patterns = new ArrayList<>();
        for (KillSwitchEntry entry : killSwitch) {
            if (entry.versions().contains(version)) {
                (entry.kind() == KillSwitchEntry.Kind.FEATURE ? features : patterns).add(entry);
            }
        }
        Map<Id, PatternOverride> overrides = new HashMap<>();
        for (PatternOverrideEntry entry : patternOverrides) {
            if (entry.versions().contains(version)) {
                overrides.put(entry.key(), entry.override());
            }
        }
        List<Notice> shown = notices.stream()
                .filter(n -> n.versions().contains(version))
                .filter(n -> n.expires().map(e -> !today.isAfter(e)).orElse(true))
                .toList();
        return new RemoteDirectives(features, patterns, overrides, shown,
                ways.stream().filter(w -> w.versions().contains(version)).toList());
    }
}
