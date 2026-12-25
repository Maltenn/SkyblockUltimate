package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.features.world.GuideCatalog.Goal;
import io.github.maltenn.skyblockultimate.features.world.GuideCatalog.Guide;
import io.github.maltenn.skyblockultimate.features.world.GuideCatalog.Step;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Which guide is followed and how far each one is. Kept by step id, so a guide can get new steps. A saved text that names
 * nothing we know counts as not begun.
 */
final class GuideProgress {
    private static final String DONE = "done!";
    private final List<Guide> guides;
    private final Function<String, String> read;
    private final BiConsumer<String, String> write;

    /**
     * @param read a saved text, empty for none
     * @param write saves one, empty to drop it
     */
    GuideProgress(List<Guide> guides, Function<String, String> read, BiConsumer<String, String> write) {
        this.guides = guides;
        this.read = read;
        this.write = write;
    }

    Guide following() {
        String id = read.apply("on");
        return guides.stream().filter(guide -> guide.id().equals(id)).findFirst().orElse(null);
    }

    /** The step to do now, or null without a guide. */
    Step step() {
        var guide = following();
        return guide == null ? null : guide.steps().get(Math.min(reached(guide), guide.steps().size() - 1));
    }

    /** How many steps are done. */
    int reached(Guide guide) {
        String at = read.apply("at." + guide.id());
        return at.equals(DONE) ? guide.steps().size() : Math.max(0, guide.index(at));
    }

    boolean begun(Guide guide) { return reached(guide) > 0; }
    boolean done(Guide guide) { return reached(guide) == guide.steps().size(); }

    /** Goes on where it was left, and begins again once it was finished. */
    void follow(Guide guide) {
        write.accept("on", guide.id());
        if (done(guide)) at(guide, 0);
        else fresh();
    }

    /** To a step the player picked. It stays there although its goal may be reached already. */
    void pick(Guide guide, int step) {
        write.accept("on", guide.id());
        at(guide, step);
        write.accept("held", guide.steps().get(step).id());
    }

    void stop() {
        write.accept("on", "");
        fresh();
    }

    /** @return the guide when that was its last step, else null */
    Guide next() {
        var guide = following();
        if (guide == null) return null;
        int next = reached(guide) + 1;
        if (next < guide.steps().size()) {
            at(guide, next);
            return null;
        }
        write.accept("at." + guide.id(), DONE);
        stop();
        return guide;
    }

    /** @return false at the first step */
    boolean back() {
        var guide = following();
        if (guide == null || reached(guide) == 0) return false;
        pick(guide, reached(guide) - 1);
        return true;
    }

    /** Ticks off the steps whose goal is reached. @return the guide when it is finished by that */
    Guide settle(Predicate<Goal> reached) {
        for (Step step = step(); step != null && !held(step) && reached.test(step.done()); step = step()) {
            var finished = next();
            if (finished != null) return finished;
        }
        return null;
    }

    private boolean held(Step step) { return read.apply("held").equals(step.id()); }

    /** Whether the player was at the place of this step: the way there is not shown twice. */
    boolean visited() {
        var step = step();
        return step != null && read.apply("there").equals(step.id());
    }

    void visit() {
        var step = step();
        if (step != null) write.accept("there", step.id());
    }

    private void at(Guide guide, int step) {
        write.accept("at." + guide.id(), guide.steps().get(step).id());
        fresh();
    }

    private void fresh() {
        write.accept("held", "");
        write.accept("there", "");
    }
}
