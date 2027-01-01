package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Puts time beside the coins of the money counters. Time is time played: it stands still while the player does not
 * move, look around or earn. The time before a gain belongs to what earned it, so the way there and the fight count,
 * up to the longest gap the activity allows. Two things done at once both get the time.
 */
final class PayClock {
    /** Without a sign of the player for this long, the clock stops. */
    static final double AWAKE_SECONDS = 60;
    /** A longer step between two looks was a warp, a menu of the game or a stall. */
    private static final double STEP_SECONDS = 10;

    /** What outlives a warp, for one profile. */
    static final class Memory {
        PayDays days;
        /** What {@link #days} was read from or saved as. */
        String saved = "";
        final Map<PayActivity, PayDays.Sum> session = new EnumMap<>(PayActivity.class);
        private final Map<String, Double> seen = new HashMap<>();
        private final Map<PayActivity, Double> marks = new EnumMap<>(PayActivity.class);
        private double played;
        private double arrived;
        private double sign;
        private long looked;
        private String place = "";
        private Object pose = "";
    }

    private static final List<PayActivity> MINING_AREAS =
            List.of(PayActivity.DWARVEN, PayActivity.TUNNELS, PayActivity.HOLLOWS);

    private final Trackers trackers;
    private final Values values;
    private final PlayerPosition player;
    private final Map<String, Tracker> known = new HashMap<>();
    private boolean mined;

    PayClock(Trackers trackers, Values values, PlayerPosition player) {
        this.trackers = trackers;
        this.values = values;
        this.player = player;
    }

    /** A block marks time even when it pays nothing. */
    void mined() {
        mined = true;
    }

    /** @return whether coins or time were added */
    boolean look(Memory memory, Instant now) {
        String island = values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
        double step = memory.looked == 0 ? 0 : (now.toEpochMilli() - memory.looked) / 1000.0;
        memory.looked = now.toEpochMilli();
        String place = island + " " + values.get(SkyblockValues.SERVER).orElse("");
        boolean came = !place.equals(memory.place);
        memory.place = place;
        boolean digging = mined;
        mined = false;

        var coins = new EnumMap<PayActivity, Double>(PayActivity.class);
        boolean first = memory.seen.isEmpty();
        for (PayActivity activity : PayActivity.values()) {
            for (var feed : activity.feeds) read(memory, feed, activity, coins);
        }
        var mining = switch (island) {
            case "crystal_hollows" -> PayActivity.HOLLOWS;
            case "glacite_mineshafts" -> PayActivity.TUNNELS;
            case "dwarven_mines" -> switch (values.get(SkyblockValues.AREA).orElse("")) {
                case "Glacite Tunnels", "Great Glacite Lake", "Dwarven Base Camp", "Fossil Research Center" ->
                        PayActivity.TUNNELS;
                default -> PayActivity.DWARVEN;
            };
            default -> null;
        };
        for (var feed : PayActivity.MINING) read(memory, feed, mining, coins);
        // What was counted before we looked for the first time, or while the player has the counters paused, is no news.
        if (first || trackers.paused()) {
            if (came) memory.arrived = memory.played;
            return false;
        }

        Object pose = List.of(player.feet(), player.look());
        boolean moved = !player.available() || !pose.equals(memory.pose) || digging || !coins.isEmpty();
        memory.pose = pose;
        if (step > 0 && step <= STEP_SECONDS && (moved || memory.sign < AWAKE_SECONDS)) memory.played += step;
        memory.sign = moved ? 0 : memory.sign + Math.max(0, step);
        if (came) memory.arrived = memory.played;

        PayActivity.at(island, recent(memory, PayActivity.FISHING)).ifPresent(here -> coins.putIfAbsent(here, 0.0));
        if (digging && island.equals("dwarven_mines")) {
            coins.putIfAbsent(mining, 0.0);
        }
        if (coins.isEmpty()) return false;
        double other = memory.marks.entrySet().stream().filter(e -> !coins.containsKey(e.getKey()))
                .mapToDouble(Map.Entry::getValue).max().orElse(0);
        var day = new PayDays.Day(LocalDate.ofInstant(now, ZoneId.systemDefault()), Election.Term.at(now).year());
        coins.forEach((activity, gained) -> {
            double seconds = since(memory, activity, other);
            // A short trip through another mining area must not lengthen both rows.
            if (MINING_AREAS.contains(activity)) {
                for (var area : MINING_AREAS) {
                    if (area != activity && !coins.containsKey(area)) {
                        seconds = Math.min(seconds, memory.played - memory.marks.getOrDefault(area, 0.0));
                    }
                }
            }
            memory.marks.put(activity, memory.played);
            if (gained == 0 && seconds == 0) return;
            memory.days.add(day, activity, gained, seconds);
            memory.session.computeIfAbsent(activity, a -> new PayDays.Sum()).add(gained, seconds, Math.max(0, gained));
        });
        return true;
    }

    /**
     * The time that belongs to this gain: since the last one of its kind, or, after a longer break, since the player
     * came here or last did something else.
     */
    private static double since(Memory memory, PayActivity activity, double other) {
        double gap = activity.gap * 60;
        Double mark = memory.marks.get(activity);
        if (mark != null && memory.played - mark <= gap) return memory.played - mark;
        double start = Math.max(memory.arrived, other);
        // Somebody who does two things at once still spent a moment on this one.
        double least = Math.min(60, memory.played - Math.max(memory.arrived, mark == null ? 0 : mark));
        return Math.max(least, Math.min(gap, memory.played - start));
    }

    private static boolean recent(Memory memory, PayActivity activity) {
        Double mark = memory.marks.get(activity);
        return mark != null && memory.played - mark <= activity.gap * 60;
    }

    private void read(Memory memory, PayActivity.Feed feed, PayActivity activity, Map<PayActivity, Double> coins) {
        double gained = change(memory, feed.tracker(), feed.coins());
        if (feed.costs() != null) gained -= change(memory, feed.tracker(), feed.costs());
        boolean sign = gained != 0;
        // Every counter is read, so that none keeps an old number.
        for (String counter : feed.signs()) sign |= change(memory, feed.tracker(), counter) != 0;
        if (sign && activity != null) coins.merge(activity, gained, Double::sum);
    }

    private double change(Memory memory, String tracker, String counter) {
        double total = known.computeIfAbsent(tracker, id -> trackers.tracker(Id.of(id))).total(counter);
        Double before = memory.seen.put(tracker + "#" + counter, total);
        return before == null ? 0 : total - before;
    }
}
