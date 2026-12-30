package io.github.maltenn.skyblockultimate.domain.fact;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The fact types. Kept in one file because each is a one-line record; the codec names in
 * {@link FactCodec} are their stable recording format, so renaming a record here is free but
 * renaming a codec name breaks old recordings.
 */
public final class Facts {
    /** Official party snapshot, with roles normalized to the API names. */
    public record PartyInfo(boolean inParty, List<Member> members) implements Fact {
        public PartyInfo {
            members = List.copyOf(members);
        }

        public record Member(String uuid, String role, boolean self) {}
    }

    private Facts() {
    }

    /**
     * Passive timing, with monotonic timestamps of arbitrary origin.
     * @param atMillis end of window
     * @param windowMillis duration since previous close
     * @param serverTicks heartbeats excluding consecutive duplicate ids, null without hook
     * @param tickGapMillis longest heartbeat gap ending here, including across windows
     * @param sinceTickMillis age of last heartbeat at close, including an ongoing stall
     * @param firstTickId first heartbeat id for sequence diagnostics only
     * @param lastTickId last heartbeat id for sequence diagnostics only
     * @param gameTime latest world tick counter received this window, null if none
     * @param gameTimeAtMillis arrival of that counter, null if none
     * @param pings up to 40 pong round trips in milliseconds, in arrival order
     * @param listedLatency own tab latency in milliseconds if positive
     * @param clientGapMillis longest interval between client ticks
     * @param defaultClockTicks dimension clock at window close, null before sync or in older recordings
     */
    public record Network(long atMillis, long windowMillis, Integer serverTicks, Long tickGapMillis,
            Long sinceTickMillis, Integer firstTickId, Integer lastTickId, Long gameTime,
            Long gameTimeAtMillis, List<Long> pings, Integer listedLatency, long clientGapMillis, Long defaultClockTicks) implements Fact {
        public Network(long atMillis, long windowMillis, Integer serverTicks, Long tickGapMillis,
                Long sinceTickMillis, Integer firstTickId, Integer lastTickId, Long gameTime,
                Long gameTimeAtMillis, List<Long> pings, Integer listedLatency, long clientGapMillis) {
            this(atMillis, windowMillis, serverTicks, tickGapMillis, sinceTickMillis, firstTickId, lastTickId,
                    gameTime, gameTimeAtMillis, pings, listedLatency, clientGapMillis, null);
        }

        public Network {
            pings = pings == null ? List.of() : List.copyOf(pings);
        }
    }

    /**
     * One server tick, in packet order with chat. Only captured while a feature listens or a recording
     * runs; recordings from before it have none.
     * @param count heartbeats since joining, consecutive duplicate ids excluded
     * @param atMillis arrival, on the clock of {@link Network#atMillis()}
     */
    public record Heartbeat(long count, long atMillis) implements Fact {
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

    public record Title(GameText text, boolean subtitle) implements Fact {
        public Title {
            Objects.requireNonNull(text, "text");
        }
    }

    public record Border(boolean initialize, int warningTime, int warningBlocks) implements Fact {}

    /** A chat line, or an action bar message when {@code actionBar} is true. */
    public record Chat(GameText text, boolean actionBar, List<String> hover) implements Fact {
        public Chat(GameText text, boolean actionBar) {
            this(text, actionBar, List.of());
        }

