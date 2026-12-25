package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.ui.EditList.Entry;
import io.github.maltenn.skyblockultimate.api.ui.ListEditor;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Hides, moves and adds lines on the scoreboard. Until the player changes something, it does nothing. */
@RegisterFeature(id = "everyday.scoreboard_lines")
public final class ScoreboardLines implements Feature, ModCommands.Command {
    private static final String HELP = "/sbu scoreboard | list | hide/show <line> | add <text> | remove <n> | reset";
    public static final Setting<String> LINES = Setting.text("everyday.scoreboard_lines.lines", "").main();

    private Settings settings;
    private SidebarLines lines;
    private ListEditor editor;
    private ScoreboardList list;
    private FeatureContext context;
    private ScoreboardBook book;
    private Subscription arranging;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        lines = context.service(SidebarLines.class);
        editor = context.service(ListEditor.class);
        list = new ScoreboardList(settings, context.service(SkyblockState.class), lines, context.service(DisplayMasks.class));
        context.own(settings.onChange(LINES, _ -> rebuild()));
        context.own(() -> {
            if (arranging != null) arranging.close();
        });
        context.own(context.service(ModCommands.class).add(context.featureId(), "scoreboard", this));
        rebuild();
    }

    private void rebuild() {
        book = new ScoreboardBook(settings.get(LINES));
        if (book.isEmpty()) {
            if (arranging != null) arranging.close();
            arranging = null;
        } else if (arranging == null) {
            arranging = lines.arrange(context.featureId(), board -> ScoreboardPlan.rows(board, book, lines::fill));
        }
    }

    @Override
    public List<String> suggest(String typed) {
        var all = new ArrayList<>(List.of("edit", "list", "add ", "reset"));
        ScoreboardList.READY.keySet().forEach(name -> all.add("add " + name));
        for (Entry entry : list.entries()) {
            if (entry.id().startsWith("#")) all.add("remove " + entry.id().substring(1));
            else all.add((entry.on() ? "hide " : "show ") + entry.id());
        }
        return all;
    }

    @Override
    public String run(String input) {
        String[] words = input.split(" ", 2);
        String rest = words.length < 2 ? "" : words[1].strip();
        if (!lines.available() && !words[0].equals("reset")) {
            throw new IllegalArgumentException("The scoreboard cannot be changed in this version of the game");
        }
        switch (words[0]) {
            case "", "edit" -> {
                if (!editor.open(list)) throw new IllegalArgumentException("The editor cannot open here");
                return "";
            }
            case "list" -> {
                return list.entries().stream().map(entry -> entry.id() + " · " + entry.name() + (entry.on() ? "" : " (hidden)"))
                        .collect(Collectors.joining("\n", "Scoreboard lines\n", ""));
            }
            case "hide", "show" -> {
                String id = rest.toLowerCase(Locale.ROOT).replace(' ', '_');
                Entry entry = list.entries().stream().filter(e -> e.id().equals(id)).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("No such line, see /sbu scoreboard list"));
                boolean show = words[0].equals("show");
                list.set(id, "on", Boolean.toString(show));
                return entry.name() + (show ? " shows" : " is hidden");
            }
            case "add" -> {
                String text = ScoreboardList.line(rest);
                String id = list.add(Map.of("text", text));
                boolean waits = lines.fill(text).isEmpty();
                return "Added line " + id.substring(1) + (waits ? ". It shows once it has a value, see /sbu values" : "");
            }
            case "remove" -> {
                String id = "#" + rest;
                if (!book.own.containsKey(id)) throw new IllegalArgumentException("No line " + rest + " of yours");
                list.remove(id);
                return "Removed line " + rest;
            }
            case "reset" -> {
                // What the player wrote cannot be brought back, so it takes a second command.
                if (!book.own.isEmpty() && !rest.equals("confirm")) {
                    return "This deletes the lines you added. To do it: /sbu scoreboard reset confirm";
                }
                settings.set(LINES, "");
                return "The scoreboard is as the server sends it";
            }
            default -> throw new IllegalArgumentException(HELP);
        }
    }
}
