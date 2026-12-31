package io.github.maltenn.skyblockultimate.core.command;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Every word behind {@code /sbu}: what it is for, what can follow it and the feature it needs. Help, tab completion and
 * the answers to a wrong or half typed command all come from here. {@code CommandTableTest} (platform) compares it with
 * the real commands.
 */
public final class CommandTable {
    /** What a player wants to do. */
    public enum Group {
        LOOK("Looks", "Settings, cards, sounds and looks"),
        FIND("Search", "Places, mobs, items and recipes"),
        TRACK("Track", "Drops, profit, timers and goals"),
        LISTS("Lists", "Your own keys, shortcuts, notes and rules"),
        PLAY("Play", "Quick switches and practice"),
        TROUBLE("Trouble", "When something is wrong"),
        DEVELOPER("Developer", "For testing the mod");

        public final String title;
        public final String line;

        Group(String title, String line) {
            this.title = title;
            this.line = line;
        }

        public String word() {
            return title.toLowerCase(Locale.ROOT);
        }
    }

    /**
     * One thing to type after the word.
     *
     * @param syntax fixed words first, then {@code <what the player fills in>}; empty for the word alone
     * @param example what to type after the word, for a form with something to fill in
     */
    public record Form(String syntax, String does, String example) {
        public Form {
            if (syntax.contains("<") == example.isEmpty()) throw new IllegalArgumentException("example: " + syntax);
        }

        /** The words typed as they stand. */
        public List<String> fixed() {
            String head = syntax.contains("<") ? syntax.substring(0, syntax.indexOf('<')) : syntax;
            return head.isBlank() ? List.of() : List.of(head.strip().split(" "));
        }

        public boolean open() {
            return syntax.contains("<");
        }

        /** {@code a name and a command}, {@code a task and how often}. */
        String needs() {
            var parts = new ArrayList<String>();
            for (int at = syntax.indexOf('<'); at >= 0; at = syntax.indexOf('<', at + 1)) {
                String part = syntax.substring(at + 1, syntax.indexOf('>', at));
                boolean plain = part.endsWith("s") || part.contains(" or ") || part.matches("(what|when|how)\\b.*");
                parts.add(plain ? part : ("aeiou".indexOf(part.charAt(0)) >= 0 ? "an " : "a ") + part);
            }
            int last = parts.size() - 1;
            return last < 1 ? parts.getFirst() : String.join(", ", parts.subList(0, last)) + " and " + parts.get(last);
        }

        /** What a click fills in: everything up to the first thing the player types. */
        String fill() {
            return String.join(" ", fixed()) + (open() && !fixed().isEmpty() ? " " : "");
        }
    }

    /**
     * @param feature the switch it needs, if any
     * @param place where it works, such as {@code in the Garden}; empty for everywhere
     * @param other words a player may try instead of this one
     * @param verbs the same action by its usual name, turned into what the command knows. {@code %s} is the rest.
     */
    public record Entry(String word, Group group, String does, Optional<Id> feature, String place, List<Form> forms,
                        List<String> other, Map<String, String> verbs) {
        Entry needs(String id, String where) {
            return new Entry(word, group, does, Optional.of(Id.of(id)), where, forms, other, verbs);
        }

        Entry form(String syntax, String what) {
            return form(syntax, what, "");
        }

        Entry form(String syntax, String what, String example) {
            var next = new ArrayList<>(forms);
            next.add(new Form(syntax, what, example));
            return new Entry(word, group, does, feature, place, List.copyOf(next), other, verbs);
        }

        Entry also(String... words) {
            return new Entry(word, group, does, feature, place, forms, List.of(words), verbs);
        }

        Entry same(Map<String, String> usual) {
            return new Entry(word, group, does, feature, place, forms, other, usual);
        }

        /** Whether a name can follow the word at once: then {@code clear water} may be a waypoint. */
        boolean namesFirst() {
            return forms.stream().anyMatch(f -> f.open() && f.fixed().isEmpty());
        }

        /** Whether something can follow this verb. */
        boolean moreAfter(String verb) {
            return forms.stream().anyMatch(f -> !f.fixed().isEmpty() && f.fixed().getFirst().equals(verb)
                    && (f.open() || f.fixed().size() > 1));
        }
    }

    private static final String SKYBLOCK = "on SkyBlock";
    private static final String HYPIXEL = "on Hypixel";
    private static final String HOLLOWS = "in the Crystal Hollows";

