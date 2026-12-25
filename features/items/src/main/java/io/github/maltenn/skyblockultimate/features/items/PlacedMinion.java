package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.Format.shortNumber;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;

/**
 * What the last look into one placed minion told. Times are wall clock milliseconds.
 *
 * @param headed whether its stand was once seen with a head, so that a missing one means it is gone
 * @param fullAt when its own storage is full, 0 when unknown
 * @param perHour stored items an hour, 0 when unknown
 * @param coins what its hopper held, or {@link #NONE} without a hopper
 * @param coinRate coins an hour between two looks, 0 while unknown
 */
record PlacedMinion(Vec3 feet, String name, int tier, boolean headed, long readAt, long fullAt, double perHour,
                    Beside chest, long coins, double coinRate) {
    static final long NONE = -1;
    private static final double HOUR = 3_600_000;
    /** Someone else may have emptied it since, so the label turns grey. */
    static final long OLD = 7 * 24 * 3_600_000L;
    private static final long SOON = 3_600_000;
    /** Too short a time says little about a hopper. */
    private static final long MEASURED = 10 * 60_000;
    static final int PLAIN = 0xFFD8E2FF, WARN = 0xFFFFB454, FULL = 0xFFFF6B6B, GREY = 0xFF8A90A6;

    /**
     * The storage chest beside it.
     *
     * @param free free slots, {@link #NONE} without a chest, {@link #UNREAD} when nobody looked inside
     */
    record Beside(int free, int slots, long at) {
        static final int NONE = -1, UNREAD = -2;
        static final Beside NOTHING = new Beside(NONE, 0, 0), CLOSED = new Beside(UNREAD, 0, 0);

        boolean exists() { return free != NONE; }
        boolean unread() { return free == UNREAD; }
        /** After Collect All, which empties the chest too. */
        Beside emptied(long now) { return free < 0 ? this : new Beside(slots, slots, now); }
    }

    PlacedMinion with(Beside next) {
        return new PlacedMinion(feet, name, tier, headed, readAt, fullAt, perHour, next, coins, coinRate);
    }

    PlacedMinion withHead() {
        return new PlacedMinion(feet, name, tier, true, readAt, fullAt, perHour, chest, coins, coinRate);
    }

    /** Takes over what an earlier look at the same minion knew and this one cannot tell. */
    PlacedMinion after(PlacedMinion before) {
        if (before == null || !before.name.equals(name)) return this;
        double rate = before.tier == tier ? before.coinRate : 0;
        long since = readAt - before.readAt;
        if (coins != NONE && before.coins != NONE && before.tier == tier && coins > before.coins && since >= MEASURED)
            rate = (coins - before.coins) * HOUR / since;
        var beside = chest.unread() && before.chest.exists() ? before.chest : chest;
        // Found full: it has filled the chest since it was, not only since this look.
        long full = fullAt == readAt && before.tier == tier && before.fullAt > 0 ? Math.min(before.fullAt, fullAt) : fullAt;
        return new PlacedMinion(feet, name, tier, headed || before.headed, readAt, full, perHour, beside, coins, rate);
    }

    /** When minion and chest are full, or 0 when nothing tells. */
    long allFullAt() {
        if (fullAt == 0 || chest.free <= 0) return fullAt;
        return perHour <= 0 ? 0 : Math.max(fullAt, chest.at) + (long) (chest.free * 64 / perHour * HOUR);
    }

    String text(long now, boolean named) {
        String title = (named ? name.replaceFirst(" Minion$", "") + " " : "") + Format.roman(tier);
        String state = coins != NONE ? held(now) : storage(now);
        return state.isEmpty() ? title : title + " · " + state;
    }

    /** A hopper sells what no longer fits, so this minion never stops. */
    private String held(long now) {
        double more = coinRate * Math.max(0, now - readAt) / HOUR;
        if (coins + more < 1) return "";
        return more < 1 ? shortNumber(coins) + " coins" : "~" + shortNumber(coins + more) + " coins";
    }

    private String storage(long now) {
        long full = allFullAt();
        if (full == 0) return "";
        if (now >= full) return chest.unread() ? "maybe full" : "full";
        long minutes = (full - now + 59_999) / 60_000;
        String time = minutes < 60 ? minutes + "m" : minutes < 48 * 60 ? Math.round(minutes / 60.0) + "h"
                : Math.round(minutes / 1440.0) + "d";
        return "full in " + time + (chest.unread() ? "+" : "");
    }

    int color(long now) {
        if (now - readAt > OLD) return GREY;
        long full = allFullAt();
        if (coins != NONE || full == 0) return PLAIN;
        return now >= full ? chest.unread() ? WARN : FULL : full - now < SOON ? WARN : PLAIN;
    }

    String encode() {
        return String.join("|", feet.x() + " " + feet.y() + " " + feet.z(), name, String.valueOf(tier), headed ? "1" : "0",
                String.valueOf(readAt), String.valueOf(fullAt), String.valueOf(perHour),
                chest.free + " " + chest.slots + " " + chest.at, String.valueOf(coins), String.valueOf(coinRate));
    }

    static Optional<PlacedMinion> decode(String line) {
        String[] f = line.split("\\|", -1);
        if (f.length != 10) return Optional.empty();
        try {
            String[] at = f[0].split(" ", -1), box = f[7].split(" ", -1);
            var feet = new Vec3(finite(at[0]), finite(at[1]), finite(at[2]));
            int tier = Integer.parseInt(f[2]);
            long read = Long.parseLong(f[4]), full = Long.parseLong(f[5]), coins = Long.parseLong(f[8]);
            double rate = finite(f[6]), hourly = finite(f[9]);
            var chest = new Beside(Integer.parseInt(box[0]), Integer.parseInt(box[1]), Long.parseLong(box[2]));
            if (!MinionCodec.valid(f[1]) || tier < 1 || tier > 12 || read < 0 || full < 0 || coins < NONE || rate < 0
                    || hourly < 0 || chest.free < Beside.UNREAD || chest.free > 54 || chest.slots < 0
                    || chest.slots > 54 || chest.at < 0) return Optional.empty();
            return Optional.of(new PlacedMinion(feet, f[1], tier, f[3].equals("1"), read, full, rate, chest, coins, hourly));
        } catch (NumberFormatException | IndexOutOfBoundsException damaged) {
            return Optional.empty();
        }
    }

    private static double finite(String text) {
        double value = Double.parseDouble(text);
        if (!Double.isFinite(value)) throw new NumberFormatException(text);
        return value;
    }
}
