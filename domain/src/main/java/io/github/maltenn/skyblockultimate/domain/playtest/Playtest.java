package io.github.maltenn.skyblockultimate.domain.playtest;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Where the player is in the playtest route. A run covers one area or the whole route; it starts
 * at the first step not done yet, so a route can be split over several sessions and people. Steps
 * done are kept between sessions ({@link #done()}).
 */
public final class Playtest {
    private Supplier<PlaytestScript> source;
    /** Null until the player asks for it: the route is half a megabyte that few players ever read. */
    private PlaytestScript script;
    private final Set<String> done = new LinkedHashSet<>();
    private List<PlaytestScript.Step> queue = List.of();
    private String scope = "";
    private int index;
    private boolean running;

    public Playtest(Supplier<PlaytestScript> source, Collection<String> alreadyDone) {
        this.source = source;
        done.addAll(alreadyDone);
    }

    /** The route, read the first time it is asked for. Steps it does not know are then no longer done. */
    public PlaytestScript script() {
        if (script == null) {
            script = source.get();
            source = null;
            Set<String> known = new LinkedHashSet<>();
            script.steps().forEach(s -> known.add(s.id()));
            done.retainAll(known);
        }
        return script;
    }

    /**
     * Starts a run over one area (by id) or, with an empty id, over the whole route, at its first step
     * not done yet (the first step when all are done). Optional steps only join with {@code optional},
     * or when the area has no others. Returns false for an unknown area.
     */
    public boolean start(String areaId, boolean optional) {
        List<PlaytestScript.Step> steps;
        if (areaId == null || areaId.isBlank()) {
            steps = script().route();
            scope = "";
        } else {
            Optional<PlaytestScript.Area> area = script().area(areaId);
            if (area.isEmpty()) {
                return false;
            }
            steps = area.get().steps();
            scope = area.get().id();
        }
        List<PlaytestScript.Step> required = steps.stream().filter(s -> !s.optional()).toList();
        queue = optional || required.isEmpty() ? steps : required;
        index = 0;
        while (index < queue.size() && done.contains(queue.get(index).id())) {
            index++;
        }
        if (index == queue.size()) {
            index = 0;
        }
        running = true;
        return true;
    }

    /** Feature ids the steps of this run switch on, without repeats. */
    public java.util.Set<String> enables() {
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        queue.forEach(step -> out.addAll(step.enable()));
        return out;
    }

    public void stop() {
        running = false;
    }

    public boolean running() {
        return running;
    }

    /** The area id of this run, or empty for the whole route. */
    public String scope() {
        return scope;
    }

    /** The current step; empty when not running or past the last step. */
    public Optional<PlaytestScript.Step> current() {
        return running && index < queue.size() ? Optional.of(queue.get(index)) : Optional.empty();
    }

    /** 1-based position in this run, and the run's length. */
    public int position() {
        return Math.min(index, queue.size()) + 1;
    }

    public int length() {
        return queue.size();
    }

    /** True when the run went past its last step. */
    public boolean finished() {
        return running && index >= queue.size();
    }

    /** Marks the current step done and moves on. Returns the new step, empty at the end. */
    public Optional<PlaytestScript.Step> next() {
        current().ifPresent(s -> done.add(s.id()));
        return advance();
    }

    /** Moves on without marking the current step done. */
    public Optional<PlaytestScript.Step> skip() {
        return advance();
    }

    /** Goes one step back (the step keeps its done mark until the player moves past it again). */
    public Optional<PlaytestScript.Step> back() {
        if (running && index > 0) {
            index--;
        }
        return current();
    }

    private Optional<PlaytestScript.Step> advance() {
        if (running && index < queue.size()) {
            index++;
        }
        return current();
    }

    public boolean isDone(String stepId) {
        script();
        return done.contains(stepId);
    }

    /** Step ids done so far, to save between sessions. */
    public List<String> done() {
        script();
        return new ArrayList<>(done);
    }

    /** Steps done in an area, and its step count. */
    public int doneIn(PlaytestScript.Area area) {
        return (int) area.steps().stream().filter(s -> done.contains(s.id())).count();
    }

    public void reset() {
        done.clear();
        index = 0;
    }
}
