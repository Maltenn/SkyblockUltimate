package io.github.maltenn.skyblockultimate.domain.session;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.FactCodec;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class HeartbeatFactTest {
    @Test
    void recordingFormat() {
        var line = "{\"tick\":7,\"type\":\"heartbeat\",\"fact\":{\"count\":41,\"atMillis\":5123456}}";
        var fact = new TimedFact(7, new Facts.Heartbeat(41, 5123456));
        assertEquals(fact, FactCodec.decode(line));
        assertEquals(line, FactCodec.encode(fact));
    }

    @Test
    void reachesFeaturesInOrderWithChatOnHypixelOnly() {
        var kernel = new Kernel(List.of(), (owner, stage, error) -> fail(error));
        var session = new GameSession(kernel, new ChatDispatcher(kernel.clientThread(), kernel.features()));
        var seen = new ArrayList<String>();
        kernel.events().subscribe(Id.of("test"), ServerHeartbeat.class, EventPriority.NORMAL,
                b -> seen.add(b.count() + "@" + b.atMillis()));
        kernel.events().subscribe(Id.of("test"), ChatReceived.class, EventPriority.NORMAL, c -> seen.add("chat"));
        session.accept(new Facts.Heartbeat(1, 50));
        session.accept(new Facts.HypixelHello("PRODUCTION"));
        session.accept(new Facts.Heartbeat(2, 100));
        session.accept(new Facts.Chat(GameText.of("hi"), false));
        session.accept(new Facts.Heartbeat(3, 150));
        session.accept(new Facts.Connection(false));
        session.accept(new Facts.Heartbeat(4, 200));
        assertEquals(List.of("2@100", "chat", "3@150"), seen);
    }
}
