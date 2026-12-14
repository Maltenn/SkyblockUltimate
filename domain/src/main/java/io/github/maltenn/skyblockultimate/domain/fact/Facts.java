package io.github.maltenn.skyblockultimate.domain.fact;

import java.util.List;
import java.util.Objects;

/**
 * The fact types. Kept in one file because each is a one-line record; the codec names in
 * {@link FactCodec} are their stable recording format, so renaming a record here is free but
 * renaming a codec name breaks old recordings.
 */
public final class Facts {
    private Facts() {
    }

    /** Joined ({@code connected}) or left a server. */
    public record Connection(boolean connected) implements Fact {
    }

    /** The Hypixel Mod API greeted us: we are on Hypixel. {@code environment} is PRODUCTION, BETA or TEST. */
    public record HypixelHello(String environment) implements Fact {
        public HypixelHello {
            Objects.requireNonNull(environment, "environment");
        }
    }

    /**
     * The Hypixel Mod API location event. On SkyBlock, {@code serverType} is {@code SKYBLOCK} and
     * {@code mode} is the island id (for example {@code hub}, {@code garden}). Missing values are
     * null.
     */
    public record Location(String serverName, String serverType, String lobbyName, String mode, String map)
            implements Fact {
        public Location {
            Objects.requireNonNull(serverName, "serverName");
        }
    }

    /** A chat line, or an action bar message when {@code actionBar} is true. */
    public record Chat(GameText text, boolean actionBar) implements Fact {
        public Chat {
            Objects.requireNonNull(text, "text");
        }
    }

    /** The whole sidebar after it changed: title and lines from top to bottom. Empty when hidden. */
    public record Scoreboard(GameText title, List<GameText> lines) implements Fact {
        public Scoreboard {
            Objects.requireNonNull(title, "title");
            lines = List.copyOf(lines);
        }
    }

    /** The whole tab list after it changed, entries in display order. */
    public record TabList(GameText header, GameText footer, List<GameText> entries) implements Fact {
        public TabList {
            Objects.requireNonNull(header, "header");
            Objects.requireNonNull(footer, "footer");
            entries = List.copyOf(entries);
        }
    }

    /** A container menu opened. {@code containerSlots} excludes the player's own inventory. */
    public record MenuOpened(int containerId, GameText title, int containerSlots) implements Fact {
        public MenuOpened {
            Objects.requireNonNull(title, "title");
        }
    }

    /** The non-empty slots of the open menu's container part after they changed. */
    public record MenuContents(int containerId, List<SlotItem> items) implements Fact {
        public MenuContents {
            items = List.copyOf(items);
        }
    }

    /** The open menu closed. */
    public record MenuClosed(int containerId) implements Fact {
    }
}
