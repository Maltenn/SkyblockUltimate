package io.github.maltenn.skyblockultimate.core.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.data.ModRelease;
import io.github.maltenn.skyblockultimate.core.data.ModRelease.Channel;
import io.github.maltenn.skyblockultimate.core.update.UpdateCheck.State;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UpdateCheckTest {
    private static ModRelease release(String number, String mc, boolean important) {
        SemVer version = SemVer.parse(number);
        return new ModRelease(version, version.isPrerelease() ? Channel.BETA : Channel.STABLE,
                List.of(mc), LocalDate.of(2026, 12, 20), Optional.empty(), important);
    }

    private static final ModRelease FINAL = release("0.3.0", "26.4", false);
    private static final ModRelease BETA = release("0.3.0-beta.5", "26.4", true);
    private static final ModRelease OTHER = release("0.4.0", "26.5", false);

    private static UpdateCheck.Result check(String running, Channel channel, ModRelease... releases) {
        return UpdateCheck.evaluate(List.of(releases), SemVer.parse(running), "26.4", channel);
    }

    @Test
    void prefersCompatibleFinalAndIncludesSkippedFixes() {
        var result = check("0.3.0-beta.2", Channel.BETA, OTHER, FINAL, BETA);
        assertEquals(State.AVAILABLE, result.state());
        assertEquals(FINAL, result.latest().orElseThrow());
        assertEquals(2, result.count());
        assertTrue(result.important());
        assertEquals(State.AVAILABLE, check("0.3.0-beta.2", Channel.STABLE, FINAL).state());
    }

    @Test
    void otherVersionOnly() {
        var result = check("0.3.0", Channel.STABLE, FINAL, OTHER);
        assertEquals(State.OTHER_MINECRAFT, result.state());
        assertEquals(OTHER, result.latest().orElseThrow());
        assertEquals(0, result.count());
    }

    @Test
    void noOffer() {
        assertEquals(State.NO_INFO, check("0.3.0", Channel.STABLE).state());
        assertEquals(State.UP_TO_DATE, check("0.2.0", Channel.STABLE, BETA).state());
        assertEquals(State.UP_TO_DATE, check("0.3.0", Channel.BETA, BETA).state());
        assertEquals(State.UP_TO_DATE, check("0.3.0", Channel.STABLE, FINAL).state());
        assertEquals(State.AHEAD, check("0.3.1-beta.2", Channel.BETA, FINAL).state());
        assertEquals(State.AHEAD, check("0.4.0", Channel.STABLE, FINAL).state());
    }

    @Test
    void automaticChannelFollowsBuild() {
        assertEquals(Channel.BETA, UpdateCheck.channelFor("auto", BETA.version()));
        assertEquals(Channel.STABLE, UpdateCheck.channelFor("auto", FINAL.version()));
        assertEquals(Channel.STABLE, UpdateCheck.channelFor("stable", BETA.version()));
        assertEquals(Channel.BETA, UpdateCheck.channelFor("beta", FINAL.version()));
    }
}
