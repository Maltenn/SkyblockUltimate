package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.QuestNeeds.State.*;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/** What a faction quest needs before and while it is done, compared with what the player has right now. */
final class QuestNeeds {
    enum State {
        /** Still missing. */
        TODO,
        /** Not possible for now: other quests go first. */
        LATER,
        DONE, TIP
    }

    record Step(String text, State state) {}

    /**
     * @param inventory null while it was not seen
     * @param mana null while unknown, as every other part
     * @param window of the Gusher: none, waiting or open
     * @param seconds until the window opens or closes
     * @param time of the SkyBlock day, such as 3:40pm
     * @param boss the miniboss timers: alive, spawning, waiting, due or unknown
     * @param respawn seconds until a boss is back, or null
     * @param buy coins to buy what a Fetch quest lacks, or null
     */
    record Now(InventorySnapshot inventory, boolean armor, Long mana, String bait, String window, Long seconds,
               String time, Function<CrimsonBoss, String> boss, Function<CrimsonBoss, Long> respawn, Double buy) {
        static final Now UNKNOWN = new Now(null, false, null, "", "", null, "", b -> "", b -> null, null);
    }

    static final long MANA = 1_200;
    /** Ids of NotEnoughUpdates-REPO. */
    private static final Set<String> LAVA_RODS = Set.of("STARTER_LAVA_ROD", "MAGMA_ROD", "INFERNO_ROD", "HELLFIRE_ROD",
            "POLISHED_TOPAZ_ROD", "TOPAZ_ROD", "BINGO_LAVA_ROD", "ELLES_LAVA_ROD");
    private static final Pattern HOUR = Pattern.compile("(?<hour>\\d{1,2}):\\d{2}(?<half>am|pm).*");
    /** Reached with every 200 points. */
    private static final List<String> RANKS = DojoRanks.RANKS;

    private QuestNeeds() {}

    /** What is missing first, then what is there, then advice. */
    static List<Step> of(FactionQuest quest, Now now) {
        var steps = new ArrayList<Step>();
        if (quest.state() != FactionQuest.State.TODO) return steps;
        switch (quest.category()) {
            case Fishing -> fishing(quest.name(), now, steps);
            case Fetch -> fetch(quest, now, steps);
            case Miniboss -> CrimsonBoss.byName(quest.name()).ifPresent(boss -> boss(boss, now, steps));
            case Dojo -> dojo(quest.name(), now, steps);
            // The key is only for the paid chest.
            case Kuudra -> {
                tip(steps, "No key needed for the run");
                if (quest.tier() != KeyTier.INFERNAL) tip(steps, "A higher tier counts too");
            }
            case Rescue -> {
                tip(steps, "Talk to the Rescue Recruiter");
                tip(steps, "Then sneak, out of the guards' sight");
            }
        }
        steps.sort(Comparator.comparing(Step::state));
        return steps;
    }

    /** Whether another quest should go first. */
    static boolean later(FactionQuest quest, Now now) {
        for (var step : of(quest, now)) if (step.state() == LATER) return true;
        return false;
    }

    private static void tip(List<Step> steps, String text) {
        steps.add(new Step(text, TIP));
    }

    private static void need(List<Step> steps, boolean met, String done, String missing) {
        steps.add(met ? new Step(done, DONE) : new Step(missing, TODO));
    }

