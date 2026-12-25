package io.github.maltenn.skyblockultimate.domain.menu;

import static io.github.maltenn.skyblockultimate.api.skyblock.ProgressPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.BossCollections;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProgressPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.WarpAccess;
import io.github.maltenn.skyblockultimate.api.skyblock.XpTasks;
import io.github.maltenn.skyblockultimate.api.skyblock.XpTasks.Step;
import io.github.maltenn.skyblockultimate.api.skyblock.XpTasks.Task;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.LiveEvidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.regex.Matcher;

/**
 * What a profile did before the mod was there, from the menus that show it. Each page the player opens adds to
 * what is known. A warp takes the values away for a moment, so the readings are kept per profile until the game
 * closes.
 */
public final class ProgressState {
    /** Menu types read here; the recording guide listens to their lore. */
    public static final Set<String> TYPES = Set.of("xp_tasks", "xp_task", "fast_travel", "crafted_minions",
            "collection_category");

    private record Progress(XpTasks tasks, Map<String, Boolean> warps, Map<String, Long> bosses,
                            OptionalLong crafted, OptionalLong limit) {
        static final Progress NONE =
                new Progress(XpTasks.EMPTY, Map.of(), Map.of(), OptionalLong.empty(), OptionalLong.empty());

        Progress merge(Progress newer) {
            return new Progress(tasks.merge(newer.tasks), with(warps, newer.warps), with(bosses, newer.bosses),
                    newer.crafted.isPresent() ? newer.crafted : crafted,
                    newer.limit.isPresent() ? newer.limit : limit);
        }

        private static <T> Map<String, T> with(Map<String, T> old, Map<String, T> newer) {
            var all = new HashMap<>(old);
            all.putAll(newer);
            return all;
        }
    }

    private final PatternCatalog catalog;
    private final PublishedValues values;
    private final Map<String, Progress> profiles = new HashMap<>();
    private String profile;
    private Progress progress = Progress.NONE;
    private Menu last;

    public ProgressState(PatternCatalog catalog, PublishedValues values) {
        this.catalog = Objects.requireNonNull(catalog);
        this.values = Objects.requireNonNull(values);
    }

    public static void register(PatternCatalog catalog) {
        for (TextPattern pattern : ProgressPatterns.RECORDED) {
            catalog.add(pattern, Confidence.VERIFIED, LiveEvidence.SOURCE);
        }
        catalog.observed("SkyHanni SkyblockGuideHighlightFeature.kt", ONCE, BOSS_NONE);
    }

    /** The profile id became known, or unknown while the player is between servers or profiles. */
    public void profile(Optional<String> id) {
        last = null;
        if (id.isEmpty()) {
            profile = null;
            progress = Progress.NONE;
            values.withdrawAll();
            return;
        }
        Progress early = profile == null ? progress : Progress.NONE;
        profile = id.get();
        values.withdrawAll();
        progress = Progress.NONE;
        keep(profiles.getOrDefault(profile, Progress.NONE).merge(early));
    }

    public void leaveSkyblock() {
        profile(Optional.empty());
    }

    public void accept(Menu menu) {
        if (!TYPES.contains(menu.type()) || menu.items().isEmpty() || menu.equals(last)) return;
        last = menu;
        var read = switch (menu.type()) {
            case "xp_tasks", "xp_task" -> tasks(menu);
            case "fast_travel" -> warps(menu);
            case "crafted_minions" -> minions(menu);
            default -> menu.titleDetail().filter("Boss"::equals).isPresent() ? bosses(menu) : Progress.NONE;
        };
        keep(progress.merge(read));
    }

    private void keep(Progress next) {
        if (next.equals(progress)) return;
        progress = next;
        if (profile != null) profiles.put(profile, next);
        if (!next.tasks.tasks().isEmpty()) values.set(SkyblockValues.XP_TASKS, next.tasks);
        if (!next.warps.isEmpty()) values.set(SkyblockValues.WARP_ACCESS, new WarpAccess(next.warps));
        if (!next.bosses.isEmpty()) values.set(SkyblockValues.BOSS_COLLECTIONS, new BossCollections(next.bosses));
        if (next.crafted.isPresent()) values.set(SkyblockValues.CRAFTED_MINIONS, next.crafted.getAsLong());
        if (next.limit.isPresent()) values.set(SkyblockValues.MINION_LIMIT, next.limit.getAsLong());
    }

    private Progress tasks(Menu menu) {
        Map<String, Task> found = new LinkedHashMap<>();
        Map<String, Step> page = new LinkedHashMap<>();
        for (MenuItem item : menu.items()) {
            task(item, found, page);
        }
        if (menu.type().equals("xp_task") && !page.isEmpty()) {
            String owner = owner(menu.titleDetail().orElse(""));
            put(found, owner, new Task(OptionalLong.empty(), OptionalLong.empty(), page, OptionalInt.empty()));
        }
        return new Progress(new XpTasks(found), Map.of(), Map.of(), OptionalLong.empty(), OptionalLong.empty());
    }