    public static final List<Entry> ALL = List.of(
            // Look
            cmd("settings", Group.LOOK, "Every switch and setting").also("config", "options", "menu", "gui", "features")
                    .form("", "Open the settings")
                    .form("<words>", "Open them with a search", "boss bar"),
            cmd("hud", Group.LOOK, "Move, resize and add cards").also("edit", "layout", "move", "cards")
                    .form("", "Open the HUD editor")
                    .form("held", "Show or hide the cards that wait for a key"),
            cmd("tour", Group.LOOK, "Pick your look and see a sample screen").also("setup", "start", "welcome")
                    .form("", "Open the setup tour"),
            cmd("style", Group.LOOK, "Save, load and share your look").also("theme", "styles", "preset")
                    .form("", "Open your styles")
                    .form("<code>", "Look at a style somebody shared", "SBU1-..."),
            cmd("marks", Group.LOOK, "Outline, name or both on things in the world").also("mark", "outline", "outlines", "labels", "names")
                    .form("", "See each choice, area by area, and pick"),
            cmd("sound", Group.LOOK, "Pick alert sounds").also("sounds")
                    .form("", "Open the sound picker")
                    .form("find <words>", "Open it with a search", "find bell")
                    .form("play <sound>", "Hear one", "play bell")
                    .form("list", "Your own files, and which alert uses which sound"),
            cmd("mute", Group.LOOK, "Turn game sounds down").also("volume", "quiet", "silence", "loud")
                    .needs("everyday.mute_sounds", SKYBLOCK).same(Map.of("clear", "reset"))
                    .form("", "Pick from the sounds you just heard").form("edit", "The same")
                    .form("list", "Which sounds are turned down").form("reset", "Every sound as usual; it asks first")
                    .form("reset confirm", "Really delete your sound settings"),
            cmd("guiscale", Group.LOOK, "Menu and tooltip size").also("scale", "size", "resize")
                    .needs("items.gui_scale", "")
                    .form("", "Show the sizes")
                    .form("<size>", "All menus, 0.5 to 2", "1.25")
                    .form("last <size>", "Only the menu you had open last", "last 1.5")
                    .form("last reset", "That menu back to the usual size")
                    .form("tooltip <size>", "Tooltips", "tooltip 0.75"),
            cmd("look", Group.LOOK, "Change how an item looks to you").also("rename", "dye", "skin", "glint")
                    .needs("items.custom_look", SKYBLOCK).same(Map.of("clear", "reset"))
                    .form("", "Open the editor").form("name <new name>", "Rename the held item", "name My &bBlade")
                    .form("glint on", "Always shiny").form("glint off", "Never shiny").form("glint normal", "As it really is")
                    .form("model <item id>", "Show another item", "model minecraft:diamond")
                    .form("dye <color>", "Dye leather armor", "dye #55AAFF")
                    .form("trim <material> <pattern>", "Trim armor", "trim gold spire")
                    .form("head <item id>", "Show a helmet as a head", "head BONZO_MASK")
                    .form("list", "What you changed on it").form("undo", "Take back the last change")
                    .form("reset", "The real look again")
                    .form("helmet <change>", "The same for worn armor: helmet, chestplate, leggings or boots",
                            "helmet head BONZO_MASK"),
            cmd("tab", Group.LOOK, "Parts of the player list as cards").also("tablist", "playerlist")
                    .needs("everyday.tab_widgets", SKYBLOCK)
                    .form("", "List the parts and their lines")
                    .form("lines <part> <line numbers>", "Pick the lines of a card, or all", "lines skills 1,3"),
            cmd("perf", Group.LOOK, "Hide clutter for more FPS").also("fps", "lag", "performance")
                    .needs("performance.limits", SKYBLOCK)
                    .form("", "Show the preset")
                    .form("off", "Hide nothing").form("light", "Hide a little").form("strong", "Hide a lot")
                    .form("custom", "Use your own switches"),

            // Find
            cmd("area", Group.FIND, "Lead me to a place, NPC or shop").also("goto", "navigate", "place", "npc", "where")
                    .needs("world.areas", SKYBLOCK).same(Map.of("clear", "off", "list", "near"))
                    .form("", "Pick from a list")
                    .form("<place>", "Start the line", "bank")
                    .form("near", "What is around you").form("off", "End the line")
                    .form("forget <place>", "Forget an area you learned", "forget bank"),
            cmd("line", Group.FIND, "Line to typed or copied coordinates").also("coords", "coordinates", "guide line")
                    .needs("world.guide_line", SKYBLOCK).same(Map.of("clear", "off"))
                    .form("", "Where it leads now").form("<x> <y> <z>", "Start the line", "12 70 -30")
                    .form("<waypoint>", "To one of your waypoints", "gate")
                    .form("clipboard", "To the coordinates you copied").form("off", "End the line"),
            cmd("waypoint", Group.FIND, "Your own waypoints").also("wp", "marker", "mark", "waypoints")
                    .form("", "List this island's").form("list", "List this island's").form("edit", "Open the editor")
                    .form("add <name>", "Mark where you stand", "add gate")
                    .form("remove <name>", "Take one away", "remove gate")
                    .form("import", "Look at waypoints you copied")
                    .form("import confirm", "Add them").form("import cancel", "Leave them out")
                    .form("import sbu", "The same, read as one format: sbu, skyblocker, skytils, coleweight or text")
                    .form("share", "Copy this island's for a friend")
                    .form("export sbu", "Copy for a mod: sbu, skyblocker, skytils, coleweight or text")
                    .form("export sbu <route>", "Copy one route", "export sbu gem run")
                    .form("style", "Show how they look")
                    .form("style <kind> <part> <value>", "Change how they look", "style all beam off")
                    .form("style <kind> reset", "Back to the usual look", "style all reset"),
            cmd("route", Group.FIND, "Walk waypoints in order").also("routes")
                    .needs("world.ordered_route", SKYBLOCK)
                    .form("", "Where you are on it")
                    .form("use <route>", "Start a route you saved", "use gem run")
                    .form("next", "Skip a stop").form("back", "Go back a stop")
                    .form("jump <stop number>", "Go on at a stop", "jump 4").form("restart", "Begin again")
                    .form("auto", "Always start the nearest").form("loop", "Loop, or end at the last stop")
                    .form("reverse", "Turn the direction around")
                    .form("optimize <route>", "Save a shorter order as a copy", "optimize gem run")
                    .form("structure <route> <stops>", "Save a copy with fewer stops", "structure gem run 20"),
            cmd("find", Group.FIND, "Which chest on your island has it").also("chest", "chests")
                    .needs("items.island_chests", SKYBLOCK)
                    .form("<item>", "Mark the chests", "enchanted iron").form("clear", "Take the marks away")
                    .form("forget all", "Forget every chest of this profile; it asks first")
                    .form("forget gone", "Forget where valuable items were"),
            cmd("storage", Group.FIND, "Search everything you own").also("backpack", "enderchest", "sacks", "items")
                    .needs("items.storage", SKYBLOCK)
                    .form("", "Open the storage screen")
                    .form("<item>", "Open it with a search", "enchanted iron")
                    .form("tag <words>", "Your own words for the held item", "tag fishing set")
                    .form("tag", "Clear the held item's words")
                    .form("tags", "Edit your item tags"),
            cmd("clean", Group.FIND, "What you own by value, and what can go").also("cleanout", "declutter", "junk")
                    .needs("items.clean_out", SKYBLOCK)
                    .form("", "Sell, donate, salvage or keep, with the reason")
                    .form("mark", "Outline what can go in your menus").form("stop", "No more marks in menus"),
            cmd("kit", Group.FIND, "Sets of what you carry, and where the missing things are").also("kits", "outfit", "gear")
                    .needs("items.kits", SKYBLOCK).same(Map.of("remove", "delete"))
                    .form("", "Look through your kits and change them")
                    .form("<kit>", "What you miss and where it is", "fishing")
                    .form("save <name>", "Save what you carry and wear", "save fishing")
                    .form("add <kit>", "Add the held item", "add fishing")
                    .form("stop", "No more marks in menus")
                    .form("rename <kit> to <name>", "Another name", "rename fishing to lava fishing")
                    .form("delete <kit>", "Delete it", "delete fishing"),
            cmd("fishing", Group.FIND, "Cheapest upgrades for both fishing caps")
                    .needs("items.fishing_caps", SKYBLOCK)
                    .form("", "Fishing Speed and Sea Creature Chance by island"),
            cmd("damage", Group.FIND, "What would raise your damage most").also("dps", "dmg")
                    .needs("items.damage", SKYBLOCK)
                    .form("", "Every upgrade, the most for your coins first")
                    .form("alive", "What keeps you alive longer, the most for your coins first")
                    .form("<what you fight>", "For one fight", "voidgloom")
                    .form("<melee, arrows, abilities or auto>", "For one way to fight", "arrows"),
            cmd("recipe", Group.FIND, "How to make an item, and what it is for").also("recipes", "craft", "forge")
                    .needs("items.recipe_book", "")
                    .form("", "Open the recipe book")
                    .form("<item>", "Its recipes", "aspect of the end")
                    .form("uses:<item>", "What it is needed for", "uses:diamond")
                    .form("@forge <item>", "Only one kind: @craft, @forge, @npc, @kat or @drop", "@forge drill")
                    .form("@now", "What you can craft now")
                    .form("@profit", "Crafts that earn coins, @profit @forge for the Forge"),
            cmd("ap", Group.FIND, "What gives you more Accessory Power").also("mp", "accessories", "talismans", "magical power")
                    .needs("items.accessories", SKYBLOCK)
                    .form("", "Every accessory and upgrade, best value first"),
            cmd("dyes", Group.FIND, "Every dye, its odds and what is left").also("dye", "vincent")
                    .needs("everyday.dyes", SKYBLOCK)
                    .form("", "Every dye, the closest first"),
            cmd("colors", Group.FIND, "Rare armor colors you have, and those you miss").also("exotic", "exotics", "seymour", "hex")
                    .needs("items.armor_color", SKYBLOCK)
                    .form("", "Your exotic, Crystal, Fairy, Spook and Seymour pieces"),
            cmd("minions", Group.FIND, "Which minion earns you most, and what it costs").also("minion")
                    .needs("items.minion_planner", SKYBLOCK)
                    .form("", "Every minion, most coins a day first")
                    .form("<days>", "How often you empty them: 12h, 1d, 3d, 7d or 14d", "3d")
                    .form("<coins>", "The most one minion may cost", "20m")
                    .form("auto", "Back to your purse and bank"),
            cmd("fee", Group.FIND, "What the auction house keeps").also("fees", "tax")
                    .needs("items.ah_undercut", SKYBLOCK)
                    .form("<price>", "What you keep of a Buy It Now price", "12.5m")
                    .form("<price> auction", "The same for an auction", "12.5m auction")
                    .form("keep <coins>", "The price you need", "keep 10m")
                    .form("<price> <time>", "Include the estimated fee for hours or days", "500k 14d")
                    .form("<price> auction <time>", "Include time for an auction", "12.5m auction 6h")
                    .form("keep <coins> <time>", "The price you need including time", "keep 10m 2d"),
            cmd("mutation", Group.FIND, "How to grow a Greenhouse mutation").also("mutations")
                    .needs("garden.mutations", "in the Garden").same(Map.of("list", ""))
                    .form("", "Which ones you have enough for").form("<mutation>", "What one needs", "Ashwreath"),
            cmd("greenhouse", Group.FIND, "Show a planned Greenhouse layout on your beds").also("layout", "layouts", "beds")
                    .needs("garden.greenhouse_layout", SKYBLOCK).same(Map.of("clear", "hide", "off", "hide", "list", "edit"))
                    .form("", "Which layout you have").form("paste", "Show the layout whose link you copied")
                    .form("paste <name>", "Show it and keep it", "paste wheat")
                    .form("here", "Put it on the beds you stand by").form("save <name>", "Keep it", "save wheat")
                    .form("show <name>", "Show one you kept", "show wheat")
                    .form("left", "Turn it left").form("right", "Turn it right").form("mirror", "Mirror it")
                    .form("need", "What you still have to plant").form("hide", "Stop showing it")
                    .form("edit", "Open the list of layouts"),
            cmd("guides", Group.FIND, "Step by step guides").also("guide me", "tutorial", "howto")
                    .needs("world.guides", SKYBLOCK).same(Map.of("list", "", "clear", "stop"))
                    .form("", "Choose one").form("<guide>", "Start it, or go on", "first day")
                    .form("next", "Next step").form("back", "Last step").form("stop", "Stop; your place is kept"),
            cmd("quests", Group.FIND, "Your next step in quests and island chapters").also("chapters", "objectives")
                    .needs("world.quests", SKYBLOCK).same(Map.of("list", "", "clear", "stop"))
                    .form("", "Choose what to follow").form("<name>", "Follow it", "backwater bayou")
                    .form("next", "The task is done").form("skip", "Another task first").form("stop", "Stop; what is done stays"),
            cmd("warps", Group.FIND, "The islands with all their warps").also("fast travel", "travel", "islands")
                    .needs("everyday.warp_screen", SKYBLOCK)
                    .form("", "Open it; click where you want to go").form("<place>", "Open it with this in the search", "crypts"),
            cmd("drops", Group.FIND, "Lead me round the Safari's floor drops")
                    .needs("foraging.floor_drops", "in the Critter Safari")
                    .form("", "Start a round of the places").form("stop", "End it"),
            cmd("montezuma", Group.FIND, "Pieces of Montezuma in the Rift").also("soul pieces")
                    .needs("world.montezuma", "in the Rift").same(Map.of("clear", "none"))
                    .form("all", "I have found all").form("none", "Start over"),
            cmd("wiki", Group.FIND, "Open an item's wiki page")
                    .needs("items.wiki", SKYBLOCK)
                    .form("", "Of the held item").form("<item>", "Of any item", "hyperion"),
            cmd("history", Group.FIND, "Past prices of an item").also("price", "prices", "auctions")
                    .needs("items.price_history", SKYBLOCK)
                    .form("", "Of the held item").form("<item>", "Of any item", "hyperion"),
            cmd("highlight", Group.FIND, "Mark mobs by name").also("glow", "mob", "mobs", "outline")
                    .needs("combat.mob_highlight", SKYBLOCK)
                    .form("", "Show the list").form("list", "Show the list")
                    .form("add <mob>", "Mark one more", "add zealot").form("remove <mob>", "Take one off", "remove zealot")
                    .form("clear", "Mark none"),
            cmd("bestiary", Group.FIND, "Mark a Bestiary mob and its kinds")
                    .needs("combat.bestiary", SKYBLOCK).same(Map.of("clear", "off", "list", ""))
                    .form("", "Show the list").form("<mob>", "Mark it, or stop", "enderman").form("off", "Mark none"),
            cmd("hollows", Group.FIND, "Crystal Hollows places in this lobby").also("crystal", "ch")
                    .needs("mining.hollows_locations", HOLLOWS).same(Map.of("clear", "reset", "list", ""))
                    .form("", "List them").form("add <place>", "Mark one where you stand", "add jungle temple")
                    .form("remove <place>", "Take one away", "remove jungle temple")
                    .form("share", "Write them in chat for others").form("reset", "Forget this lobby's"),
            cmd("veins", Group.FIND, "Gemstone veins you have mined").also("gems", "gemstones")
                    .needs("mining.hollows_veins", HOLLOWS)
                    .same(Map.of("list", "count", "share", "copy", "remove", "forget nearest"))
                    .form("", "How many you know").form("share", "Copy them as waypoints")
                    .form("remove", "Forget the nearest")
                    .form("clear", "Forget all; it asks first").form("clear confirm", "Really forget all"),
            cmd("room", Group.FIND, "Your marks in this dungeon room").also("rooms", "secrets")
                    .needs("dungeons.room_marks", "in a dungeon").same(Map.of("list", "", "share", "copy"))
                    .form("", "This room and its marks").form("edit", "Open the editor")
                    .form("edit <room>", "Any room with marks, or a boss", "edit Floor 7 boss")
                    .form("add", "Mark the block you look at").form("add <name>", "Mark it with a name", "add lever")
                    .form("warp", "Mark an Etherwarp spot")
                    .form("set <look>", "Change the nearest: color, shape, size, kind, class or phase", "set red box large")
                    .form("remove", "Take the nearest away")
                    .form("share", "Copy this room's").form("share all", "Copy every room's")
                    .form("import", "Look at marks you copied, also an Odin pack").form("import confirm", "Add them")
                    .form("import cancel", "Leave them out")
                    .form("import undo", "Take the last import back")
                    .form("pack", "List your packs").form("pack use <pack>", "New marks go there", "pack use solo")
                    .form("clear mine", "Remove your marks in this room, or: clear mine all")
                    .form("clear learned", "Forget the secrets found here, or: clear learned all")
                    .form("clear imported", "Remove what you imported here, or: clear imported all"),
            cmd("relics", Group.FIND, "Spider's Den relics").also("relic")
                    .needs("world.relics", "in the Spider's Den")
                    .form("", "How many are left").form("all", "I have them all").form("none", "Start over"),
            cmd("paths", Group.FIND, "Paths learned from your own walk").also("path")
                    .needs("world.walked_paths", SKYBLOCK).same(Map.of("clear", "forget"))
                    .form("", "How much is known here").form("clear", "Forget this island"),

            // Track
            cmd("log", Group.TRACK, "Every rare drop you got").also("drops", "collection", "loot", "rng")
                    .needs("everyday.collection_log", SKYBLOCK)
                    .form("", "Open the collection log").form("<words>", "Open it with a search", "zealot")
                    .form("add <item>", "Mark a drop you already had", "add summoning eye")
                    .form("remove <item>", "Unmark one", "remove summoning eye")
                    .form("kc <boss> <kills>", "Set a kill count", "kc revenant 1532"),
            cmd("pv", Group.TRACK, "Your skills, net worth and more").also("networth", "stats", "skills")
                    .needs("everyday.profile", SKYBLOCK)
                    .form("", "Open the profile viewer").form("list", "Name your profiles")
                    .form("<profile>", "Open one of your profiles", "Apple"),
            cmd("timer", Group.TRACK, "Your own timers").also("timers", "countdown", "stopwatch", "alarm")
                    .needs("everyday.timers", HYPIXEL)
                    .form("", "Show them").form("<time>", "Count down", "4m")
                    .form("start <timer> <time>", "Start timer a, b or c", "start a 4m")
                    .form("pause", "Pause, or go on").form("lap", "Note a lap").form("finish", "Stop it").form("reset", "Set it back"),
            cmd("carry", Group.TRACK, "Count what you carry others through").also("carries", "customer", "customers", "boost")
                    .needs("combat.carry", SKYBLOCK)
                    .form("list", "Show your customers")
                    .form("add <player> <carry> <amount> [price each]", "Note an order", "add Steve eman4 5 1.2m")
                    .form("done <player> <carry> [amount]", "Count by hand; -1 takes one back", "done Steve eman4")
                    .form("paid <player> <coins>", "Note coins you got", "paid Steve 3m")
                    .form("price <player> <carry> <coins>", "Price of one", "price Steve eman4 1.2m")
                    .form("remove <player> [carry]", "Take one away", "remove Steve")
                    .form("undo", "Take back the last change").form("clear done", "Take finished customers away")
                    .form("clear", "Delete all; it asks first").form("clear confirm", "Really delete all"),
            cmd("safari", Group.TRACK, "What your last Safari visits brought").also("critter", "critters")
                    .needs("foraging.safari_runs", SKYBLOCK)
                    .form("", "Your last visits"),
            cmd("collection", Group.TRACK, "How far to the next collection tier").also("collections", "tier", "tiers")
                    .needs("everyday.collections", SKYBLOCK).same(Map.of("clear", "off", "list", ""))
                    .form("", "The closest ones").form("<collection>", "Follow one", "Wheat")
                    .form("<collection> <amount>", "Follow it to an amount", "Wheat 500k").form("off", "Follow none"),
            cmd("skill", Group.TRACK, "Set a skill level as your goal").also("skill goal", "level")
                    .needs("everyday.skill_tracker", SKYBLOCK)
                    .form("", "Your goals and what is left").form("<skill> <level>", "Set one, or off", "farming 60")
                    .form("alchemy <level>", "And the brews that buy it", "alchemy 50")
                    .form("carpentry <level>", "And the crafts that buy it", "carpentry 30"),
            cmd("shard", Group.TRACK, "Shards you want to collect").also("shards", "attribute", "attributes")
                    .needs("foraging.shard_goals", SKYBLOCK)
                    .form("", "Open the editor").form("edit", "Open the editor").form("list", "Show your goals")
                    .form("add <shard>", "Up to the highest level", "add Grove")
                    .form("add <shard> <amount>", "Only so many", "add Grove 10")
                    .form("remove <shard>", "Take one away", "remove Grove").form("clear", "Remove all; it asks first")
                    .form("clear confirm", "Really remove all"),
            cmd("earned", Group.TRACK, "What you earned and what pays you best").also("earnings", "income", "made", "coins per hour")
                    .needs("everyday.earnings", SKYBLOCK)
                    .form("", "Coins an hour by activity, and your goal").form("session", "Since you joined")
                    .form("today", "Today").form("week", "This week").form("month", "This month")
                    .form("mayor", "Under this mayor").form("total", "In all")
                    .form("days", "Each of the past days").form("goal", "How far your goal is")
                    .form("goal <amount or item>", "Save for something", "goal 500m").form("goal off", "Remove the goal"),
            cmd("today", Group.TRACK, "What is ready, idle and open today").also("waiting", "ready", "idle", "claim", "agenda")
                    .needs("everyday.waiting", SKYBLOCK)
                    .form("", "Show the card for a minute, or hide it"),
            cmd("remind", Group.TRACK, "Remind me at a time").also("reminder", "reminders", "remindme")
                    .needs("everyday.reminders", HYPIXEL)
                    .form("", "Show them").form("list", "Show them").form("edit", "Open the editor")
                    .form("<time> <text>", "Set one", "30m Check the Forge")
                    .form("every <time> <text>", "Set one that comes back", "every 1h Drink water")
                    .form("done", "The one that rang is done").form("snooze", "Remind me again later")
                    .form("snooze <time>", "Again after that time", "snooze 10m")
                    .form("remove <number>", "Take one away", "remove 1"),
            cmd("alert", Group.TRACK, "Tell me when a price is reached").also("alerts", "pricealert")
                    .needs("items.price_alerts", SKYBLOCK).same(Map.of("add", "%s"))
                    .form("", "List them").form("list", "List them").form("edit", "Open the editor")
                    .form("<item> below <price>", "When buying gets this cheap", "booster cookie below 9m")
                    .form("<item> above <price>", "When selling gives this much", "hyperion above 900m")
                    .form("<item> below <price> volume <number>", "Only when so many are traded a day", "enchanted diamond below 1200 volume 50k")
                    .form("<item> below <price> amount <number>", "Only when so many are there at that price", "enchanted diamond below 1200 amount 640")
                    .form("history", "What went off").form("history clear", "Forget it")
                    .form("remove <item>", "Take its alerts away", "remove booster cookie")
                    .form("clear", "Remove all; it asks first").form("clear confirm", "Really remove all"),
            cmd("todo", Group.TRACK, "Your to-do list").also("tasks", "todos", "daily", "dailies")
                    .needs("everyday.todos", HYPIXEL)
                    .form("", "Show it").form("list", "Show it").form("edit", "Open the editor")
                    .form("add <short name> <what to do>", "Add a daily task", "add fetchur Visit Fetchur")
                    .form("done <task>", "Tick it off", "done fetchur").form("undo <task>", "Untick it", "undo fetchur")
                    .form("remove <task>", "Take it away", "remove fetchur")
                    .form("label <task> <what to do>", "Change its text", "label fetchur Bring Fetchur his item")
                    .form("move <task> <position>", "Move it", "move fetchur 1")
                    .form("reset <task> <when>", "Again once, daily 18, mon,fri 5, 1,15 5 or hours 4", "reset fetchur hours 4")
                    .form("count <task> <how often>", "Do it more than once", "count fetchur 3")
                    .form("on <task> <trigger>", "Tick it by a trigger", "on fetchur mining.fetchur_done")
                    .form("chat <task> <chat text>", "Tick it by a chat message", "chat fetchur Thanks, take this")
                    .form("off <task>", "Tick it only by hand", "off fetchur")
                    .form("only <task> <island>", "Show it on one island", "only fetchur dwarven_mines")
                    .form("icon <task> <item>", "Give it a picture", "icon fetchur red_wool")
                    .form("template", "Ready-made lists").form("template <list>", "Add one", "template routine")
                    .form("share", "Copy it for a friend").form("import", "Add the tasks you copied")
                    .form("clear", "Delete all; it asks first").form("clear confirm", "Really delete all"),
            cmd("profit", Group.TRACK, "Count profit of items you pick").also("money", "coins")
                    .needs("everyday.custom_profit", SKYBLOCK)
                    .same(Map.of("remove", "delete", "share", "copy", "import", "paste", "clear", "reset"))
                    .form("edit", "Open the editor").form("list", "Show your trackers").form("new <name>", "Make one", "new Mushrooms")
                    .form("add <tracker> <item>", "Count an item, or held", "add Mushrooms red mushroom")
                    .form("drop <tracker> <item>", "Stop counting it", "drop Mushrooms red mushroom")
                    .form("price <tracker> <item> <coins>", "Your own price", "price Mushrooms red mushroom 10")
                    .form("here <tracker>", "Count only on this island", "here Mushrooms")
                    .form("anywhere <tracker>", "Count everywhere", "anywhere Mushrooms")
                    .form("coins <tracker>", "Count coins from mobs too, or stop", "coins Mushrooms")
                    .form("cost <tracker> <coins>", "What this session cost you", "cost Mushrooms 1m")
                    .form("count <tracker> <item> <number>", "Correct a count", "count Mushrooms red mushroom 640")
                    .form("period <time>", "What the card adds up: session, today, week, month, mayor or total", "period today")
                    .form("reset <tracker>", "Back to zero", "reset Mushrooms")
                    .form("remove <tracker>", "Delete it", "remove Mushrooms")
                    .form("share <tracker>", "Copy it for a friend", "share Mushrooms")
                    .form("import", "Add the tracker you copied"),
            cmd("shops", Group.TRACK, "What you bought from and sold to NPCs").also("trades", "purchases", "shophistory")
                    .needs("items.npc_history", SKYBLOCK).same(Map.of("list", "", "reset", "clear"))
                    .form("", "Your last trades").form("<item>", "Only this item", "bait").form("clear", "Forget them all"),
            cmd("buy", Group.TRACK, "What you still have to get").also("shopping", "shoppinglist", "buylist", "materials", "plan", "craftplan")
                    .needs("items.shopping_list", SKYBLOCK).same(Map.of("share", "copy", "list", "", "reset", "clear"))
                    .form("", "Show the list").form("<item>", "Add or remove an item", "Enchanted Iron")
                    .form("<item> <amount>", "How many you need", "Enchanted Iron 128")
                    .form("sources", "Where to get it, trip by trip")
                    .form("copy", "Copy what is left").form("clear", "Empty the list"),
            cmd("corpses", Group.TRACK, "What your Mineshaft corpses gave").also("corpse")
                    .needs("mining.corpse_profit", "in the Dwarven Mines")
                    .form("", "Every kind").form("last", "The last ones").form("<kind>", "One kind", "lapis"),
            cmd("fossils", Group.TRACK, "What the Fossil Excavator gave").also("excavator", "fossil")
                    .needs("mining.fossil_profit", "in the Dwarven Mines").form("", "In all").form("last", "The last ones"),
            cmd("nucleus", Group.TRACK, "What your Crystal Nucleus runs gave")
                    .needs("mining.nucleus_profit", "in the Crystal Hollows").form("", "In all").form("last", "The last ones"),
            cmd("shafts", Group.TRACK, "Which Glacite Mineshafts you have seen").also("mineshaft", "mineshafts", "shaft")
                    .needs("mining.mineshaft", "in the Dwarven Mines").form("", "Every kind").form("<kind>", "One kind", "jade"),
            cmd("cropgoal", Group.TRACK, "Milestone goal for one crop").also("cropgoals", "milestonegoal")
                    .needs("garden.milestone_alert", "in the Garden").same(Map.of("list", ""))
                    .form("", "Show your goals").form("<tier>", "For the crop you farm", "30")
                    .form("<crop> <tier>", "For this crop", "wheat 30").form("<crop> off", "Take it away", "wheat off"),
            cmd("capsules", Group.TRACK, "Correct the Critter Capsules of the held tool").also("capsule")
                    .needs("garden.tool_level", "in the Garden").form("<number>", "How many it has dropped", "40"),
            cmd("magicfind", Group.TRACK, "Start a Diana Magic Find record again").also("mf")
                    .needs("world.diana_magic_find", "in the Hub")
                    .form("reset <reward>", "Forget the record of one drop", "reset chimera"),
            cmd("ticks", Group.TRACK, "Mining Speed for each tick").also("breakpoints", "miningspeed", "softcap")
                    .needs("mining.breakpoints", "in the mines")
                    .form("", "At your own speed").form("<mining speed>", "At another speed", "5000"),
            cmd("runs", Group.TRACK, "Your last dungeon runs").also("dungeons", "splits")
                    .needs("dungeons.run_log", SKYBLOCK)
                    .form("", "The last ten").form("<floor>", "One floor, with best and typical time", "f7")
                    .form("forget", "Forget who you ran with"),
            cmd("bosses", Group.TRACK, "Your fastest Slayer fights").also("slayer", "records", "pb")
                    .needs("combat.slayer_best", SKYBLOCK)
                    .form("", "All records").form("forget <boss> <tier>", "Start one again", "forget revenant 4"),
            cmd("faction", Group.FIND, "The way to your next faction quest").also("commissions", "townboard", "reputation")
                    .needs("combat.crimson_quests", "on the Crimson Isle")
                    .form("", "Begin, or say which is next").form("next", "Another quest first")
                    .form("<quest>", "This one next", "ashfang").form("stop", "No more way"),
            cmd("tracker", Group.TRACK, "Pause your trackers or start one again").also("trackers", "session")
                    .form("", "Show the trackers").form("list", "Show the trackers")
                    .form("pause", "Stop counting, or go on")
                    .form("reset <tracker>", "Its session back to zero", "reset skills")
                    .form("copy", "Second account in a co-op: copy the first one's numbers")
                    .form("copy no", "Keep your own after all"),
            cmd("diana", Group.TRACK, "Past Diana events").also("mythological", "burrows")
                    .needs("world.diana_history", SKYBLOCK).same(Map.of("share", "copy"))
                    .form("", "Open or close them").form("<year>", "One year", "412")
                    .form("profit", "Compare profit").form("rate", "Compare burrows an hour")
                    .form("burrow", "Compare profit a burrow").form("creatures", "Compare creatures")
                    .form("share", "Copy the year you see").form("close", "Close them"),
            cmd("crown", Group.TRACK, "Crown of Avarice counters").also("avarice")
                    .needs("world.diana_crown", "in the Hub").same(Map.of("clear", "reset"))
                    .form("reset session", "Since you joined").form("reset event", "This Diana event")
                    .form("reset profile", "Everything"),
            cmd("perk", Group.TRACK, "Powder goal for a HotM perk").also("hotm", "powder", "goal")
                    .needs("mining.hotm_cost", SKYBLOCK).same(Map.of("remove", "clear"))
                    .form("<perk>", "Save for its next level", "Mining Speed")
                    .form("clear <powder>", "Drop the goal", "clear Mithril"),
            cmd("compass", Group.TRACK, "Wishing Compass readings").also("wishing")
                    .needs("mining.compass", HOLLOWS).same(Map.of("clear", "reset"))
                    .form("reset", "Forget the readings"),

            // Lists
            cmd("key", Group.LISTS, "Commands on keys").also("keys", "keybind", "bind", "hotkey", "macro")
                    .form("", "List them").form("list", "List them").form("edit", "Open the editor")
                    .form("set <key number> <command>", "What a key sends", "set 1 warp garden")
                    .form("combo <key number> <keys>", "Press it as a combination, or off", "combo 1 ctrl+g")
                    .form("when <key number> <condition>", "Something else in some places",
                            "when 1 skyblock.island == \"garden\" do warp hub")
                    .form("remove <key number> <variant number>", "Take one of those away", "remove 1 1")
                    .form("move <key number> <position> <new position>", "Change their order", "move 1 2 1")
                    .form("test <key number>", "Say what it would send now", "test 1")
                    .form("clear <key number>", "Empty a key", "clear 1")
                    .form("share", "Copy all for a friend").form("share <key numbers>", "Copy some", "share 1 2")
                    .form("import", "Look at the keys you copied").form("import confirm", "Take them")
                    .form("import cancel", "Leave them out"),
            cmd("alias", Group.LISTS, "Short commands, such as /crypt or /b 3").also("aliases", "shortcut", "command")
                    .needs("everyday.warp_alias", SKYBLOCK).same(Map.of("clear", "reset"))
                    .form("", "List them").form("list", "List them").form("edit", "Open the editor")
                    .form("add <short word> <command>", "Make one. {number} or {text} is what you type behind it", "add cg warp garden")
                    .form("remove <short word>", "Take yours away", "remove cg")
                    .form("on <short word>", "Use it", "on crypt").form("off <short word>", "Do not use it", "off crypt")
                    .form("reset", "Only the built-in ones; it asks first").form("reset confirm", "Really delete yours"),
            cmd("nav", Group.LISTS, "Buttons beside menus").also("buttons", "quicknav", "navigation")
                    .needs("everyday.quicknav", SKYBLOCK)
                    .form("", "List them").form("list", "List them").form("edit", "Open the editor")
                    .form("add <short name> <item id> <command>", "Make one", "add farm WHEAT /warp garden")
                    .form("remove <short name>", "Take one away", "remove farm")
                    .form("move <short name> <position>", "Move it", "move farm 1")
                    .form("label <short name> <text>", "Change its text", "label farm My farm")
                    .form("icon <short name> <item id>", "Change its picture", "icon farm WHEAT")
                    .form("confirm <short name> <on or off>", "Ask before it sends", "confirm farm on")
                    .form("only <short name> <island>", "Show it on one island", "only farm hub")
                    .form("hide <short name> <island>", "Hide it on one island", "hide farm hub")
                    .form("share", "Copy them for a friend").form("import", "Take the ones you copied")
                    .form("reset", "The built-in ones; it asks first").form("reset confirm", "Really delete yours"),
            cmd("radial", Group.LISTS, "Shortcut wheel").also("wheel", "ring")
                    .needs("everyday.radial", SKYBLOCK)
                    .form("", "List it").form("list", "List it").form("edit", "Open the editor")
                    .form("add <short name> <item id> <command>", "Add a shortcut", "add farm WHEAT /warp garden")
                    .form("remove <short name>", "Take one away", "remove farm")
                    .form("move <short name> <position>", "Move it", "move farm 1")
                    .form("label <short name> <text>", "Change its text", "label farm My farm")
                    .form("icon <short name> <item id>", "Change its picture", "icon farm WHEAT")
                    .form("only <short name> <island>", "Show it on one island", "only farm hub")
                    .form("hide <short name> <island>", "Hide it on one island", "hide farm hub")
                    .form("share", "Copy it for a friend").form("import", "Take the one you copied")
                    .form("reset", "The built-in wheel; it asks first").form("reset confirm", "Really delete yours"),
            cmd("scoreboard", Group.LISTS, "Hide, add or move scoreboard lines").also("sidebar")
                    .needs("everyday.scoreboard_lines", SKYBLOCK).same(Map.of("clear", "reset"))
                    .form("edit", "Open the editor").form("list", "List the lines")
                    .form("hide <line>", "Hide one", "hide date").form("show <line>", "Show it again", "show date")
                    .form("add <text>", "Add your own", "add Hello").form("remove <number>", "Take yours away", "remove 1")
                    .form("reset", "As Hypixel sends it; it asks first").form("reset confirm", "Really delete yours"),
            cmd("words", Group.LISTS, "Words that stand out in chat").also("word", "mention", "keyword", "keywords")
                    .needs("everyday.chat_words", SKYBLOCK)
                    .form("list", "Show them").form("edit", "Open the editor")
                    .form("add <word>", "Notice one more", "add carry").form("remove <word>", "Take one away", "remove carry")
                    .form("sound <sound> <word>", "Give it another sound", "sound game:entity.cat.ambient carry"),
            cmd("tag", Group.LISTS, "Notes on players").also("tags", "friend", "player", "nick")
                    .needs("combat.player_tags", SKYBLOCK)
                    .same(Map.of("add", "%s", "remove", "%s off", "clear", "* off"))
                    .form("", "List them").form("list", "List them").form("edit", "Open the editor")
                    .form("add <player> <note>", "Write one", "add Notch good tank")
                    .form("remove <player>", "Take it away", "remove Notch")
                    .form("clear", "Delete all; it asks first").form("clear confirm", "Really delete all"),
            cmd("replace", Group.LISTS, "Show other words in game text").also("replacement", "text")
                    .needs("everyday.text_replace", SKYBLOCK)
                    .form("edit", "Open the editor").form("list", "List your rules")
                    .form("add <text> => <text>", "Add a rule", "add red apple => &aPear")
                    .form("remove <rule number>", "Take one away", "remove 1")
                    .form("on <rule number>", "Use it", "on 1").form("off <rule number>", "Do not use it", "off 1")
                    .form("where <rule number> <places>", "Chat, sidebar, tab, tooltip, nametag or all",
                            "where 1 chat,tooltip")
                    .form("test <text>", "See what becomes of it", "test red apple"),
            cmd("language", Group.LISTS, "SkyBlock's short texts in your language").also("lang", "translate", "translation")
                    .needs("everyday.game_language", SKYBLOCK)
                    .form("", "What is translated, and where your file is")
                    .form("add <English> = <your words>", "Translate one more text", "add Click to view! = Klick: ansehen")
                    .form("remove <English>", "Take one of yours away", "remove Click to view!")
                    .form("reload", "Read your file again"),
            cmd("pack", Group.LISTS, "Share your whole setup, or take a friend's").also("packs", "setup", "backup")
                    .form("", "Choose what goes in").form("import", "Look at the code you copied")
                    .form("featured", "Setups to try").form("<name>", "Look at a featured one", "farming_day"),
            cmd("widget", Group.LISTS, "Your own HUD cards").also("widgets", "card", "custom")
                    .form("", "List them").form("list", "List them").form("edit", "Open the editor")
                    .form("add <text>", "Make one", "add Purse: {skyblock.purse}")
                    .form("set <name> <text>", "Change its text", "set widget1 Purse: {skyblock.purse}")
                    .form("if <name> <condition>", "When it shows, or always", "if widget1 skyblock.purse > 1000")
                    .form("remove <name>", "Take one away", "remove widget1")
                    .form("share <name>", "Copy it for a friend", "share widget1")
                    .form("import", "Look at the one you copied").form("import <code>", "Look at one", "import SBU-WIDGET1:..."),
            cmd("rule", Group.LISTS, "Your own alerts").also("rules", "notify")
                    .form("", "List them").form("list", "List them").form("edit", "Open the editor")
                    .form("add <name> <rule>", "Make one", "add drop chat \"RARE DROP\" do sound bell")
                    .form("remove <name>", "Take one away", "remove drop")
                    .form("on <name>", "Use it", "on drop").form("off <name>", "Do not use it", "off drop")
                    .form("share <name>", "Copy it for a friend", "share drop")
                    .form("import", "Look at the one you copied").form("import <code>", "Look at one", "import SBU-RULE1:..."),

            // Play
            cmd("calc", Group.PLAY, "Work out a sum").also("calculate", "calculator", "math")
                    .needs("everyday.calculator", SKYBLOCK).form("<sum>", "Such as 2.5m / 4, 10% of 3m or half of purse", "2.5m / 4"),
            cmd("pause", Group.PLAY, "Stop the whole mod for a while").also("disable", "stop", "off", "toggle", "resume")
                    .form("", "Pause, or go on").form("<minutes>", "Go on by itself after 1 to 240", "15")
                    .form("off", "Go on now"),
            cmd("doing", Group.PLAY, "Say what you are doing").also("activity", "task", "mode")
                    .needs("everyday.activity", SKYBLOCK)
                    .form("", "Pick from a menu").form("<activity>", "Pick it; Tab lists them", "trees")
                    .form("auto", "Go by what you do again"),
            cmd("zoom", Group.PLAY, "Zoom in and out").needs("everyday.zoom", SKYBLOCK).form("", "Zoom, or stop"),
            cmd("mouselock", Group.PLAY, "Hold the camera still while farming").also("lock", "mouse", "camera")
                    .needs("garden.mouse_lock", "in the Garden").form("", "Lock, or unlock"),
            cmd("protect", Group.PLAY, "Lock the held item").also("lockitem", "unlock")
                    .needs("items.protection", SKYBLOCK)
                    .form("", "Never drop, sell or salvage it, or allow it again"),
            cmd("practice", Group.PLAY, "Practice F7 terminals").also("terminal", "terminals", "f7", "simulator")
                    .needs("dungeons.term_practice", "")
                    .form("", "Pick one")
                    .form("order", "Click in Order").form("panes", "Correct all the Panes")
                    .form("starts_with", "What starts with").form("color", "Select all of a color")
                    .form("same_color", "Change all to the same color").form("melody", "Click the button on time")
                    .form("random", "Any one").form("section", "A whole section")
                    .form("random <ping in ms>", "Any of them with a delay, 0 to 500", "random 120"),
            cmd("role", Group.PLAY, "Your job in a speedrun").also("roles", "class")
                    .needs("dungeons.roles", SKYBLOCK).same(Map.of("clear", "auto"))
                    .form("", "Show it").form("<role>", "Pick one; Tab lists them", "auto"),
            cmd("kuudra", Group.PLAY, "Your last Kuudra runs").also("tier")
                    .needs("dungeons.kuudra_records", "in Kuudra and on the Crimson Isle")
                    .form("", "The tier you play").form("<1 to 5>", "One tier", "5"),

            // Trouble
            cmd("help", Group.TROUBLE, "What you can type").also("commands", "?", "info")
                    .form("", "Every command").form("<command or group>", "More about one", "waypoint"),
            cmd("diagnostics", Group.TROUBLE, "Check the mod and copy a report").also("debug", "bug", "report", "support")
                    .form("", "What works and what does not").form("copy", "Copy the full report")
                    .form("copy short", "Copy a short one").form("retry", "Start failed features again").form("search <word>", "Look for a word in it", "search prices"),
            cmd("note", Group.TROUBLE, "Save a remark with a picture").also("feedback", "remark", "screenshot")
                    .form("", "Open the note box").form("<text>", "Save it now", "the clock is too big"),
            cmd("notes", Group.TROUBLE, "Open the folder with your notes").form("", "Say how many there are"),
            cmd("recent", Group.TROUBLE, "What the mod told you lately").also("missed", "said", "alerts", "notification", "notifications", "messages", "popups")
                    .form("", "Open the list, with switches to turn an alert off"),
            cmd("update", Group.TROUBLE, "Is there a newer version?").also("version", "upgrade", "download")
                    .form("", "Check, with a link").form("notes", "What the last updates changed"),
            cmd("doubles", Group.TROUBLE, "What another SkyBlock mod does too").also("overlap", "conflict", "conflicts", "duplicate", "skyhanni", "skyblocker", "mods")
                    .form("", "Open the list, with switches to turn ours off"),
            cmd("notices", Group.TROUBLE, "News and warnings from us").also("news")
                    .form("", "Show them").form("clear", "Hide them"),
            cmd("privacy", Group.TROUBLE, "What our online service keeps about you").also("online", "account", "data")
                    .form("", "Show it").form("agree", "Allow online features").form("export", "Save a copy of your data")
                    .form("delete", "Delete your online account").form("delete confirm", "Really delete it")
                    .form("leaderboard", "Is your name on leaderboards?").form("leaderboard on", "Show my name")
                    .form("leaderboard off", "Keep my name off"),
            cmd("discord", Group.TROUBLE, "Is the Discord status working?").also("rpc", "presence")
                    .needs("social.discord", SKYBLOCK)
                    .form("", "Show the connection").form("retry", "Connect again"),
            cmd("chat", Group.TROUBLE, "Search the chat, hidden chat, and chat of earlier sessions").also("search", "hidden")
                    .form("find", "Open the chat with a search").form("find <words>", "Search for these", "find rare drop")
                    .form("hidden", "Messages the mod hid").form("hidden show <kind>", "Stop hiding one kind", "hidden show Chat filter: Warping")
                    .form("hidden find <words>", "Look for one of them", "hidden find auction")
                    .form("history", "How much is saved").form("history clear", "Delete it"),
            cmd("terrain", Group.TROUBLE, "Ground remembered for far terrain").also("bobby", "chunks")
                    .needs("performance.far_terrain", SKYBLOCK).same(Map.of("clear", "forget"))
                    .form("", "How much is saved").form("clear", "Delete it"),

            // Developer
            cmd("status", Group.DEVELOPER, "Everything the mod knows right now").form("", "Print it"),
            cmd("cost", Group.DEVELOPER, "What the mod costs, by feature").form("", "Measure for ten seconds"),
            cmd("values", Group.DEVELOPER, "Values for your own cards and rules").also("value", "variables")
                    .form("", "List them").form("<word>", "Only names with this word", "purse"),
            cmd("record", Group.DEVELOPER, "Record what the game sends, for tests").also("recording")
                    .form("start", "Begin, with a checklist on screen")
                    .form("silent", "Record every visit in the background, nothing on screen").form("silent off", "End it")
                    .form("stop", "End, and say where the files are"),
            cmd("capture", Group.DEVELOPER, "The same as /sbu record silent")
                    .form("", "Is it on?").form("on", "Record from now on, on this PC").form("off", "Stop"),
            cmd("guide", Group.DEVELOPER, "What is still worth recording")
                    .form("", "Show or hide the card").form("list", "List what is left").form("reset", "Start over"),
            cmd("walk", Group.DEVELOPER, "Record the ways between the Hub's Fairy Souls")
                    .form("", "How many are done").form("start", "Begin or go on")
                    .form("start <number>", "Record one way again", "start 12")
                    .form("redo", "Throw this try away").form("stop", "End, and say where the file is"),
            cmd("playtest", Group.DEVELOPER, "Walk through what needs testing").also("test")
                    .form("", "Show how far you are").form("start", "Begin or go on").form("start full", "With the extra steps")
                    .form("start <area>", "One area", "start dungeons")
                    .form("next", "Step done").form("back", "One step back").form("skip", "Leave this step out")
                    .form("mark", "Mark this moment").form("mark <note>", "Mark it with a note", "mark text cut off")
                    .form("mic on", "Record your voice too").form("mic off", "Do not")
                    .form("stop", "End").form("reset", "Forget what was done"));

