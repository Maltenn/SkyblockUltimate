package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/**
 * The SkyBlock XP tasks the player has looked at in SkyBlock Leveling, by the name the menu shows. The page
 * "Ways to Level Up" alone gives the XP of nearly every task; a category page adds the steps. A task or step
 * that is missing here was not seen, which says nothing about whether it is done.
 */
@Experimental
public record XpTasks(Map<String, Task> tasks) {
    public static final XpTasks EMPTY = new XpTasks(Map.of());

    public XpTasks {
        tasks = Collections.unmodifiableMap(new LinkedHashMap<>(tasks));
    }

    public Optional<Task> task(String name) {
        return Optional.ofNullable(tasks.get(name));
    }

    /** Whether a step such as {@code Slay Superior Dragon} of {@code Slay Dragons} is done; empty when not seen. */
    public Optional<Boolean> done(String task, String step) {
        return task(task).map(t -> t.steps().get(step)).map(Step::done);
    }

    /** What the newer reading says, and the older one for what it leaves out. */
    public XpTasks merge(XpTasks newer) {
        if (newer.tasks.isEmpty()) return this;
        var all = new LinkedHashMap<>(tasks);
        newer.tasks.forEach((name, task) -> all.merge(name, task, Task::merge));
        return new XpTasks(all);
    }

    /**
     * One task.
     *
     * @param xp SkyBlock XP earned; empty when the player hides the progress bars
     * @param max SkyBlock XP it can give; empty for tasks without an end
     * @param steps its steps by name, as far as they were shown
     * @param stepCount how many steps the menu says there are; its lore lists 14 at most
     */
    @Experimental
    public record Task(OptionalLong xp, OptionalLong max, Map<String, Step> steps, OptionalInt stepCount) {
        public Task {
            steps = Collections.unmodifiableMap(new LinkedHashMap<>(steps));
        }

        public boolean complete() {
            return xp.isPresent() && max.isPresent() && xp.getAsLong() >= max.getAsLong();
        }

        Task merge(Task newer) {
            var all = new LinkedHashMap<>(steps);
            // A step's own page has no count, so it must not take away the one the overview showed.
            newer.steps.forEach((name, step) -> all.merge(name, step,
                    (old, now) -> now.total().isEmpty() && now.done() == old.done() ? old : now));
            boolean read = newer.xp.isPresent();
            return new Task(read ? newer.xp : xp, read ? newer.max : max, all,
                    newer.stepCount.isPresent() ? newer.stepCount : stepCount);
        }
    }

    /** One step. {@code count} of {@code total} are done, for example the tiers beaten of one slayer boss. */
    @Experimental
    public record Step(boolean done, OptionalInt count, OptionalInt total) {
    }
}
