package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.api.text.ChatFilter.Effect.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.text.ChatDisplay.Line;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Inline;
import io.github.maltenn.skyblockultimate.core.text.ChatLayout;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChatMarkdownTest {
    private static final Markdown ALL = new Markdown(true, true, true);
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.chat_markdown.enabled", false);

    @ParameterizedTest
    @ValueSource(strings = {"plain", "2 * 3 * 4", "word**x**", "*x*word", "* x*", "**x **", "**x",
            "***", "****", "~~~", "<3", "o/", "¯\\_(ツ)_/¯", "_Steve_", "_player42_", "my_name_here",
            "https://host/**x**", "www.site.com/~*x*", "example.org/*x*", "**https://site.com**",
            "|| ||", "**one\ntwo**", "not~~this~~", "*a **b* c"})
    void literal(String text) {
        assertEquals(List.of(), ALL.parse(text, 0));
    }

    @Test
    void pairedOffsetsAndNesting() {
        var defaults = new Markdown(false, false, false);
        assertEquals(List.of(new Inline(0, 7, 3, BOLD), new Inline(0, 7, 3, ITALIC)),
                defaults.parse("***x***", 0));
        assertEquals(List.of(new Inline(0, 5, 2, BOLD), new Inline(6, 9, 1, ITALIC),
                new Inline(10, 15, 2, STRIKE)), defaults.parse("**x** *y* ~~z~~ __a__ _b_ ||c||", 0));
        assertEquals(List.of(new Inline(4, 7, 1, ITALIC), new Inline(0, 9, 2, BOLD)),
                ALL.parse("**a *b***", 0));
        assertEquals(List.of(new Inline(3, 8, 2, BOLD), new Inline(0, 9, 1, ITALIC)),
                ALL.parse("*a **b***", 0));
        assertEquals(List.of(new Inline(4, 7, 1, ITALIC), new Inline(0, 11, 2, BOLD)),
                ALL.parse("**a *b* c**", 0));
        assertEquals(List.of(new Inline(1, 6, 2, BOLD)), ALL.parse("(**x**)", 0));
        assertEquals(List.of(new Inline(0, 1, 0, REMOVE)), ALL.parse("\\**x**", 0));
        assertEquals(List.of(new Inline(0, 1, 0, REMOVE), new Inline(3, 4, 0, REMOVE)),
                ALL.parse("\\*x\\*", 0));
        assertEquals(List.of(new Inline(0, 6, 2, BOLD)), ALL.parse("**😀**", 0));
    }

    @Test
    void hostile() {
        String stars = "*".repeat(256);
        assertTimeout(Duration.ofSeconds(1), () -> {
            for (int i = 0; i < 1000; i++) assertTrue(ALL.parse(stars, 0).isEmpty());
        });
    }

    /** Whatever another player types: no error, nothing outside the message, only marks ever disappear. */
    @Test
    void oddMarkupNeverLosesWords() {
        var random = new java.util.Random(1088);
        String[] bits = {"*", "**", "***", "_", "__", "~~", "~", "||", "|", "\\", " ", "a", "b1", "😀", "\n", "(", "/", "www.x"};
        for (int i = 0; i < 200_000; i++) {
            var text = new StringBuilder();
            for (int n = random.nextInt(14); n >= 0; n--) text.append(bits[random.nextInt(bits.length)]);
            String line = "To Al: " + text;
            var runs = ALL.parse(text.toString(), 7);
            assertTrue(runs.stream().allMatch(run -> run.start() >= 7 && run.end() <= line.length()), line);
            var ink = ChatLayout.overlay(line.length(), runs, at -> false, at -> false);
            for (int at = 0; at < line.length(); at++) {
                if (ink[at].effects().contains(REMOVE)) assertTrue("*_~|\\".indexOf(line.charAt(at)) >= 0, line);
            }
        }
    }

    private static ReplayHarness start(Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        return game;
    }

    @Test
    void channelsOptionsAndRestart(@TempDir Path folder) {
        var game = start(folder);
        var display = game.services().chatDisplay();
        var settings = game.kernel().settings();
        var sample = new Line("Party > _Steve_: **x**", 0, 0);
        assertSame(Decision.KEEP, display.decorate(sample));
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        for (String prefix : List.of("Party > _Steve_", "Guild > [MVP+] infave [Em]", "Officer > Name [Officer]",
                "Co-op > nea89o", "From [VIP] Alex", "To Alex", "[266] ♫ [MVP+] lrg89", "[VIP+] Player1", "Player1")) {
            String text = prefix + ": **x**";
            assertEquals(List.of(new Inline(text.length() - 5, text.length(), 2, BOLD)),
                    display.decorate(new Line(text, 0, 0)).inline(), prefix);
        }
        for (String prefix : List.of("From stash", "[NPC] Jacob", "[BOSS] Maxor", "Server", "Guild > [NPC] Jacob"))
            assertSame(Decision.KEEP, display.decorate(new Line(prefix + ": **x**", 0, 0)), prefix);
        var line = new Line("To Alex: _x_ __y__ ||z||", 0, 0);
        assertSame(Decision.KEEP, display.decorate(line));
        settings.set(ChatMarkdown.UNDERSCORE, true);
        settings.set(ChatMarkdown.UNDERLINE, true);
        settings.set(ChatMarkdown.SPOILERS, true);
        var expected = List.of(new Inline(9, 12, 1, ITALIC), new Inline(13, 18, 2, UNDERLINE),
                new Inline(19, 24, 2, SPOILER));
        assertEquals(expected, display.decorate(line).inline());
        game.warp("mini2B", "dynamic", "Apple", "abc").ticks(25);
        assertEquals(expected, display.decorate(line).inline());
        assertTrue(game.alerts().isEmpty());
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        assertSame(Decision.KEEP, display.decorate(sample));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void senderLayoutAndDisplayMarksCompose(@TempDir Path folder) {
        var game = start(folder);
        var settings = game.kernel().settings();
        settings.set(ENABLED, true);
        settings.set(Setting.toggle("everyday.chat_format.enabled", false), true);
        game.kernel().features().refresh();
        settings.set(ChatFormat.PREVIEW, false);
        settings.set(ChatFormat.ORDER, "name, rank");
        settings.set(ChatFormat.PREFIX, "icon");
        settings.set(ChatFormat.TIME, "24h");
        String source = "Party > [MVP+] Name: **x**";
        var arrival = game.services().chatFilter().decide(source);
        String stored = ChatLayoutPlanTest.shown(source, arrival.layout());
        assertEquals("Party > Name [MVP+]: **x**", stored);
        var draw = game.services().chatDisplay().decorate(new Line(stored, 0, 1000, source));
        assertFalse(draw.layout().isEmpty());
        assertEquals("☻ ", draw.inserts().getLast().spans().getFirst().text());
        var ink = ChatLayout.overlay(stored.length(), draw.inline(), i -> false, i -> false);
        assertTrue(ink[stored.indexOf('x')].effects().contains(BOLD));
        assertTrue(ink[stored.indexOf('*')].effects().contains(REMOVE));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