        public Chat {
            hover = hover == null ? List.of() : List.copyOf(hover);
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

    /**
     * The entities near the player that the vanilla client draws, read every few ticks while a
     * feature needs mobs. {@code self} is the player's own name (for "Spawned by" tags) and
     * {@code x, y, z} where the player stands.
     */
    public record Entities(String self, double x, double y, double z, List<SeenEntity> entities) implements Fact {
        public Entities {
            Objects.requireNonNull(self, "self");
            entities = List.copyOf(entities);
        }
    }

    /**
     * What a named NPC, boss or mob looks like, once per look while a recording runs (issue #95). Quest
     * menus draw it later. Never a real player: {@code LookNotes} drops their bodies, names and skins.
     *
     * @param name the name on its tag, without level, health and icons
     * @param type its vanilla entity type id
     * @param boss whether its tag marks it as a boss
     * @param skin the texture id of a player-shaped body, null for other bodies
     * @param slim whether that skin has slim arms
     * @param head the texture id of the player head it wears, or null
     * @param worn what it wears and holds
     */
    public record EntityLook(String name, String type, boolean boss, String skin, boolean slim, String head,
            List<Worn> worn) implements Fact {
        public EntityLook {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(type, "type");
            worn = worn == null ? List.of() : List.copyOf(worn);
        }

        /** One item: vanilla slot name, SkyBlock id or else vanilla id, and dye colour (rrggbb) or null. */
        public record Worn(String slot, String item, String color) {}
    }

    // ---- Only in live captures (/sbu capture): what the player did and what the mod showed for it. ----
    // Nothing reads these in the game, and a replay passes over them.

    /** The player clicked a slot of the open menu. */
    public record MenuClick(int slot, int button) implements Fact {
    }

    /** The player or one of their keys sent a command. Only its first word, and the place for a warp. */
    public record Command(String text) implements Fact {
        public Command {
            Objects.requireNonNull(text, "text");
        }
    }

    /** Where the player stands and looks. */
    public record Pose(double x, double y, double z, double yaw, double pitch, boolean onGround) implements Fact {
    }

    /**
     * The mod showed something: a card came up, changed its words or went, or an alert spoke.
     *
     * @param kind card, or the kind of alert
     * @param id the card, or the feature that spoke
     * @param text its words, empty for a card that went
     */
    public record Shown(String kind, String id, String text) implements Fact {
        public Shown {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(text, "text");
        }
    }

    /**
     * The line along the ground changed: another guide has it, or it leads elsewhere.
     *
     * @param owner the feature that leads, empty for none
     * @param steps pieces of the line, 0 while no way is drawn
     * @param x the far end, 0 without a line, as are {@code y} and {@code z}
     */
    public record Guide(String owner, int steps, double x, double y, double z) implements Fact {
        public Guide {
            Objects.requireNonNull(owner, "owner");
        }
    }

    /**
     * What the player holds, after it changed: another slot, another item, or new words on it (charges).
     *
     * @param slot hotbar slot, from 0
     * @param item the SkyBlock id, or the vanilla one, empty for an empty hand
     */
    public record Held(int slot, String item, String name, List<String> lore) implements Fact {
        public Held {
            Objects.requireNonNull(item, "item");
            Objects.requireNonNull(name, "name");
            lore = lore == null ? List.of() : List.copyOf(lore);
        }
    }

    /**
     * The player tried to drop an item, or our item protection stopped a click.
     *
     * @param how {@code drop} for the key in the world, {@code use} or {@code frame} for a stopped right click,
     *     {@code close} for a menu kept open, else the kind of click in a menu
     * @param slot the menu slot, -1 in the world
     * @param sent whether it went to the server; false when our protection stopped it
     */
    public record ItemTry(String how, int slot, String item, String name, boolean sent) implements Fact {
        public ItemTry {
            Objects.requireNonNull(how, "how");
            Objects.requireNonNull(item, "item");
            Objects.requireNonNull(name, "name");
        }
    }

    /** The player broke a block, by its vanilla id and corner. */
    public record Broke(String block, int x, int y, int z) implements Fact {
        public Broke {
            Objects.requireNonNull(block, "block");
        }
    }

    /**
     * Particles the server sent within a few blocks of the player in the last half second: how many packets of each kind.
     * Colored dust has its color behind the kind, such as {@code minecraft:dust#ff0000}.
     */
    public record ParticlesNear(Map<String, Integer> kinds) implements Fact {
        public ParticlesNear {
            kinds = Map.copyOf(kinds);
        }
    }

    /** The other players the game has loaded, where they are and what they hold, after something changed. */
    public record People(List<Person> players) implements Fact {
        public People {
            players = List.copyOf(players);
        }

        /** {@code held} is the SkyBlock id or the vanilla one, empty for an empty hand. */
        public record Person(String name, double x, double y, double z, double yaw, String held) {}
    }

    /**
     * The dungeon map in the hotbar after it changed.
     *
     * @param colors its 128 x 128 color bytes, deflated, in Base64; null when only the marks moved
     */
    public record DungeonMap(int id, String colors, List<Mark> marks) implements Fact {
        public DungeonMap {
            marks = List.copyOf(marks);
        }

        /** One head or arrow: map pixels, and sixteenths of a turn. */
        public record Mark(String type, double x, double y, int rotation, String name) {}
    }

    /**
     * One entity of {@link Entities}. {@code kind} is {@code name_tag} (an armor stand that only shows
     * a name), player, mob, dead, head, map frame, button or watched block. Head names are item ids or {@code texture:<hash>}.
     * Keep the hash even for resolved items. Age counts client ticks, null in older recordings.
     * NAME_TAG rows may carry {@code color:<rrggbb>} in texture. Older recordings leave it null.
     * BODY rows carry client health and maxHealth. See {@link SeenEntity#BLOCK} for reuse of health.
     */
    public record SeenEntity(int id, String kind, String name, double x, double y, double z, double width,
            double height, String texture, Long age, Double health, Double maxHealth) {
        public SeenEntity(int id, String kind, String name, double x, double y, double z, double width,
                double height, String texture, Long age) {
            this(id, kind, name, x, y, z, width, height, texture, age, null, null);
        }

        public SeenEntity(int id, String kind, String name, double x, double y, double z, double width, double height) {
            this(id, kind, name, x, y, z, width, height, null);
        }

        public SeenEntity(int id, String kind, String name, double x, double y, double z, double width, double height,
                          Long age) {
            this(id, kind, name, x, y, z, width, height, null, age);
        }

        /** Filled map frame at its integer block position, name is a {@code map:<hex>} picture fingerprint. */
        public static final String MAP_FRAME = "map_frame";
        /** Integer frame block position, name = item id, texture = {@code <rotation>:<facing>}. */
        public static final String ITEM_FRAME = "item_frame";
        /** Item display, name = the watched id it matched, age = ticks of its smooth movement (null for none). */
        public static final String ITEM_DISPLAY = "item_display";
        /** Text lying flat near the player. health and maxHealth are the x and z of the level unit vector
         * the top of the text points along. */
        public static final String ARROW = "arrow";
        /** Floating text display, name = its words. */
        public static final String TEXT = "text";
        /** Name is the SkyBlock item id, texture is "sight" in line of sight and null otherwise.
         * Age counts client ticks. */
        public static final String WORN_ITEM = "worn_item";
        /** Item in plain sight inside a watched see-through block: name is its display name, x, y, z the
         * block's integer corner, texture the block id. */
        public static final String ENCASED_ITEM = "encased_item";
        /** Button near a map frame at its integer block position, name is null. */
        public static final String BUTTON = "button";
        /** Vanilla block id in name, corner for placed blocks or feet for holders.
         * BLOCK rows reuse texture for the id above, age for count and health for the horizontal
         * facing index (0 north, 1 east, 2 south, 3 west).
         * maxHealth carries the powered state (1 or 0); older recordings leave it null. */
        public static final String BLOCK = "block";
        /** Palette and indices for one complete read, encoded by AreaFact. */
        public static final String BLOCK_AREA = "block_area";
        public static final String WORN_BLOCK = "worn_block";
        /** Health carries the way a giant's body faces in degrees; other holders and older recordings leave it null. */
        public static final String CARRIED_BLOCK = "carried_block";
        /** Enderman holding a watched block: its id, feet and size, name the vanilla block id, texture "sight"
         * in line of sight and null otherwise. */
        public static final String CARRIER = "carrier";
        public static final String HEAD = "head";
        /** Follows its HEAD row: same id and place, name is the display name of the worn head item. */
        public static final String HEAD_NAME = "head_name";
        /** Unnamed stand holding a player head in its main hand. As for HEAD, name is a catalogue
         * item id or texture:<hash>, texture is the hash and age counts client ticks. */
        public static final String HELD_HEAD = "held_head";
        public static final String NAME_TAG = "name_tag";
        public static final String PLAYER = "player";
        /**
         * Seat of a visible rider. id is the seat's entity id, name its type id, x, y, z its position,
         * width and height its size, texture is {@code rider:<rider entity id>}, age the seat's client ticks.
         */
        public static final String RIDE = "ride";
        /** An entity on a leash that the local player holds, at its feet. Name is always "own". */
        public static final String LEASH = "leash";
        /** Visible body. Name holds the vanilla type id. Texture carries the variant (null if absent),
         * including real or npc for players and own or null for fishing bobbers. */
        public static final String BODY = "body";
        public static final String MOB = "mob";
        /** A body seen dead or unloaded at zero health since the preceding read. */
        public static final String DEAD = "dead";
        /** A living body that flashes red. Name holds the vanilla type, texture the kind of damage (null if unknown),
         * age the body's own tick when it began, so one flash seen twice is one. */
        public static final String HURT = "hurt";
        /** Real player body id and position, profile name and dashed UUID in texture. */
        public static final String PLAYER_PROFILE = "player_profile";
        /** Name on the profile of a visible NPC drawn as a player. Follows its BODY row. */
        public static final String NPC_NAME = "npc_name";

        public SeenEntity {
            Objects.requireNonNull(kind, "kind");
        }
    }
}
