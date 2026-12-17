package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.features.everyday.GriffinJudge.Stage;
import io.github.maltenn.skyblockultimate.features.everyday.GriffinJudge.Verdict;

/** Pet changes and the first actual dig can start grace even while a spade stays selected. */
final class WarnGate {
    private Verdict previous = Verdict.IDLE;
    private Stage previousStage = Stage.IDLE;
    private Long warned;
    private long since;

    void graceFrom(long nowMillis) {
        since = nowMillis;
    }

    void reset() {
        previous = Verdict.IDLE;
        previousStage = Stage.IDLE;
        warned = null;
    }

    boolean alert(Verdict verdict, Stage stage, boolean warnOnReady, long grace, long cooldown, long nowMillis) {
        if (previousStage == Stage.READY && stage == Stage.DIGGING && warned == null) graceFrom(nowMillis);
        previousStage = stage;
        if (verdict != previous) {
            previous = verdict;
            warned = null;
            since = nowMillis;
        }
        if (!verdict.bad() || stage == Stage.IDLE || (stage == Stage.READY && !warnOnReady)) return false;
        if (nowMillis - since < grace * 1000 || (warned != null && nowMillis - warned < cooldown * 1000)) {
            return false;
        }
        warned = nowMillis;
        return true;
    }
}
