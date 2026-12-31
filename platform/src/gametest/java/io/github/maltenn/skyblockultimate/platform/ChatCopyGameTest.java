package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Effect;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Inline;
import io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Vector2f;

/** Chat lines from the server: copied by a real right click, folded into one line, and restyled in place. */
record ChatCopyGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                        BiConsumer<String, Boolean> check) {
    private static final Id OWNER = Id.of("test.chat_copy");
    private static final Setting<String> CONFIRM = Setting.choice("chat.copy.confirm", "hint", "hint", "chat", "off");
    private static final Setting<Boolean> MODIFIERS = Setting.toggle("chat.copy.modifiers", true);
    private static final Setting<Boolean> ENABLED = Setting.toggle("chat.copy.enabled", true);

    void run() {
        String clipboard = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
        try {
            copy();
            speaker();
            compact();
            inline();
            history();
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                for (var setting : List.of(CONFIRM, MODIFIERS, ENABLED)) mod.kernel().settings().clearOverride(setting);
                mod.kernel().features().refresh();
                c.gui.hud.getChat().clearMessages(false);
                c.keyboardHandler.setClipboard(clipboard);
            });
            context.waitTicks(3);
        }
    }

    private void copy() {
        clear();
        String words = "the quick brown fox jumps over the lazy dog and runs on to the next field ".repeat(3).strip();
        tell("{text:\"Copper kettle\",color:\"gold\",hover_event:{action:\"show_text\",value:\"Boils water\"}}", "Copper kettle");
        tell("{text:\"" + words + "\"}", "next field");
        context.setScreen(() -> new ChatScreen("", false));
        context.waitTicks(3);

        check.accept("a right click copies the message", clicked("Copper kettle", 0, false).equals("Copper kettle"));
        check.accept("Shift copies it with colours", clicked("Copper kettle", InputConstants.MOD_SHIFT, false).equals("§6Copper kettle"));
        String hover = clicked("Copper kettle", InputConstants.MOD_ALT, false);
        // Windows keeps its own line ends on the clipboard.
        check.accept("Alt adds the hover text \"" + hover.replace("\r", "\\r").replace("\n", "\\n") + "\"",
                hover.replace("\r\n", "\n").equals("Copper kettle\n\nBoils water"));
        String whole = clicked("the quick", 0, false);
        check.accept("a wrapped message is copied whole \"" + whole + "\" " + spot("the quick"), whole.equals(words));
        String line = clicked("the quick", InputConstants.MOD_CONTROL, false);
        check.accept("Ctrl copies the one line under the pointer \"" + line + "\"", !line.isEmpty() && line.length() < words.length()
                && words.startsWith(line));
        check.accept("a left click copies nothing", clicked("Copper kettle", 0, true).equals("untouched"));
        context.runOnClient(c -> c.keyboardHandler.setClipboard("untouched"));
        double[] end = context.computeOnClient(c -> new double[] {c.getWindow().getWidth() - 8, c.getWindow().getHeight() / 2.0});
        press(end[0], end[1], InputConstants.MOUSE_BUTTON_RIGHT);
        check.accept("a right click beside the chat copies nothing", clipboard().equals("untouched"));

        context.runOnClient(c -> {
            mod.kernel().settings().override(CONFIRM, "chat");
            mod.kernel().settings().override(MODIFIERS, false);
        });
        check.accept("without the keys Shift copies the plain message",
                clicked("Copper kettle", InputConstants.MOD_SHIFT, false).equals("Copper kettle"));
        check.accept("the copy is confirmed in chat", messages().stream().anyMatch(m -> m.getString().contains("Copied message")
                && hover(m).contains("Copper kettle")));
        context.waitTicks(3);
        context.takeScreenshot("sbu-chat-copy");
        context.runOnClient(c -> {
            mod.kernel().settings().override(ENABLED, false);
            mod.kernel().features().refresh();
        });
        context.waitTicks(3);
        check.accept("switched off, a right click copies nothing", clicked("the quick", 0, false).equals("untouched"));
        context.setScreen(() -> null);
        context.runOnClient(c -> {
            for (var setting : List.of(CONFIRM, MODIFIERS, ENABLED)) mod.kernel().settings().clearOverride(setting);
            mod.kernel().features().refresh();
        });
        context.waitTicks(3);
    }

    /** A click on the mod's name in front of its line opens the settings of the feature that wrote it. */
    private void speaker() {
        clear();
        context.runOnClient(c -> mod.services().alerts().forFeature(Id.of("chat.copy")).chat("Kettle ready"));
        context.waitTicks(3);
        check.accept("the line names its feature " + hover(messages().getFirst()),
                hover(messages().getFirst()).stream().anyMatch(text -> text.endsWith("Click for its settings")));
        context.setScreen(() -> new ChatScreen("", false));
        context.waitTicks(3);
        double[] at = place("Kettle ready");
        check.accept("the line is on screen", at != null);
        if (at == null) return;
        press(at[0], at[1], InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
        String opened = context.computeOnClient(c -> c.gui.screen() instanceof SettingsScreen settings
                ? String.valueOf(settings.page().memory().feature()) : String.valueOf(c.gui.screen()));
        check.accept("a click opens its settings: " + opened, opened.equals("chat.copy"));
        context.setScreen(() -> null);
        context.waitTicks(3);
    }

    /** Clicks the first shown line that has this text, and gives what is on the clipboard then. */
    private String clicked(String text, int modifier, boolean left) {
        return clicked(text, modifier, left, true);
    }

    private String clicked(String text, int modifier, boolean left, boolean again) {
        context.runOnClient(c -> c.keyboardHandler.setClipboard("untouched"));
        double[] at = place(text);
        check.accept("\"" + text + "\" is on screen", at != null);
        if (at == null) return "";
        if (modifier == 0) {
            press(at[0], at[1], left ? InputConstants.MOUSE_BUTTON_LEFT : InputConstants.MOUSE_BUTTON_RIGHT);
        } else {
            // The test's own mouse never says which keys are held, so this click goes to the screen as the game sends it.
            context.runOnClient(c -> c.gui.screen().mouseClicked(new MouseButtonEvent(at[0] / c.getWindow().getGuiScale(),
                    at[1] / c.getWindow().getGuiScale(), new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT, modifier)), false));
        }
        context.waitTick();
        String copied = clipboard();
        // Windows shares one clipboard: while another program holds it, a copy is lost. Then the click is made again.
        if (copied.equals("untouched") && !left && again) {
            context.waitTicks(10);
            return clicked(text, modifier, false, false);
        }
        return copied;
    }

    private void press(double x, double y, int button) {
        context.getInput().setCursorPos(x, y);
        context.waitTicks(2);
        context.getInput().pressMouse(button);
        context.waitTicks(2);
    }

    /** Where the game draws this text in the open chat, in window pixels, or null. */
    private double[] place(String text) {
        return context.computeOnClient(c -> {
            var found = new Finder(c.font, text);
            c.gui.hud.getChat().captureClickableText(found, c.getWindow().getGuiScaledHeight(), c.gui.hud.getGuiTicks(),
                    ChatComponent.DisplayMode.FOREGROUND);
            double scale = c.getWindow().getGuiScale();
            return found.at == null ? null : new double[] {found.at.x * scale, found.at.y * scale};
        });
    }

    /** What decides whether a click finds the text, for the report. */
    private String spot(String text) {
        double[] at = place(text);
        return context.computeOnClient(c -> (at == null ? "nowhere" : Math.round(at[0]) + "," + Math.round(at[1])) + " of "
                + c.getWindow().getWidth() + "x" + c.getWindow().getHeight() + " scale " + c.getWindow().getGuiScale() + " on " + c.gui.screen()
                + " lines " + ((ChatStyle.View) c.gui.hud.getChat()).sbu$lines().stream().map(l -> ChatStyle.plain(l.content())).toList());
    }

    private static final class Finder extends ActiveTextCollector.ClickableStyleFinder {
        private final Font font;
        private final String text;
        private Vector2f at;

        Finder(Font font, String text) {
            super(font, 0, 0);
            this.font = font;
            this.text = text;
        }

        @Override
        public void accept(TextAlignment alignment, int x, int y, Parameters params, FormattedCharSequence line) {
            if (at == null && ChatStyle.plain(line).contains(text)) {
                at = params.pose().transformPosition(alignment.calculateLeft(x, font, line) + 9f, y + 4f, new Vector2f());
            }
        }
    }

    /** Several server lines become one once the last has arrived, and only when nothing would be lost. */
    private void compact() {
        var shown = new ArrayList<String>();
        var filter = context.computeOnClient(c -> mod.services().chatFilter().add(OWNER, line -> switch (line) {
            case "Kettle three" -> Decision.compact(List.of("Kettle one", "Kettle two", "Kettle three"), "3 kettles");
            case "Pan two" -> Decision.compact(List.of("Pan one", "Pan two"), "2 pans", () -> shown.add("pans"));
            case "Pan three" -> Decision.compact(List.of("2 pans", "Pan three"), "3 pans", () -> shown.add("more"));
            default -> Decision.KEEP;
        }));
        try {
            clear();
            tell("{text:\"Before\"}", "Before");
            tell("{text:\"Kettle one\",color:\"red\"}", "Kettle one");
            tell("{text:\"Kettle two\"}", "Kettle two");
            tell("{text:\"Kettle three\"}", "3 kettles");
            check.accept("three lines are one, the line before stays " + plain(), plain().equals(List.of("3 kettles", "Before")));
            check.accept("hovering it shows the three", hover(messages().getFirst()).equals(List.of("Kettle one\nKettle two\nKettle three")));

            clear();
            tell("{text:\"Kettle one\"}", "Kettle one");
            tell("{text:\"Somebody else\"}", "Somebody else");
            tell("{text:\"Kettle two\"}", "Kettle two");
            tell("{text:\"Kettle three\"}", "Kettle three");
            check.accept("a line in between keeps them all " + plain(),
                    plain().equals(List.of("Kettle three", "Kettle two", "Somebody else", "Kettle one")));

            clear();
            tell("{text:\"Kettle one\"}", "Kettle one");
            tell("{text:\"Kettle two\",click_event:{action:\"run_command\",command:\"/help\"}}", "Kettle two");
            tell("{text:\"Kettle three\"}", "Kettle three");
            check.accept("a line to click is never folded away " + plain(), plain().equals(List.of("Kettle three", "Kettle two", "Kettle one")));

            clear();
            tell("{text:\"Pan one\",hover_event:{action:\"show_text\",value:\"Iron\"}}", "Pan one");
            tell("{text:\"Pan two\"}", "2 pans");
            check.accept("a hover text moves into the fold", hover(messages().getFirst()).equals(List.of("Pan one\nIron\nPan two")));
            // What the first fold left is not a server line any more, so the second counts on.
            tell("{text:\"Pan three\"}", "3 pans");
            check.accept("a fold grows and keeps every original " + plain(), plain().equals(List.of("3 pans"))
                    && hover(messages().getFirst()).equals(List.of("Pan one\nIron\nPan two\nPan three")));
            check.accept("the feature hears of each " + shown, shown.equals(List.of("pans", "more")));
        } finally {
            context.runOnClient(c -> filter.close());
        }
    }

    private void inline() {
        String text = "Tea **strong** _slow_ ~~cold~~ __now__ ||hidden cup|| (cut)end";
        var runs = List.of(run(text, "\\*\\*.+?\\*\\*", 2, Effect.BOLD), run(text, "(?<= )_[a-z]+_", 1, Effect.ITALIC),
                run(text, "~~.+?~~", 2, Effect.STRIKE), run(text, "__.+?__", 2, Effect.UNDERLINE),
                run(text, "\\|\\|.+?\\|\\|", 2, Effect.SPOILER), run(text, "\\(cut\\)", 0, Effect.REMOVE));
        var filter = context.computeOnClient(c -> mod.services().chatFilter().add(OWNER,
                line -> line.equals(text) ? Decision.inline(runs) : Decision.KEEP));
        try {
            clear();
            tell("{text:\"" + text + "\",color:\"aqua\"}", "Tea ");
            check.accept("the marks are gone and the spoiler covered " + plain(),
                    plain().equals(List.of("Tea strong slow cold now ██████████ end")));
            var line = messages().getFirst();
            check.accept("bold", style(line, "strong").isBold());
            check.accept("italic", style(line, "slow").isItalic());
            check.accept("struck through", style(line, "cold").isStrikethrough());
            check.accept("underlined", style(line, "now").isUnderlined());
            check.accept("plain text and colour stay", !style(line, "Tea").isBold() && style(line, "Tea").getColor() != null
                    && style(line, "Tea").getColor().equals(style(line, "strong").getColor()));
            check.accept("hovering shows the spoiler", hover(line).equals(List.of("hidden cup")));
            context.setScreen(() -> new ChatScreen("", false));
            context.waitTicks(5);
            context.takeScreenshot("sbu-chat-inline");
            check.accept("a copy does not give the spoiler away", clicked("Tea ", 0, false).equals("Tea strong slow cold now ██████████ end"));
            context.setScreen(() -> null);
        } finally {
            context.runOnClient(c -> filter.close());
        }
    }

    private static Inline run(String text, String regex, int trim, Effect effect) {
        var found = Pattern.compile(regex).matcher(text);
        if (!found.find()) throw new AssertionError(regex);
        return new Inline(found.start(), found.end(), trim, effect);
    }

    private void history() {
        clear();
        for (int i = 1; i <= 5; i++) tell("{text:\"Kept for later " + i + "\"}", "Kept for later " + i);
        clear(); // saves what was on screen
        long before = saved();
        check.accept("/sbu chat history counts the saved lines " + before, before >= 5);
        CommandsGameTest.answers(context, "chat history clear");
        check.accept("clearing them is confirmed", await("Saved chat deleted"));
        long after = saved();
        check.accept("and few are left " + after, after >= 0 && after < 4);
    }

    private long saved() {
        CommandsGameTest.answers(context, "chat history");
        await("saved on this PC");
        var found = Pattern.compile("(\\d+) chat messages saved").matcher(String.join("\n", plain()));
        return found.find() ? Long.parseLong(found.group(1)) : -1;
    }

    private void clear() {
        context.runOnClient(c -> c.gui.hud.getChat().clearMessages(false));
    }

    /** A line from the server; waits until it, or what it became, is in the chat. */
    private void tell(String json, String wait) {
        world.getServer().runCommand("tellraw @a " + json);
        check.accept("chat shows \"" + wait + "\" " + plain(), await(wait));
    }

    private boolean await(String text) {
        for (int i = 0; i < 60; i++) {
            if (plain().stream().anyMatch(m -> m.contains(text))) return true;
            context.waitTick();
        }
        return false;
    }

    private String clipboard() {
        return context.computeOnClient(c -> c.keyboardHandler.getClipboard());
    }

    /** Newest first. */
    private List<Component> messages() {
        return context.computeOnClient(c -> ((ChatStyle.View) c.gui.hud.getChat()).sbu$messages().stream().map(m -> m.content()).toList());
    }

    private List<String> plain() {
        return messages().stream().map(Component::getString).toList();
    }

    private static List<String> hover(Component message) {
        var texts = new ArrayList<String>();
        message.<Boolean>visitUnbounded((style, text) -> {
            if (style.getHoverEvent() instanceof HoverEvent.ShowText show && !texts.contains(show.value().getString())) {
                texts.add(show.value().getString());
            }
            return Optional.empty();
        }, Style.EMPTY);
        return texts;
    }

    private static Style style(Component message, String part) {
        return message.<Style>visitUnbounded((style, text) -> text.contains(part) ? Optional.of(style) : Optional.empty(), Style.EMPTY)
                .orElse(Style.EMPTY);
    }
}