    private CommandTable() {
    }

    /** The entry of a word; {@code profile} is {@code pv}. */
    public static Optional<Entry> of(String word) {
        String name = word.equalsIgnoreCase("profile") ? "pv" : word.toLowerCase(Locale.ROOT);
        return ALL.stream().filter(e -> e.word().equals(name)).findFirst();
    }

    static List<Entry> in(Group group) {
        return ALL.stream().filter(e -> e.group() == group).toList();
    }

    /** What the player typed after {@code word}, in the words the command itself knows. */
    static String translate(String word, String input) {
        var entry = of(word).orElse(null);
        if (entry == null || input.isEmpty()) return input;
        String[] parts = input.split("\\s+", 2);
        String verb = parts[0].toLowerCase(Locale.ROOT);
        String rest = parts.length > 1 ? parts[1] : "";
        String own = entry.verbs().get(verb);
        if (own == null) return input;
        if (own.contains("%s")) {
            if (rest.isEmpty()) return input;
            // Taking a note away needs only the name: more words would become a new note.
            return own.replace("%s", own.equals("%s") ? rest : rest.split("\\s+", 2)[0]);
        }
        if (!rest.isEmpty() && entry.namesFirst() && !entry.moreAfter(verb) && !entry.moreAfter(own)) return input;
        return (own + " " + rest).strip();
    }

    /** The fixed words to offer after {@code word}, a space at the end where more must follow. */
    public static List<String> suggest(String word, String typed) {
        String lower = typed.toLowerCase(Locale.ROOT);
        return of(word).map(e -> e.forms().stream().map(Form::fill)
                .filter(fill -> !fill.isEmpty() && fill.startsWith(lower) && !fill.strip().equals(lower))
                .distinct().toList()).orElse(List.of());
    }

    private static Entry cmd(String word, Group group, String does) {
        return new Entry(word, group, does, Optional.empty(), "", List.of(), List.of(), Map.of());
    }

    static {
        long words = ALL.stream().map(Entry::word).distinct().count();
        if (words != ALL.size()) throw new IllegalStateException("a word twice in " + Arrays.toString(ALL.toArray()));
    }
}
