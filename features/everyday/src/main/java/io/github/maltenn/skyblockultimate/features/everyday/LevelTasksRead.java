package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.api.skyblock.LevelTasksPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The SkyBlock XP still open, as Hypixel's own task list counts it.
 *
 * @param tasks unfinished tasks, the most XP first
 * @param have XP of the categories on this page
 * @param need XP they can give
 */
record LevelTasksRead(List<Task> tasks, long have, long need) {
    record Task(String name, long have, long need) {
        long left() {
            return need - have;
        }
    }

    static LevelTasksRead read(Menu menu) {
        var tasks = new ArrayList<Task>();
        long have = 0;
        long need = 0;
        for (MenuItem item : menu.items()) {
            String name = null;
            var open = new ArrayList<Task>();
            for (String line : item.lore()) {
                var task = TASK.compiled().matcher(line.strip());
                if (task.matches()) {
                    name = task.group("task");
                    continue;
                }
                var count = COUNT.compiled().matcher(line);
                if (name != null && count.matches()) {
                    long done = number(count.group("have"));
                    long all = number(count.group("need"));
                    if (name.isEmpty()) { // the category's own line comes last
                        have += done;
                        need += all;
                        tasks.addAll(open);
                    } else if (done < all) open.add(new Task(name, done, all));
                }
                name = CATEGORY.compiled().matcher(line.strip()).matches() ? "" : null;
            }
        }
        tasks.sort(Comparator.comparingLong(Task::left).reversed().thenComparing(Task::name));
        return new LevelTasksRead(List.copyOf(tasks), have, need);
    }

    record Food(String id, Task task, long gain) {
        long count() {
            return Math.ceilDiv(task.left(), gain);
        }
    }

    static List<Food> foods(Menu menu) {
        var foods = new ArrayList<Food>();
        for (MenuItem item : menu.items()) {
            if (item.skyblockId().isEmpty()) continue;
            long gain = 0;
            for (String line : item.lore()) {
                if (gain == 0) {
                    var match = GAIN.compiled().matcher(line.strip());
                    if (match.matches()) gain = number(match.group("gain"));
                } else {
                    var xp = COUNT.compiled().matcher(line);
                    if (!xp.matches()) continue;
                    var task = new Task(item.name(), number(xp.group("have")), number(xp.group("need")));
                    foods.add(new Food(item.skyblockId().orElseThrow(), task, gain));
                    break;
                }
            }
        }
        return foods;
    }

    static LevelTasksRead fromFoods(List<Food> foods) {
        var tasks = foods.stream().map(Food::task).filter(task -> task.left() > 0)
                .sorted(Comparator.comparingLong(Task::left).reversed().thenComparing(Task::name)).toList();
        return new LevelTasksRead(tasks, 0, tasks.stream().mapToLong(Task::left).sum());
    }

    private static long number(String text) {
        return Long.parseLong(text.replace(",", ""));
    }
}
