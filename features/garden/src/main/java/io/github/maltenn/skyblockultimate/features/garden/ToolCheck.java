package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Garden evidence for one session. Only the caller supplies time and observations. */
final class ToolCheck {
    private static final List<String> GENERIC = List.of("ROOKIE_HOE", "BASIC_GARDENING_HOE",
            "ADVANCED_GARDENING_HOE", "BASIC_GARDENING_AXE", "ADVANCED_GARDENING_AXE",
            "SAM_SCYTHE", "GARDEN_SCYTHE");

    /**
     * How long the counter may stand still while farming before it counts as stuck. Nobody has measured how often
     * Hypixel sends it, and another mod had to widen its window from 5 to 30 seconds (Skyblocker pull request 2787).
     */
    static final Duration PATIENCE = Duration.ofSeconds(30);

    private enum Family {
        WHEAT("THEORETICAL_HOE_WHEAT", "Wheat hoe"),
        CARROT("THEORETICAL_HOE_CARROT", "Carrot hoe"),
        POTATO("THEORETICAL_HOE_POTATO", "Potato hoe"),
        CANE("THEORETICAL_HOE_CANE", "Cane hoe"),
        WART("THEORETICAL_HOE_WARTS", "Wart hoe"),
        MELON("MELON_DICER", "Melon Dicer"),
        PUMPKIN("PUMPKIN_DICER", "Pumpkin Dicer"),
        CACTUS("CACTUS_KNIFE", "Cactus Knife"),
        COCOA("COCO_CHOPPER", "Cocoa Chopper"),
        MUSHROOM("FUNGI_CUTTER", "Fungi Cutter"),
        SUNFLOWER("THEORETICAL_HOE_SUNFLOWER", "Sunflower hoe"),
        ROSE("THEORETICAL_HOE_WILD_ROSE", "Wild Rose hoe");

        final FarmingRate.Crop crop;
        final String tool;

        Family(String prefix, String tool) {
            crop = Objects.requireNonNull(FarmingRate.TOOLS.get(prefix));
            this.tool = tool;
        }
    }

    record State(String status, String crop, String icon, String held, String needed, String source) {
        static final State IDLE = new State("idle", "", "", "", "", "");

        boolean wrong() {
            return status.equals("wrong") || status.equals("no_tool");
        }
    }

    private record Seen(Family family, Instant at) {}

    private final Deque<Seen> blocks = new ArrayDeque<>();
    private final Deque<Seen> drops = new ArrayDeque<>();
    private final Deque<Instant> gains = new ArrayDeque<>();
    /** The first Farming XP since the counter moved, the tool changed or the player paused. */
    private Instant still;
    private final int[] counts = new int[Family.values().length];
    private Instant lastXp;
    private Instant activity;
    private Family confirmed;
    private String source;
    private FarmingRate.Crop held;
    private boolean generic;
    private boolean fist;
    private String identity;
    private Long counter;
    private boolean stalled;

    /** An empty hand with Sun's Grasp on: the right tool for every crop. */
    void fist(boolean on) {
        fist = on;
    }

    /** A farming tool for every crop. */
    static boolean generic(SkyblockItem item) {
        return GENERIC.stream().anyMatch(item.id()::startsWith);
    }

    void hold(Optional<SkyblockItem> item) {
        held = item.flatMap(FarmingRate::crop).orElse(null);
        generic = item.filter(ToolCheck::generic).isPresent();
        String next = item.map(i -> i.uuid().orElse(i.id())).orElse("");
        Long value = item.flatMap(i -> i.number(FarmingRate.COUNTER).or(() -> i.number("farmed_cultivating")))
                .map(Number::longValue).orElse(null);
        if (!next.equals(identity) || !Objects.equals(counter, value)) {
            gains.clear();
            still = null;
            stalled = false;
        }
        identity = next;
        counter = value;
    }

    void farmingXp(Instant now) {
        active(now);
        lastXp = now;
        if (held != null && counter != null) {
            if (still == null) still = now;
            gains.addLast(now);
            if (gains.size() > 4) gains.removeFirst();
        }
    }

    void block(String id, Instant now) {
        Family family = switch (id) {
            case "minecraft:wheat" -> Family.WHEAT;
            case "minecraft:carrots" -> Family.CARROT;
            case "minecraft:potatoes" -> Family.POTATO;
            case "minecraft:sugar_cane" -> Family.CANE;
            case "minecraft:nether_wart" -> Family.WART;
            case "minecraft:melon" -> Family.MELON;
            case "minecraft:pumpkin", "minecraft:carved_pumpkin" -> Family.PUMPKIN;
            case "minecraft:cactus" -> Family.CACTUS;
            case "minecraft:cocoa" -> Family.COCOA;
            case "minecraft:red_mushroom", "minecraft:brown_mushroom" -> Family.MUSHROOM;
            case "minecraft:sunflower" -> Family.SUNFLOWER;
            case "minecraft:rose_bush" -> Family.ROSE;
            default -> null;
        };
        if (family != null) observe(blocks, family, now);
    }

