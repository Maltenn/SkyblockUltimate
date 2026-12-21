package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.features.garden.FarmStartBook.Farm;
import io.github.maltenn.skyblockultimate.features.garden.FarmStartBook.Start;
import io.github.maltenn.skyblockultimate.features.garden.FarmStartBook.Stop;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;

/** Only counted breaks advance the stop. Samples detect interruptions, never move it. */
final class FarmStartRun {
    static final int TELEPORT_BLOCKS = 12;
    record Result(Farm farm, Start start, Stop stop, String reason) {}

    final Farm farm;
    final Start start;
    private Vec3 last;
    private Vec3 sampled;
    private long lastTime;
    private long blocks;
    private long awaySince = -1;

    FarmStartRun(Farm farm, Vec3 feet, Optional<Look> look, long now) {
        this.farm = farm;
        sampled = feet;
        start = new Start(block(feet), look, now);
        hit(feet, now);
    }

    static Vec3 block(Vec3 feet) {
        return new Vec3(Math.floor(feet.x()), Math.floor(feet.y()), Math.floor(feet.z()));
    }

    void hit(Vec3 feet, long now) {
        last = feet;
        lastTime = now;
        blocks++;
    }

    void tool(String crop, long now) {
        if (farm.crop().equals(crop)) awaySince = -1;
        else if (awaySince < 0) awaySince = now;
    }

    String change(Farm next, long now, long gap) {
        String reason = timeout(now, gap);
        if (reason != null) return reason;
        if (!farm.crop().equals(next.crop())) return "crop";
        return farm.equals(next) ? null : "plot";
    }

    private String timeout(long now, long gap) {
        if (awaySince >= 0 && now - awaySince > gap) return "tool";
        return now - lastTime >= gap ? "gap" : null;
    }

    String sample(Vec3 feet, long now, long gap) {
        Vec3 previous = sampled;
        sampled = feet;
        if (feet != null && previous != null && previous.distanceTo(feet) > TELEPORT_BLOCKS) return "teleport";
        return timeout(now, gap);
    }

    Optional<Result> finish(String reason, long minimum) {
        if (blocks < minimum) return Optional.empty();
        return Optional.of(new Result(farm, start, new Stop(block(last), lastTime, blocks), reason));
    }
}
