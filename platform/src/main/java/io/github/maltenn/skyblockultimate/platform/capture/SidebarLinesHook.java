package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Gap;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Kept;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Own;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Row;
import io.github.maltenn.skyblockultimate.core.hud.SidebarLineRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.sidebar.SidebarParser;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.slf4j.LoggerFactory;

/**
 * Hands the scoreboard its lines in the player's order while it is drawn. Capture reads the scoreboard outside of
 * that, so every reader keeps the server's lines.
 */
public final class SidebarLinesHook {
    /** The mixin is in. */
    public interface Applied {}

    /** A game tick: the server's lines cannot change more often, and the game asks every frame. */
    private static final long KEEP_NANOS = 50_000_000L;

    private static SidebarLineRegistry registry;
    private static SidebarParser parser;
    private static BooleanSupplier skyblock;
    private static boolean failed;
    private static Objective keptFor;
    private static Collection<PlayerScoreEntry> kept;
    private static long keptAt;

    private SidebarLinesHook() {}

    public static void install(SidebarLineRegistry lines, SidebarParser reader, BooleanSupplier onSkyblock) {
        registry = lines;
        parser = reader;
        skyblock = onSkyblock;
        failed = false;
        kept = null;
        lines.setAvailable(Applied.class.isAssignableFrom(Scoreboard.class)
                && DisplayMaskHook.Sidebar.class.isAssignableFrom(Hud.class));
    }

    public static boolean enabled() {
        return registry != null && !registry.isEmpty() && !failed;
    }

    /** The lines as they are drawn, for whoever measures the scoreboard. */
    public static Collection<PlayerScoreEntry> drawn(Scoreboard scoreboard, Objective objective) {
        if (!enabled()) return scoreboard.listPlayerScores(objective);
        var lines = new ArrayList<PlayerScoreEntry>();
        DisplayMaskHook.drawSidebar(() -> lines.addAll(scoreboard.listPlayerScores(objective)));
        return lines;
    }

    /** The time, which a test stops. */
    static java.util.function.LongSupplier clock = System::nanoTime;

    public static Collection<PlayerScoreEntry> arrange(Scoreboard scoreboard, Objective objective,
            Collection<PlayerScoreEntry> scores) {
        if (!DisplayMaskHook.sidebar() || !enabled() || !skyblock.getAsBoolean()) {
            return scores;
        }
        long now = clock.getAsLong();
        if (kept == null || keptFor != objective || now - keptAt >= KEEP_NANOS) {
            kept = arranged(scoreboard, objective, scores);
            keptFor = objective;
            keptAt = now;
        }
        return kept;
    }

    static Collection<PlayerScoreEntry> arranged(Scoreboard scoreboard, Objective objective,
            Collection<PlayerScoreEntry> scores) {
        try {
            List<PlayerScoreEntry> entries = scores.stream().filter(entry -> !entry.isHidden())
                    .sorted(GameCapture.SIDEBAR_ORDER).limit(GameCapture.MAX_SIDEBAR_LINES).toList();
            // Hypixel's scores only order the lines. Where they count something, nothing is moved.
            if (entries.isEmpty() || entries.stream().anyMatch(entry -> entry.value() < 0 || entry.value() > 15)
                    || entries.stream().map(PlayerScoreEntry::value).distinct().count() != entries.size()) {
                return scores;
            }
            // The server's words, before Streamer mode and text replacements.
            List<GameText> texts = DisplayMaskHook.plainly(() -> entries.stream().map(entry -> GameTexts.of(
                    PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(entry.owner()), entry.ownerName()))).toList());
            var board = parser.parse(new Facts.Scoreboard(GameTexts.of(objective.getDisplayName()), texts)).sidebar();
            return registry.rows(board).<Collection<PlayerScoreEntry>>map(rows -> entries(entries, rows)).orElse(scores);
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Scoreboard lines are off for this session", e);
            return scores;
        }
    }

    private static List<PlayerScoreEntry> entries(List<PlayerScoreEntry> served, List<Row> rows) {
        List<PlayerScoreEntry> result = new ArrayList<>();
        var format = served.getFirst().numberFormatOverride();
        int score = rows.size();
        for (Row row : rows) {
            result.add(switch (row) {
                case Kept(int index) -> {
                    PlayerScoreEntry entry = served.get(index);
                    yield new PlayerScoreEntry(entry.owner(), score, entry.display(), entry.numberFormatOverride());
                }
                case Own(String text) -> new PlayerScoreEntry("sbu.own." + score, score, component(text), format);
                case Gap() -> new PlayerScoreEntry("sbu.gap." + score, score, Component.empty(), format);
            });
            score--;
        }
        return List.copyOf(result);
    }

    private static Component component(String text) {
        var texts = new ArrayList<String>();
        var styles = new ArrayList<Style>();
        ChatFilterHook.splitLegacy(Style.EMPTY, text, texts, styles);
        var line = Component.empty();
        for (int i = 0; i < texts.size(); i++) {
            line.append(Component.literal(texts.get(i)).setStyle(styles.get(i)));
        }
        return line;
    }

    public static String status() {
        return "Scoreboard lines: " + (failed ? "failed" : enabled() ? "changed" : "as sent")
                + (registry.available() ? "" : ", hook missing");
    }
}
