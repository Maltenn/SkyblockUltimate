package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RouteDeskTest {
    private Instant now = Instant.EPOCH;

    @Test
    void independentWindowsKeepOnlyLatestPendingLine() {
        List<String> sent = new ArrayList<>();
        var desk = new RouteDesk(() -> now, (id, delivery) -> sent.add(id + " " + delivery.text()));
        desk.route("heals", "toast", "1");
        assertEquals(List.of("heals 1"), sent);
        desk.route("heals", "toast", "2");
        desk.route("heals", "toast", "3");
        desk.route("logins", "action_bar", "Bob");
        now = now.plusMillis(999);
        desk.flush();
        assertEquals(List.of("heals 1", "logins Bob"), sent);
        now = now.plusMillis(1);
        desk.flush();
        desk.flush();
        assertEquals(List.of("heals 1", "logins Bob", "heals 3  ×2"), sent);
        assertEquals(4, desk.routed());
    }
}
