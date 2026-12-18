package io.github.maltenn.skyblockultimate.features.garden;

import java.util.OptionalLong;

final class VacuumNotice {
    private final long earliest;
    private boolean sent;
    private boolean pending;

    VacuumNotice(long arrivalMillis) {
        earliest = arrivalMillis + 5000;
    }

    boolean pending() {
        return pending;
    }

    static boolean ready(long pests, PestBonus bonus, long goal) {
        return pests >= goal && bonus.state() == PestBonus.State.INACTIVE;
    }

    boolean check(OptionalLong pests, PestBonus bonus, long goal, long now) {
        if (bonus.state() == PestBonus.State.ACTIVE || (pests.isPresent() && pests.getAsLong() < goal)) {
            sent = false;
        }
        boolean due = !sent && pests.isPresent() && ready(pests.getAsLong(), bonus, goal);
        pending = due && now < earliest;
        if (!due || pending) return false;
        sent = true;
        return true;
    }
}
