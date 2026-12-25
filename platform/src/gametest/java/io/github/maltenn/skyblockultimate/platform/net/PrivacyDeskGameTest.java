package io.github.maltenn.skyblockultimate.platform.net;

import java.net.URI;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** What {@code /sbu privacy} says once there is a service. Its address leads nowhere, and nothing connects to it. */
public final class PrivacyDeskGameTest {
    private static final String PLACE = "https://online.invalid";

    private PrivacyDeskGameTest() {
    }

    public static void run(ClientGameTestContext context, BiConsumer<String, Boolean> check) {
        context.runOnClient(c -> {
            var said = new ArrayList<String>();
            var connections = new AtomicInteger();
            var backend = new BackendClient(Optional.of(URI.create(PLACE)), address -> {
                connections.incrementAndGet();
                throw new IllegalStateException("The game test connects to nothing");
            }, null, InstantSource.system(), said::add);
            var agreed = new ArrayList<String>();
            var desk = new PrivacyDesk(backend, Path.of("sbu-gametest-privacy"), InstantSource.system(), said::add, place -> {
                agreed.add(place);
                backend.agreed(place);
            }, () -> { });
            desk.overview();
            check.accept("switched off, the overview says so and asks for nothing " + said, has(said, "Online features: off.")
                    && has(said, PLACE) && !has(said, "privacy agree"));
            var on = backend.start(listings -> { });
            try {
                said.clear();
                desk.overview();
                check.accept("switched on, it says who gets what and how to agree", has(said, "on, not agreed yet") && has(said, PLACE)
                        && has(said, "Nothing is sent until you agree: /sbu privacy agree") && has(said, "export, delete or leaderboard"));
                said.clear();
                desk.export();
                check.accept("before that a request stays here " + said, has(said, "Nothing sent."));
                said.clear();
                desk.agree();
                check.accept("agreeing is to that address only " + said, agreed.equals(List.of(PLACE)) && has(said, "Agreed."));
                said.clear();
                desk.agree();
                desk.overview();
                check.accept("agreed once, it asks no more " + said, agreed.size() == 1 && has(said, "Online features: on.")
                        && !has(said, "until you agree"));
            } finally {
                on.close();
                backend.shutdown();
            }
            check.accept("nothing was sent", connections.get() == 0);
        });
    }

    private static boolean has(List<String> lines, String part) {
        return lines.stream().anyMatch(line -> line.contains(part));
    }
}