    void drop(String id, Instant now) {
        if (lastXp == null || now.isBefore(lastXp) || now.isAfter(lastXp.plusMillis(1500))) return;
        Family family = switch (id) {
            case "WHEAT", "SEEDS", "HAY_BLOCK", "ENCHANTED_WHEAT", "ENCHANTED_SEEDS",
                    "ENCHANTED_HAY_BALE", "ENCHANTED_HAY_BLOCK" -> Family.WHEAT;
            case "CARROT_ITEM", "ENCHANTED_CARROT" -> Family.CARROT;
            case "POTATO_ITEM", "POISONOUS_POTATO", "ENCHANTED_POTATO" -> Family.POTATO;
            case "SUGAR_CANE", "ENCHANTED_SUGAR" -> Family.CANE;
            case "NETHER_STALK", "ENCHANTED_NETHER_STALK" -> Family.WART;
            case "MELON", "ENCHANTED_MELON" -> Family.MELON;
            case "PUMPKIN", "ENCHANTED_PUMPKIN" -> Family.PUMPKIN;
            case "CACTUS", "ENCHANTED_CACTUS_GREEN" -> Family.CACTUS;
            case "INK_SACK:3", "ENCHANTED_COCOA" -> Family.COCOA;
            case "RED_MUSHROOM", "BROWN_MUSHROOM", "ENCHANTED_RED_MUSHROOM",
                    "ENCHANTED_BROWN_MUSHROOM" -> Family.MUSHROOM;
            case "DOUBLE_PLANT", "MOONFLOWER", "ENCHANTED_SUNFLOWER", "ENCHANTED_MOONFLOWER" -> Family.SUNFLOWER;
            case "WILD_ROSE", "ENCHANTED_WILD_ROSE" -> Family.ROSE;
            default -> null;
        };
        if (family != null) observe(drops, family, now);
    }

    private void active(Instant now) {
        if (idle(now)) clear();
        activity = now;
    }

    private void observe(Deque<Seen> window, Family family, Instant now) {
        active(now);
        window.addLast(new Seen(family, now));
        stalled = false;
    }

    private boolean idle(Instant now) {
        return activity == null || !now.isBefore(activity.plus(FarmingRate.IDLE));
    }

    private void clear() {
        blocks.clear();
        drops.clear();
        gains.clear();
        still = null;
        confirmed = null;
        stalled = false;
        lastXp = null;
        activity = null;
    }

    // Find the most recent group of enough matching observations, even if the last one was stray.
    private Family candidate(Deque<Seen> window, Instant since, long breaks) {
        while (!window.isEmpty() && window.getFirst().at.isBefore(since)) window.removeFirst();
        if (window.size() < breaks) return null;
        Arrays.fill(counts, 0);
        for (var it = window.descendingIterator(); it.hasNext();) {
            Family family = it.next().family;
            if (++counts[family.ordinal()] >= breaks) return family;
        }
        return null;
    }

    State state(Instant now, long breaks, boolean counterCheck) {
        if (idle(now)) {
            if (activity != null) clear();
            return State.IDLE;
        }
        Instant since = now.minusSeconds(3);
        Family block = candidate(blocks, since, breaks);
        Family drop = candidate(drops, since, breaks);
        // Keep the last confirmed crop between bursts, until idle or a counter stall.
        if (block != null || drop != null) {
            confirmed = block != null ? block : drop;
            source = block != null ? "block" : "drop";
        }
        if (!counterCheck) {
            gains.clear();
            still = null;
            stalled = false;
        } else if (blocks.isEmpty() && drops.isEmpty() && gains.size() == 4 && !gains.getFirst().isBefore(since)
                && !now.isBefore(still.plus(PATIENCE))) {
            stalled = true;
            confirmed = null;
        }
        String name = held == null ? "" : held.name();
        if (stalled) return new State("wrong", "", "", name, "Crops not counting", "counter");
        if (confirmed == null) return State.IDLE;
        String status = held == null ? (fist ? "ok" : generic ? "generic" : "no_tool")
                : held.equals(confirmed.crop) ? "ok" : "wrong";
        return new State(status, confirmed.crop.name(), confirmed.crop.icon(), name, confirmed.tool, source);
    }

    static String heldLabel(String name) {
        for (Family family : Family.values()) {
            if (family.crop.name().equals(name)) return family.tool;
        }
        return "";
    }
}
