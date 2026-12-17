package io.github.maltenn.skyblockultimate.domain.session;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.ArrayList;

class ConnectionSampleTest {
    @Test void scopedAndFresh() {
        var kernel = new Kernel(List.of(), (owner, stage, error) -> fail(error));
        var session = new GameSession(kernel, new ChatDispatcher(kernel.clientThread(), kernel.features()));
        var seen = new ArrayList<Boolean>();
        kernel.events().subscribe(Id.of("test"), ConnectionSample.class, EventPriority.NORMAL, n -> seen.add(n.fresh()));
        var n = new Facts.Network(42, 10, null, null, null, null, null, null, null, null, null, 5);
        session.accept(n);
        session.accept(new Facts.Connection(true));
        session.accept(new Facts.HypixelHello("PRODUCTION"));
        session.accept(n);
        for (String name : List.of("one", "one", "two")) {
            session.accept(new Facts.Location(name, "LOBBY", null, null, null));
            session.accept(n);
        }
        session.accept(new Facts.Connection(false));
        session.accept(n);
        assertEquals(List.of(true, true, false, true), seen);
    }
}
