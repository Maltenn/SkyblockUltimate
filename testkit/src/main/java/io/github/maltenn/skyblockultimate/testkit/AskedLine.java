package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;

/** A line the player asked for, as /sbu line leads one, for tests of guides without the world module. Survives warps. */
public final class AskedLine implements AutoCloseable {
    private final GuideLines.Line line;
    private boolean on;

    public AskedLine(ReplayHarness game) {
        line = game.kernel().services().get(GuideLines.class).join(Id.of("test.asked"), GuideLines.Rank.ASKED,
                () -> set(on));
    }

    public void set(boolean on) {
        this.on = on;
        if (on) line.lead(true);
        else line.rest();
    }

    /** Whether it is drawn now. */
    public boolean leads() { return line.leads(); }

    @Override public void close() { line.close(); }
}
