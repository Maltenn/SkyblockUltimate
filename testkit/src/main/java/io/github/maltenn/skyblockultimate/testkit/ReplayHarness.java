package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.core.FeatureToggles;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs modules against recorded facts without Minecraft, wired the same way as in the game:
 * kernel, chat dispatcher as the {@link ChatPatterns} service, and the game session. The calling
 * thread acts as the client thread.
 *
 * <p>Feature errors are collected in {@link #errors()} instead of shown to a player, so a test can
 * assert that a replay ran clean.
 */
public final class ReplayHarness {
    private final List<String> errors = new ArrayList<>();
    private final Kernel kernel;
    private final ChatDispatcher chat;
    private final GameSession session;
    private long tick;

    public ReplayHarness(ModuleDescriptor... modules) {
        this(FeatureToggles.defaults(), modules);
    }

    public ReplayHarness(FeatureToggles toggles, ModuleDescriptor... modules) {
        kernel = new Kernel(List.of(modules), toggles, this::recordError);
        chat = new ChatDispatcher(kernel.clientThread(), kernel.features());
        kernel.services().register(ChatPatterns.class, chat);
        session = new GameSession(kernel, chat);
        kernel.features().refresh();
    }

    private void recordError(Id owner, String during, Throwable error) {
        errors.add(owner + " during " + during + ": " + error);
    }

    /**
     * Plays the recording in order. Before each fact, the kernel ticks until the fact's tick, so
     * scheduled tasks run at the same moments as they did in the game.
     */
    public ReplayHarness play(Recording recording) {
        for (TimedFact timed : recording.facts()) {
            advanceTo(timed.tick());
            session.accept(timed.fact());
        }
        return this;
    }

    /** Applies one fact now, without advancing time. */
    public ReplayHarness accept(Fact fact) {
        session.accept(fact);
        return this;
    }

    /** Advances time by {@code ticks} client ticks. */
    public ReplayHarness ticks(int ticks) {
        advanceTo(tick + ticks);
        return this;
    }

    private void advanceTo(long target) {
        while (tick < target) {
            tick++;
            kernel.tick();
        }
    }

    public Kernel kernel() {
        return kernel;
    }

    public GameSession session() {
        return session;
    }

    public ChatDispatcher chat() {
        return chat;
    }

    /** Errors reported by features and handlers during the replay. */
    public List<String> errors() {
        return List.copyOf(errors);
    }
}