    private void task(MenuItem item, Map<String, Task> found, Map<String, Step> page) {
        String name = item.name().strip();
        if (name.isEmpty() || item.lore().isEmpty()) return;
        String head = null;
        boolean own = false;
        OptionalLong xp = OptionalLong.empty();
        OptionalLong max = OptionalLong.empty();
        OptionalInt count = OptionalInt.empty();
        Map<String, Step> steps = new LinkedHashMap<>();
        for (String raw : item.lore()) {
            String line = raw.strip();
            String above = head;
            boolean ownAbove = own;
            head = null;
            own = false;
            Matcher match;
            if ((match = match(HEAD, line)) != null) {
                head = match.group("task");
            } else if (match(TOTAL, line) != null) {
                own = true;
            } else if ((match = match(BAR, line)) != null) {
                var gained = OptionalLong.of(number(match.group("xp")));
                var goal = OptionalLong.of(number(match.group("max")));
                if (ownAbove) {
                    xp = gained;
                    max = goal;
                } else if (above != null) {
                    put(found, above, new Task(gained, goal, Map.of(), OptionalInt.empty()));
                }
            } else if ((match = match(GAINED, line)) != null) {
                xp = OptionalLong.of(number(match.group("xp")));
            } else if ((match = match(COUNT, line)) != null) {
                count = OptionalInt.of(Integer.parseInt(match.group("count")));
            } else if ((match = match(STEP, line)) != null) {
                boolean counted = match.group("total") != null;
                steps.put(match.group("step"), new Step(match.group("mark").equals("✔"),
                        counted ? OptionalInt.of(Integer.parseInt(match.group("count"))) : OptionalInt.empty(),
                        counted ? OptionalInt.of(Integer.parseInt(match.group("total"))) : OptionalInt.empty()));
            } else if (match(DONE, line) != null || match(ONCE, line) != null) {
                page.put(name, new Step(match(DONE, line) != null, OptionalInt.empty(), OptionalInt.empty()));
            }
        }
        if (xp.isPresent() || !steps.isEmpty()) put(found, name, new Task(xp, max, steps, count));
    }

    /** The task a page belongs to. Long titles arrive cut off ({@code Miscellaneous ➜ Abiphone Contac}). */
    private String owner(String title) {
        var known = progress.tasks.tasks().keySet();
        if (known.contains(title)) return title;
        var longer = known.stream().filter(name -> name.startsWith(title)).toList();
        return longer.size() == 1 ? longer.getFirst() : title;
    }

    private static void put(Map<String, Task> found, String name, Task task) {
        var both = new XpTasks(found).merge(new XpTasks(Map.of(name, task)));
        found.put(name, both.tasks().get(name));
    }

    private Progress warps(Menu menu) {
        Map<String, Boolean> warps = new HashMap<>();
        for (MenuItem item : menu.items()) {
            String warp = null;
            Boolean open = null;
            for (String raw : item.lore()) {
                String line = raw.strip();
                Matcher match = match(WARP, line);
                if (match != null) warp = match.group("warp");
                else if (match(WARP_OPEN, line) != null) open = true;
                else if (match(WARP_LOCKED, line) != null) open = false;
            }
            if (warp != null && open != null) warps.put(warp, open);
        }
        return new Progress(XpTasks.EMPTY, warps, Map.of(), OptionalLong.empty(), OptionalLong.empty());
    }

    private Progress minions(Menu menu) {
        OptionalLong crafted = OptionalLong.empty();
        OptionalLong limit = OptionalLong.empty();
        for (MenuItem item : menu.items()) {
            for (String line : item.lore()) {
                Matcher match = match(CRAFTED, line.strip());
                if (match != null) crafted = OptionalLong.of(number(match.group("crafted")));
                match = match(MINION_LIMIT, line.strip());
                if (match != null) limit = OptionalLong.of(number(match.group("limit")));
            }
            if (crafted.isPresent()) break;
        }
        return new Progress(XpTasks.EMPTY, Map.of(), Map.of(), crafted, limit);
    }

    private Progress bosses(Menu menu) {
        Map<String, Long> bosses = new HashMap<>();
        for (MenuItem item : menu.items()) {
            String boss = null;
            for (String raw : item.lore()) {
                String line = raw.strip();
                Matcher match;
                if (boss != null && (match = match(BOSS_BAR, line)) != null) {
                    bosses.put(boss, number(match.group("kills")));
                }
                match = match(BOSS_NEXT, line);
                boss = match == null ? null : match.group("boss");
                if (match(BOSS_NONE, line) != null) bosses.put(item.name().strip(), 0L);
            }
        }
        return new Progress(XpTasks.EMPTY, Map.of(), bosses, OptionalLong.empty(), OptionalLong.empty());
    }

    private Matcher match(TextPattern pattern, String line) {
        Matcher matcher = catalog.compiled(pattern).matcher(line);
        return matcher.matches() ? matcher : null;
    }

    private static long number(String text) {
        return Long.parseLong(text.replace(",", ""));
    }
}
