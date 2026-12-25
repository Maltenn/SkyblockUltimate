package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;

/** Plain-text menu patterns. A live recording is still needed for both NPCs. */
final class CroesusLore {
    /** Source: SkyHanni CroesusChestTracker.kt, a crossed-out line; OBSERVED */
    static final TextPattern KISMET = pattern("kismet_used", "Kismet Feather", "Kismet Feather");
    /** Source: Odin Croesus.kt; OBSERVED */
    static final TextPattern CATACOMBS = pattern("catacombs", "(?:Master Mode )?The Catacombs",
            "The Catacombs", "Master Mode The Catacombs");
    /** Source: SkyHanni CroesusChestTracker.kt; OBSERVED */
    static final TextPattern MASTER = pattern("master", ".*Master.*", "Master Mode The Catacombs");
    /** Source: SkyHanni CroesusChestTracker.kt; OBSERVED */
    static final TextPattern UNOPENED = pattern("unopened", "No chests opened yet!", "No chests opened yet!");
    /** Source: SkyHanni CroesusChestTracker.kt; OBSERVED */
    static final TextPattern EMPTY = pattern("empty", "(?i)No treasures!", "No treasures!");
    /** Source: SkyHanni CroesusChestTracker.kt; OBSERVED */
    static final TextPattern OPENED = pattern("opened", "Opened [cC]hest:.*", "Opened Chest: Wood", "Opened chest:");
    /** Source: SkyHanni CroesusChestTracker.kt; OBSERVED */
    static final TextPattern DONE = pattern("done", "No more chests to open!", "No more chests to open!");
    /** Source: SkyHanni CroesusChestTracker.kt; OBSERVED */
    static final TextPattern FLOOR = pattern("floor", "(?:Master )?(?:Catacombs - )?Floor ([IV]+)", "Floor VII", "Floor V");
    /** Source: SkyHanni CroesusChestTracker.kt; OBSERVED */
    static final TextPattern TIER = pattern("tier", "(Basic|Hot|Burning|Fiery|Infernal) Tier", "Hot Tier", "Infernal Tier");
    /** Only to leave the line out when a run is recognized. Source: DRT CroesusPartyParserTest.java,
     * CroesusRunSelectionTest.java (it also expects a date); OBSERVED */
    static final TextPattern COMPLETED = pattern("completed", "Completed: .+", "Completed: 15 secs ago",
            "Completed: 4 minutes ago", "Completed: Oct 18, 2026 09:32");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern EXPIRY = pattern("expiry",
            "Chests? expire(?:s)? in:? ((?:\\d{1,4}[dhms] *)+)!?", "Chests expire in 1d 4h");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern UNIT = pattern("unit", "(\\d{1,4})([dhms])", "10m");
    /** Source: Skyblocker CroesusProfit.java; OBSERVED */
    static final TextPattern CONTENTS = pattern("contents", ".*\\bContents\\b.*", "Contents:", "Contents");
    /** Source: Skyblocker CroesusProfit.java; OBSERVED */
    static final TextPattern COST = pattern("cost", "[^\\d]*(\\d[\\d,]*(?:\\.\\d+)?) Coins?",
            "100,000 Coins", "250,000 Coins", "500,000 Coins", "1,000,000 Coins");
    /** Source: SkyHanni InstanceChestProfit.kt croesuscost; OBSERVED */
    static final TextPattern FREE = pattern("free", "(?i)(?:Cost: )?FREE!?", "FREE");
    /** Source: Skyblocker ChestValue.java; OBSERVED */
    static final TextPattern DROP = pattern("drop", "(?:([\\d,]+)x )?(.+?)(?: x([\\d,]+))?", "Wither Essence x20");
    /** Source: Skyblocker ChestValue.java; OBSERVED */
    static final TextPattern ESSENCE = pattern("essence", "([A-Za-z]+) Essence", "Wither Essence");
    private static final List<String> FLOORS = List.of("", "I", "II", "III", "IV", "V", "VI", "VII");
    private static final List<String> TIERS = List.of("", "Basic", "Hot", "Burning", "Fiery", "Infernal");

    private CroesusLore() {}

    private static TextPattern pattern(String key, String regex, String... example) {
        return TextPattern.of("menu.croesus." + key, regex, example);
    }

    enum Status { UNOPENED, OPENED, DONE }

    record Run(Status status, String label, long seconds) {
        SlotDecoration decoration(boolean dim, boolean hasKey) {
            if (status == Status.DONE && dim) {
                return new SlotDecoration(decoration().text(), 0x999999, OptionalInt.of(0x90000000));
            }
            if (status == Status.OPENED && hasKey) return decoration().withCorner("+1", 0x55FF55);
            return decoration();
        }

        SlotDecoration decoration() {
            return new SlotDecoration(Optional.of(label).filter(s -> !s.isEmpty()), 0xffffff,
                    status == Status.UNOPENED ? OptionalInt.of(0x403adf86) : OptionalInt.empty());
        }
    }

