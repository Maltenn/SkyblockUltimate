package io.github.maltenn.skyblockultimate.domain.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.AreaChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** What the readers keep, forget and say again over a warp, a lobby and a disconnect. */
class WarpStateTest {
    private final Kernel kernel = new Kernel(List.of(), (owner, stage, error) -> fail(error));
    private final GameSession session = new GameSession(kernel,
            new ChatDispatcher(kernel.clientThread(), kernel.features()));
    private final SkyblockState state = kernel.services().get(SkyblockState.class);
    private final List<String> log = new ArrayList<>();

    WarpStateTest() {
        Id test = Id.of("test");
        var events = kernel.events();
        events.subscribe(test, PurseChanged.class, EventPriority.NORMAL, e -> log.add(e.previous() + ">" + e.current()));
        events.subscribe(test, AreaChanged.class, EventPriority.NORMAL, e -> log.add(e.previous().orElse("-") + ">" + e.current()));
        events.subscribe(test, ProfileChanged.class, EventPriority.NORMAL, e -> log.add(e.previous().orElse("-") + ">" + e.current()));
        events.subscribe(test, TabWidgetChanged.class, EventPriority.NORMAL,
                e -> log.add(e.name() + (e.widget().isPresent() ? "" : " gone")));
    }

    private void location(String server, String type, String mode) {
        session.accept(new Facts.Location(server, type, null, mode, null));
    }

    private void board(String title, String... lines) {
        session.accept(new Facts.Scoreboard(GameText.of(title), Arrays.stream(lines).map(GameText::of).toList()));
    }

    private void tab(String... lines) {
        session.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Arrays.stream(lines).map(GameText::of).toList()));
    }

    private void chat(String line) {
        session.accept(new Facts.Chat(GameText.of(line), false));
    }

    private List<String> logged() {
        List<String> copy = List.copyOf(log);
        log.clear();
        return copy;
    }

    @Test
    void aWarpKeepsThePurseAndNamesTheAreaAgain() {
        location("mini1A", "SKYBLOCK", "hub");
        board("SKYBLOCK", " ⏣ Village", "Purse: 423,085,776");
        board("SKYBLOCK", "Purse: 423,085,776 (+5)");
        assertEquals("Village", session.values().get(SkyblockValues.AREA).orElseThrow(), "a flicker is no change");
        assertEquals(List.of("->Village"), logged());
        location("mini13DV", "SKYBLOCK", "garden");
        assertTrue(session.values().get(SkyblockValues.AREA).isEmpty());
        board("SKYBLOCK", " ⏣ Village", "Purse: 5");
        assertEquals(List.of("423085776>5", "->Village"), logged());
        location("lobby3", "MAIN", null);
        board("Test");
        assertTrue(session.values().get(SkyblockValues.PURSE).isEmpty());
        location("mini1A", "SKYBLOCK", "hub");
        board("SKYBLOCK", "Purse: 7");
        assertEquals(List.of(), logged(), "the first purse after a lobby is no gain or loss");
    }

    @Test
    void aProfileThatChangesTakesItsIdWithIt() {
        String id = "691d6a3b-23ea-4541-80b5-771facc73b16";
        chat("You are playing on profile: Banana");
        chat("Profile ID: " + id);
        assertTrue(session.values().get(SkyblockValues.PROFILE).isEmpty(), "not on SkyBlock yet");
        location("mini1A", "SKYBLOCK", "hub");
        assertEquals("Banana", session.values().get(SkyblockValues.PROFILE).orElseThrow());
        assertEquals(id, session.values().get(SkyblockValues.PROFILE_ID).orElseThrow());
        chat("You are playing on profile: Banana");
        assertEquals(id, session.values().get(SkyblockValues.PROFILE_ID).orElseThrow());
        chat("You are playing on profile: Apple (Co-op)");
        assertTrue(session.values().get(SkyblockValues.PROFILE_ID).isEmpty(), "the id of the profile before is not this one's");
        assertEquals(List.of("->Banana", "Banana>Apple"), logged());
        session.accept(new Facts.Connection(false));
        location("mini1A", "SKYBLOCK", "hub");
        assertTrue(session.values().get(SkyblockValues.PROFILE).isEmpty(), "the next join may be another account");
    }

    @Test
    void aWidgetIsSaidWhenItChangesGoesOrMoves() {
        location("mini1A", "SKYBLOCK", "hub");
        tab("Info", "Pet:", " [Lvl 100] Bee", "", "Bank: 5");
        assertTrue(logged().contains("Pet"));
        tab("Info", "Pet:", " [Lvl 100] Bee", "", "Bank: 5");
        assertEquals(List.of(), logged());
        tab("Info", "Pet:", " [Lvl 85] Tiger", "", "Bank: 5");
        assertEquals(List.of("Pet"), logged());
        tab("Info", "Bank: 5", "", "Pet:", " [Lvl 85] Tiger");
        assertEquals(1, logged().size(), "the order is part of the list");
        location("mini13DV", "SKYBLOCK", "garden");
        tab("Info", "Bank: 5", "", "Pet:", " [Lvl 85] Tiger");
        assertTrue(!logged().isEmpty(), "the list of a new island is said once more");
        tab("Info", "Bank: 5");
        assertEquals(List.of("Pet gone"), logged());
        tab();
        assertTrue(state.tabList().widgets().isEmpty());
    }

    @Test
    void aMenuOfAnUnusualShapeIsReadAsItIs() {
        location("mini1A", "SKYBLOCK", "hub");
        session.accept(new Facts.MenuContents(1, List.of()));
        assertEquals(Optional.empty(), state.menu(), "contents without a menu");
        session.accept(new Facts.MenuOpened(1, GameText.of(""), 0));
        assertEquals(List.of(), state.menu().orElseThrow().items());
        session.accept(new Facts.MenuOpened(2, GameText.of("Pets"), 9));
        SlotItem odd = new SlotItem(200, "minecraft:stone", null, 0, GameText.EMPTY, List.of(GameText.EMPTY));
        session.accept(new Facts.MenuContents(2, List.of(odd, odd)));
        assertEquals(2, state.menu().orElseThrow().items().size());
        assertEquals("", state.menu().orElseThrow().item(200).orElseThrow().name());
        assertEquals(List.of("", ""), state.menuTooltip(200));
        session.accept(new Facts.Connection(false));
        assertEquals(Optional.empty(), state.menu());
        assertEquals(List.of(), state.menuTooltip(200));
    }
}
