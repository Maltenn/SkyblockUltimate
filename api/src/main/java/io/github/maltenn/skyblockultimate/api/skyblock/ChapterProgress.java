package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * How far a profile is with Hypixel's island chapters and the quests of its Quest Log ({@link SkyblockValues#CHAPTERS}).
 * Ids are ours and never change, also not when the game renames a task. A task's id is unique on its island.
 */
@Experimental
public record ChapterProgress(List<Island> islands, List<Quest> quests) {
    public ChapterProgress {
        islands = List.copyOf(islands);
        quests = List.copyOf(quests);
    }

    /** {@link #UNKNOWN}: no menu has said it yet, or only how many of a chapter are done and not which. */
    @Experimental
    public enum State { DONE, OPEN, UNKNOWN }

    /** How we know that something is done. */
    @Experimental
    public enum Proof {
        /** It happened just now: a line in chat, a talk, a new area. */
        LIVE,
        /** A menu or an item the player holds shows it, whenever that was. */
        FOUND,
        /** Only the player says so. */
        HAND
    }

    /** @param proof only for {@link State#DONE} */
    @Experimental
    public record Task(String id, String name, State state, Optional<Proof> proof) {
        public Task {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(state, "state");
            Objects.requireNonNull(proof, "proof");
        }
    }

    /** @param number from 1 */
    @Experimental
    public record Chapter(int number, List<Task> tasks) {
        public Chapter {
            tasks = List.copyOf(tasks);
        }
    }

    @Experimental
    public record Island(String id, String name, List<Chapter> chapters) {
        public Island {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
            chapters = List.copyOf(chapters);
        }
    }

    /** One of the Quest Log. @param proof only for {@link State#DONE} */
    @Experimental
    public record Quest(String id, String name, State state, Optional<Proof> proof) {
        public Quest {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(state, "state");
            Objects.requireNonNull(proof, "proof");
        }
    }
}