    private static void fishing(String fish, Now now, List<Step> steps) {
        if (now.inventory != null && !fish.equals("Vanille")
                && now.inventory.slots().values().stream().noneMatch(i -> LAVA_RODS.contains(i.id())))
            steps.add(new Step("Bring a lava rod", TODO));
        switch (fish) {
            case "Vanille" -> {
                SkyblockItem rod = now.inventory == null ? null : now.inventory.slots().values().stream()
                        .filter(i -> i.id().equals("STARTER_LAVA_ROD"))
                        .min(Comparator.comparingInt(i -> i.enchantments().size())).orElse(null);
                need(steps, rod != null && rod.enchantments().isEmpty(), "Use your Starter Lava Rod",
                        rod == null ? "Use a Starter Lava Rod" : "Starter Lava Rod without enchantments");
            }
            case "Mana Ray" -> need(steps, now.mana != null && now.mana >= MANA, "Enough mana",
                    "Have 1,200 mana" + (now.mana == null ? "" : " · you have " + number(now.mana)));
            case "Obfuscated-1" -> bait(steps, now, "Corrupted Bait", "corrupted bait");
            case "Obfuscated-2" -> bait(steps, now, "an Obfuscated-1 as bait", "obfuscated 1", "obfuscated fish 1");
            case "Obfuscated-3" -> bait(steps, now, "an Obfuscated-2 as bait", "obfuscated 2", "obfuscated fish 2");
            case "Gusher" -> {
                String left = now.seconds == null ? "" : " · about " + AshfangCard.duration(now.seconds);
                switch (now.window) {
                    case "open" -> steps.add(new Step("The time is right" + left, DONE));
                    case "waiting" -> steps.add(new Step("Wait for the right time" + left, LATER));
                    default -> tip(steps, "10 to 15 min after an eruption");
                }
            }
            case "Sulphur Skitter" -> tip(steps, "Stand within 4 blocks of Sulphur Ore");
            case "Steaming-Hot Flounder" -> tip(steps, "Cast within 2 blocks of a geyser");
            case "Slugfish" -> tip(steps, "Leave the bobber in for 20 s");
            case "Flyfish" -> tip(steps, "Stand 8 blocks above the lava");
            case "Golden Fish" -> tip(steps, "Keep fishing for 8 to 12 min");
            default -> { }
        }
    }

    private static void bait(List<Step> steps, Now now, String text, String... names) {
        if (now.bait.isEmpty()) {
            tip(steps, "Use " + text);
            return;
        }
        // "Obfuscated Fish 1 Bronze", its id or its name in the chat.
        String used = now.bait.toLowerCase(Locale.ROOT).replace('_', ' ').replace('-', ' ');
        boolean on = false;
        for (String name : names) on |= used.contains(name);
        need(steps, on, "The right bait is on", "Use " + text);
    }

    private static void fetch(FactionQuest quest, Now now, List<Step> steps) {
        if (quest.name().equals("Blaze Ashes")) {
            var hour = HOUR.matcher(now.time);
            if (hour.matches()) {
                int h = Integer.parseInt(hour.group("hour")) % 12 + (hour.group("half").equals("pm") ? 12 : 0);
                if (h >= 9 && h < 17) steps.add(new Step("Blazes come from 5pm to 9am", LATER));
            } else tip(steps, "Blazes come from 5pm to 9am");
        }
        if (now.buy != null) tip(steps, "Or buy " + (quest.amount() - quest.progress()) + " for " + coins(now.buy));
    }

    private static void boss(CrimsonBoss boss, Now now, List<Step> steps) {
        switch (now.boss.apply(boss)) {
            case "alive" -> steps.add(new Step("Alive now", DONE));
            case "spawning" -> steps.add(new Step("Spawning now", DONE));
            case "waiting" -> {
                Long left = now.respawn.apply(boss);
                steps.add(new Step(left == null ? "Dead for a moment" : "Back in about " + AshfangCard.duration(left), LATER));
            }
            default -> { }
        }
        tip(steps, switch (boss) {
            case BLADESOUL -> "Dodge his ring of skulls";
            case ASHFANG -> "Punch the Blazing Souls into him";
            case MAGE_OUTLAW -> "Stop while his shield is blue";
            case BARBARIAN_DUKE_X -> "Fight inside the circle of flames";
            case MAGMA_BOSS -> "Use a bow, kill the Glares first";
        });
    }

    private static void dojo(String name, Now now, List<Step> steps) {
        int at = name.lastIndexOf(" Rank ");
        int rank = at < 0 ? -1 : RANKS.indexOf(name.substring(at + 6).strip());
        if (now.armor) steps.add(new Step("Take off your armor", TODO));
        tip(steps, "Talk to Master Tao" + (at < 0 ? "" : ", pick " + name.substring(0, at)));
        if (rank > 0) tip(steps, "Reach " + number(rank * 200L) + " points");
        if (!now.armor) tip(steps, "Fight without armor");
    }

    private static String number(long value) {
        return SlayerTracker.grouped(value);
    }

    private static String coins(double coins) {
        return coins < 1_000 ? Math.round(coins) + " coins"
                : coins < 1_000_000 ? Math.round(coins / 1_000) + "k coins"
                : String.format(Locale.ROOT, "%.1fM coins", coins / 1_000_000);
    }
}
