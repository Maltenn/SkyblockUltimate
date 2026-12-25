package io.github.maltenn.skyblockultimate.features.garden;

/** How the contest you farmed in went, told once when it is over. Survives a warp within the contest. */
final class ContestEnd {
    /** A glance at a contest is no result worth a line. */
    private static final int LEAST_SECONDS = 30;
    /** Coming back later than this, the end is old news. */
    private static final int LATEST_SECONDS = 60;

    record Result(String crop, long count, String bracket, double speed) {}

    private long end;
    private String crop = "";
    private long count;
    private String bracket = "";
    private long seconds;
    private double blocks;

    /** Called once a second while a contest runs. */
    void note(ContestPaceState.Live live, long now, double blocksPerSecond) {
        long ends = now + live.seconds();
        if (!crop.equals(live.crop()) || Math.abs(ends - end) > 90) {
            crop = live.crop();
            count = seconds = 0;
            blocks = 0;
            bracket = "";
        }
        end = ends;
        count = Math.max(count, live.count());
        if (live.word() != null) bracket = live.word().title();
        if (blocksPerSecond > 0) {
            seconds++;
            blocks += blocksPerSecond;
        }
    }

    /** The result right after the end, once. */
    Result over(long now) {
        if (crop.isEmpty() || now < end) return null;
        var result = now - end <= LATEST_SECONDS && seconds >= LEAST_SECONDS && count > 0
                ? new Result(crop, count, bracket, Math.round(blocks / seconds * 10) / 10.0) : null;
        crop = "";
        return result;
    }
}
