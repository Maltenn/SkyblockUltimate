package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList.Entry;
import io.github.maltenn.skyblockultimate.api.ui.ListEditor;
import io.github.maltenn.skyblockultimate.api.setting.ScopedRows;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** {@code /sbu tablist}: the sections of the player list by hand, and a list of its own for the island you are on. */
final class TabListCommand implements ModCommands.Command {
    private static final String HELP = "/sbu tablist edit | list | hide/show <section> | here | everywhere | reset";
    private final Settings settings;
    private final TabSectionList list;
    private final ListEditor editor;

    TabListCommand(Settings settings, TabSectionList list, ListEditor editor) {
        this.settings = settings;
        this.list = list;
        this.editor = editor;
    }

    @Override
    public List<String> suggest(String typed) {
        List<String> all = new ArrayList<>(List.of("edit", "list", "here", "everywhere", "reset"));
        for (Entry entry : list.entries()) {
            all.add((entry.on() ? "hide " : "show ") + entry.id());
        }
        return all;
    }

    /** What to turn on first, or empty: with the game's own list, as in the Classic look, sections change nothing. */
    private String off() {
        return settings.get(VanillaStyle.TAB_LIST) ? "" : "To see it, turn on Our player list: /sbu settings player list";
    }

    @Override
    public String run(String input) {
        String[] words = input.split(" ", 2);
        String rest = words.length < 2 ? "" : words[1].strip();
        String saved = settings.get(VanillaStyle.TAB_SECTIONS);
        String island = VanillaStyle.island();
        switch (words[0]) {
            case "", "edit" -> {
                if (!editor.open(list)) {
                    throw new IllegalArgumentException("The editor is not available");
                }
                return off();
            }
            case "list" -> {
                return list.entries().stream().map(entry -> entry.id() + " · " + entry.name() + (entry.on() ? "" : " (hidden)"))
                        .collect(Collectors.joining("\n", list.title() + "\n", ""));
            }
            case "hide", "show" -> {
                String id = rest.toLowerCase(Locale.ROOT).replace(' ', '_');
                Entry entry = list.entries().stream().filter(e -> e.id().equals(id)).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("No such section, see /sbu tablist list"));
                boolean show = words[0].equals("show");
                list.set(id, "on", Boolean.toString(show));
                return (entry.name() + (show ? " shows" : " is hidden") + "\n" + off()).strip();
            }
            case "here" -> {
                if (island.isEmpty()) {
                    throw new IllegalArgumentException("Only on a SkyBlock island");
                }
                if (!ScopedRows.has(saved, island)) {
                    // It starts as the list for everywhere, so nothing jumps.
                    settings.set(VanillaStyle.TAB_SECTIONS, ScopedRows.with(saved, island, ScopedRows.own(saved, "")));
                }
                editor.open(list);
                return TabSectionList.name(island) + " has its own player list now. /sbu tablist everywhere undoes it";
            }
            case "everywhere" -> {
                if (island.isEmpty() || !ScopedRows.has(saved, island)) {
                    return "This island already follows the list for everywhere";
                }
                settings.set(VanillaStyle.TAB_SECTIONS, ScopedRows.without(saved, island));
                return TabSectionList.name(island) + " follows the list for everywhere again";
            }
            case "reset" -> {
                settings.set(VanillaStyle.TAB_SECTIONS, "");
                return "The player list shows every section again";
            }
            default -> throw new IllegalArgumentException(HELP);
        }
    }
}
