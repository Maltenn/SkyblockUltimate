package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The Compass and Star Cult rows in every state, also while a value is still missing. */
class MiningHudRowsTest {
    private final Map<ValueKey<?>, Object> data = new HashMap<>();
    private final ValueReader reader = new ValueReader() {
        @Override public <T> Optional<T> get(ValueKey<T> key) {
            return Optional.ofNullable(key.type().cast(data.get(key)));
        }
    };

    private void shows(Element... rows) {
        assertEquals(rows.length == 0 ? Element.EMPTY : Ui.card(Element.EMPTY, List.of(rows)), MiningHud.content(reader));
    }

    private void now(Element... rows) {
        assertEquals(rows.length == 0 ? Element.EMPTY : Ui.card(Element.EMPTY, List.of(rows)), MiningHud.now(reader));
    }

    @Test
    void lobbyDay() {
        data.put(HollowsLobby.DAY, 12L);
        shows();
        data.put(HollowsLobby.CLOSES, 460L);
        shows(Ui.row("Lobby day 12", ""));
        data.put(HollowsLobby.DAY, 18L);
        data.put(HollowsLobby.CLOSES, 327L);
        shows(Ui.row("Lobby day 18", "Locks in ~7m"));
        data.put(HollowsLobby.DAY, 32L);
        data.put(HollowsLobby.CLOSES, 50L);
        shows(Ui.row("Lobby day 32", "Locked · ~50m max"));
        data.put(HollowsLobby.DAY, 35L);
        data.put(HollowsLobby.CLOSES, 0L);
        shows(Ui.row("Lobby day 35", "Closing"));
    }

    @Test
    void compass() {
        now();
        data.put(WishingCompass.STATE, "idle");
        data.put(WishingCompass.HINT, "Trail lost");
        now();
        data.put(WishingCompass.STATE, "need_second");
        now(Ui.row("Compass", "Trail lost", Tone.WARNING));
        data.put(WishingCompass.HINT, "Following the trail");
        now(Ui.row("Compass", "Following the trail"));
        data.remove(WishingCompass.HINT);
        now(Ui.row("Compass", "Following the trail"));
        data.put(WishingCompass.STATE, "solved");
        data.put(WishingCompass.TARGET, "Mines of Divan");
        data.put(WishingCompass.DISTANCE, 142L);
        data.put(WishingCompass.ERROR, 3.6);
        now(Ui.row("Compass", "Mines of Divan · 142 m · ±4 m", Tone.SUCCESS));
        // A failed later try leaves its hint behind. The answer still counts.
        data.put(WishingCompass.HINT, "Trail lost");
        now(Ui.row("Compass", "Mines of Divan · 142 m · ±4 m", Tone.SUCCESS));
    }

    @Test
    void starCult() {
        data.put(MiningDailies.CULT_ACTIVE, true);
        data.put(MiningDailies.CULT_SECONDS, 65L);
        shows();
        data.put(MiningDailies.CULT_SHOW, false);
        shows();
        data.put(MiningDailies.CULT_SHOW, true);
        shows(Ui.row("Star Cult", "now · 1m 5s left", Tone.SUCCESS));
        data.put(MiningDailies.CULT_ACTIVE, false);
        shows(Ui.row("Star Cult", "in 1m 5s"));
        data.put(MiningDailies.CULT_SECONDS, 3600L);
        shows(Ui.row("Star Cult", "in 1h"));
    }

    @Test
    void theCultFollowsTheCommissions() {
        data.put(MiningDailies.CULT_SHOW, true);
        data.put(MiningDailies.CULT_SECONDS, 9L);
        data.put(Commissions.LIST, "Goblin Slayer: 40%");
        shows(Ui.row("Goblin Slayer", "40%"),
                Ui.row("Star Cult", "in 9s"));
    }
}
