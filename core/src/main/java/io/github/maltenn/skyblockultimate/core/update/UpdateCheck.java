package io.github.maltenn.skyblockultimate.core.update;

import io.github.maltenn.skyblockultimate.core.data.ModRelease;
import io.github.maltenn.skyblockultimate.core.data.ModRelease.Channel;
import java.util.List;
import java.util.Optional;

/** Selects the newest allowed release, preferring compatibility over a higher version number. */
public final class UpdateCheck {
    /** State exposed to the status command and customization values. */
    public enum State { AVAILABLE, OTHER_MINECRAFT, UP_TO_DATE, AHEAD, NO_INFO }

    /** Count and cumulative importance cover newer compatible releases only. */
    public record Result(State state, Optional<ModRelease> latest, boolean important, int count) {
        static Result empty(State state) {
            return new Result(state, Optional.empty(), false, 0);
        }
    }

    private UpdateCheck() {
    }

    public static Channel channelFor(String setting, SemVer running) {
        return switch (setting) {
            case "stable" -> Channel.STABLE;
            case "beta" -> Channel.BETA;
            default -> running.isPrerelease() ? Channel.BETA : Channel.STABLE;
        };
    }

    public static Result evaluate(List<ModRelease> releases, SemVer running, String minecraft, Channel wanted) {
        if (releases.isEmpty()) {
            return Result.empty(State.NO_INFO);
        }
        ModRelease highest = null;
        ModRelease compatible = null;
        boolean important = false;
        int count = 0;
        for (ModRelease release : releases) {
            if (wanted == Channel.STABLE && release.channel() == Channel.BETA) {
                continue;
            }
            if (highest == null || release.version().compareTo(highest.version()) > 0) {
                highest = release;
            }
            if (release.version().compareTo(running) > 0 && release.minecraft().contains(minecraft)) {
                count++;
                important |= release.important();
                if (compatible == null || release.version().compareTo(compatible.version()) > 0) {
                    compatible = release;
                }
            }
        }
        if (compatible != null) {
            return new Result(State.AVAILABLE, Optional.of(compatible), important, count);
        }
        if (highest == null) {
            return Result.empty(State.UP_TO_DATE);
        }
        int order = highest.version().compareTo(running);
        if (order > 0) {
            return new Result(State.OTHER_MINECRAFT, Optional.of(highest), highest.important(), 0);
        }
        // A final build superseding its own betas is current, even before its listing arrives.
        boolean ahead = order < 0 && (running.isPrerelease() || running.compareCore(highest.version()) > 0);
        return Result.empty(ahead ? State.AHEAD : State.UP_TO_DATE);
    }
}
