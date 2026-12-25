package io.github.maltenn.skyblockultimate.platform.capture;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Gap;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Kept;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Own;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.hud.SidebarLineRegistry;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.domain.sidebar.SidebarParser;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SidebarLinesHookTest {
    private final Scoreboard board = new Scoreboard();
    private final net.minecraft.world.scores.Objective objective = board.addObjective("sb", ObjectiveCriteria.DUMMY,
            Component.literal("SKYBLOCK"), ObjectiveCriteria.RenderType.INTEGER, false, null);
    private final ClientThread thread = new ClientThread();
    private SidebarLineRegistry lines;
    private boolean skyblock = true;

    @BeforeEach void install() {
        SidebarLinesHook.clock = System::nanoTime;
        thread.bindToCurrentThread();
        lines = new SidebarLineRegistry(thread, (id, phase, error) -> {}, new ValueRegistry(thread));
        var patterns = new PatternCatalog();
        io.github.maltenn.skyblockultimate.domain.sidebar.SidebarPatterns.register(patterns);
        SidebarLinesHook.install(lines, new SidebarParser(patterns), () -> skyblock);
    }

    /** As Hypixel sends a line: a filler name whose team carries the text. */
    private PlayerScoreEntry line(int score, String prefix, String suffix) {
        PlayerTeam team = board.addPlayerTeam("team_" + score);
        team.setPlayerPrefix(Component.literal(prefix));
        team.setPlayerSuffix(Component.literal(suffix));
        String owner = "§" + Integer.toHexString(score % 16);
        board.addPlayerToTeam(owner, team);
        return new PlayerScoreEntry(owner, score, null, BlankFormat.INSTANCE);
    }

    private List<PlayerScoreEntry> served() {
        return List.of(line(2, "Bits: ", "§b250"), line(3, "Purse: ", "§61,234"), line(1, "www.hypixel.", "net"));
    }

    private Collection<PlayerScoreEntry> drawn(Collection<PlayerScoreEntry> served) {
        var result = new ArrayList<Collection<PlayerScoreEntry>>();
        DisplayMaskHook.drawSidebar(() -> result.add(SidebarLinesHook.arrange(board, objective, served)));
        return result.getFirst();
    }

    private String text(PlayerScoreEntry entry) {
        return GameTexts.of(PlayerTeam.formatNameForTeam(board.getPlayersTeam(entry.owner()), entry.ownerName())).plain();
    }

    @Test void onlyTheDrawnScoreboardChanges() {
        var served = served();
        assertSame(served, drawn(served), "nothing asked for");
        lines.arrange(Id.of("test"), read -> {
            assertEquals(List.of("purse", "bits", "footer"), read.kinds());
            return List.of(new Kept(1), new Own("§aBank: 5"), new Gap(), new Kept(0));
        });
        assertSame(served, SidebarLinesHook.arrange(board, objective, served), "capture reads the server's lines");
        SidebarLinesHook.clock = () -> 0;
        var rows = List.copyOf(drawn(served));
        assertEquals(List.of(4, 3, 2, 1), rows.stream().map(PlayerScoreEntry::value).toList());
        assertEquals(List.of("Bits: 250", "Bank: 5", "", "Purse: 1,234"), rows.stream().map(this::text).toList());
        assertEquals(ChatFormatting.GREEN, ChatFormatting.getByCode('a'));
        assertEquals(net.minecraft.network.chat.TextColor.fromLegacyFormat(ChatFormatting.GREEN),
                rows.get(1).ownerName().getSiblings().getFirst().getStyle().getColor());
        assertTrue(rows.stream().allMatch(row -> row.numberFormatOverride() == BlankFormat.INSTANCE), "no red numbers");
        assertSame(rows.getFirst(), List.copyOf(drawn(served)).getFirst(), "kept for a tick");
    }

    @Test void otherScoreboardsAndFailuresStayAsSent() {
        lines.arrange(Id.of("test"), read -> List.of(new Kept(0), new Kept(0)));
        var served = served();
        assertSame(served, drawn(served), "a line used twice");
        install();
        lines.arrange(Id.of("test"), read -> List.of());
        var kills = List.of(line(40, "Alice", ""), line(3, "Bob", ""));
        assertSame(kills, drawn(kills), "scores that count something");
        install();
        lines.arrange(Id.of("test"), read -> List.of());
        skyblock = false;
        assertSame(served, drawn(served), "outside SkyBlock");
        skyblock = true;
        assertTrue(drawn(served).isEmpty());
    }
}
