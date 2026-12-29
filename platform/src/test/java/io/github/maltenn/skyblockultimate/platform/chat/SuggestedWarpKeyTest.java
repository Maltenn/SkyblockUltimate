package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SuggestedWarpKeyTest {
    @Test
    void sendsOneKnownWarpAndNothingElse() {
        assertEquals(Optional.of("warp basecamp"), SuggestedWarpKey.command("basecamp"));
        assertEquals(Optional.empty(), SuggestedWarpKey.command("nowhere at all"));
        assertEquals(Optional.empty(), SuggestedWarpKey.command(""));
    }

    @Test
    void theNextBurrowComesFirstAndHereIsNoWarp() {
        Map<String, String> known = new HashMap<>();
        var values = new ValueReader() {
            @Override
            public <T> Optional<T> get(ValueKey<T> key) {
                return get(key.id()).map(key.type()::cast);
            }

            @Override
            public Optional<Object> get(Id id) {
                return Optional.ofNullable(known.get(id.value()));
            }
        };
        assertEquals(Optional.empty(), SuggestedWarpKey.suggested(values));
        known.put("world.warp_suggestion", "crypt");
        known.put("diana.cast_from", "here");
        assertEquals(Optional.of("warp crypt"), SuggestedWarpKey.suggested(values));
        known.put("diana.cast_from", "castle");
        assertEquals(Optional.of("warp castle"), SuggestedWarpKey.suggested(values));
        known.put("diana.route_warp", "da");
        assertEquals(Optional.of("warp da"), SuggestedWarpKey.suggested(values));
    }
}