    /** The expressions a reading depends on, to notice a remote correction. */
    static List<Pattern> expressions() {
        return List.of(DONE.compiled(), OPENED.compiled(), UNOPENED.compiled(), MASTER.compiled(), FLOOR.compiled(),
                TIER.compiled(), EXPIRY.compiled(), UNIT.compiled());
    }

    static Optional<Run> run(String name, List<String> lore) {
        return new Reader().run(name, lore);
    }

    /** One matcher per expression for a whole page. Make a new one for each page. */
    static final class Reader {
        private final LineMatcher done = new LineMatcher(DONE);
        private final LineMatcher opened = new LineMatcher(OPENED);
        private final LineMatcher unopened = new LineMatcher(UNOPENED);
        private final LineMatcher masters = new LineMatcher(MASTER);
        private final LineMatcher floors = new LineMatcher(FLOOR);
        private final LineMatcher tiers = new LineMatcher(TIER);
        private final LineMatcher expiries = new LineMatcher(EXPIRY);

        Optional<Run> run(String name, List<String> lore) {
            Status status = null;
            boolean master = masters.matches(name);
            int floor = 0;
            int tier = 0;
            long seconds = -1;
            for (String raw : lore) {
                String line = raw.strip();
                if (done.matches(line)) status = Status.DONE;
                if (status != Status.DONE && opened.matches(line)) status = Status.OPENED;
                if (status == null && unopened.matches(line)) status = Status.UNOPENED;
                master |= masters.matches(line);
                var level = floors.of(line);
                if (level != null) floor = FLOORS.indexOf(level.group(1));
                var difficulty = tiers.of(line);
                if (difficulty != null) tier = TIERS.indexOf(difficulty.group(1));
                var expiry = expiries.of(line);
                if (expiry != null) {
                    seconds = 0;
                    var unit = UNIT.compiled().matcher(expiry.group(1));
                    while (unit.find()) {
                        seconds += Long.parseLong(unit.group(1)) * switch (unit.group(2)) {
                            case "d" -> 86400;
                            case "h" -> 3600;
                            case "m" -> 60;
                            default -> 1;
                        };
                    }
                }
            }
            // A Kuudra run prints no line while it is unopened (SkyHanni CroesusChestTracker.kt).
            if (status == null && tier > 0) status = Status.UNOPENED;
            String label = tier > 0 ? "T" + tier : floor > 0 ? (master ? "M" : "F") + floor : "";
            return status == null ? Optional.empty() : Optional.of(new Run(status, label, seconds));
        }
    }

    record Profit(long coins, boolean complete, boolean npc) {
        Profit(long coins, boolean complete) {
            this(coins, complete, false);
        }

        SlotDecoration decoration(boolean best) {
            long amount = Math.abs(coins);
            long scale = amount >= 1_000_000 ? 1_000_000 : amount >= 1000 ? 1000 : 1;
            String text = coins / scale + (scale == 1 ? "" : scale == 1000 ? "k" : "M");
            return new SlotDecoration(complete ? Optional.of(text + (npc ? " NPC" : "")) : Optional.empty(), 0xffffff,
                    best && complete ? OptionalInt.of(0x403adf86) : OptionalInt.empty());
        }
    }

    static Optional<Profit> profit(List<String> lore, Prices prices) {
        boolean reading = false;
        boolean contents = false;
        boolean hasDrop = false;
        boolean complete = true;
        double total = 0;
        double cost = -1;
        for (String raw : lore) {
            String line = raw.strip();
            var coins = COST.compiled().matcher(line);
            if (CONTENTS.compiled().matcher(line).matches()) {
                contents = true;
                reading = true;
            } else if (line.isEmpty()) {
                reading = false;
            } else if (coins.matches() || FREE.compiled().matcher(line).matches()) {
                cost = coins.matches() ? Double.parseDouble(coins.group(1).replace(",", "")) : 0;
                reading = false;
            } else if (reading) {
                hasDrop = true;
                var drop = DROP.compiled().matcher(line);
                if (!drop.matches()) {
                    complete = false;
                    continue;
                }
                String name = drop.group(2);
                long count = number(drop.group(1) != null ? drop.group(1) : drop.group(3));
                var essence = ESSENCE.compiled().matcher(name);
                String id = essence.matches() ? "ESSENCE_" + essence.group(1).toUpperCase(Locale.ROOT)
                        : prices.idForName(name).orElse(null);
                var price = id == null ? java.util.OptionalDouble.empty() : prices.worthOf(id);
                if (price.isEmpty() || count <= 0) complete = false;
                else total += count * price.getAsDouble();
            }
        }
        return contents ? Optional.of(new Profit(Math.round(total - Math.max(cost, 0)), hasDrop && complete && cost >= 0, prices.valuation() == Valuation.NPC))
                : Optional.empty();
    }

    private static long number(String text) {
        if (text == null) return 1;
        try {
            return Long.parseLong(text.replace(",", ""));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }
}
