package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.api.setting.ScopedRows;
import io.github.maltenn.skyblockultimate.domain.tab.TabChoice;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The sections of the player list for the editor ({@code /sbu tablist edit}, or Edit beside "Sections" in the
 * settings): what is in the list here, and what the player hid elsewhere. A switch for each, Up and Down for the
 * sections of the right half.
 */
public final class TabSectionList implements EditList {
    private static final String FIXED = "Players and the top line keep their place";
    private final Settings settings;
    private final SkyblockState state;

    public TabSectionList(Settings settings, SkyblockState state) {
        this.settings = settings;
        this.state = state;
    }

    /** One line of the editor. {@code moves} for a section of the right half. */
    private record Section(String key, String name, String detail, boolean moves) {
    }

    /** The island whose own list is edited, or empty for the list that counts everywhere. */
    String scope() {
        String island = VanillaStyle.island();
        return ScopedRows.has(settings.get(VanillaStyle.TAB_SECTIONS), island) ? island : "";
    }

    TabChoice choice() {
        return TabChoice.of(ScopedRows.rows(settings.get(VanillaStyle.TAB_SECTIONS), VanillaStyle.island()));
    }

    void save(TabChoice choice) {
        settings.set(VanillaStyle.TAB_SECTIONS, ScopedRows.with(settings.get(VanillaStyle.TAB_SECTIONS), scope(), choice.save()));
    }

    @Override
    public String title() {
        if (!settings.get(VanillaStyle.TAB_LIST)) {
            return "Player list sections (our list is off)"; // the game's own list shows all it has
        }
        String scope = scope();
        return scope.isEmpty() ? "Player list sections" : "Player list sections: " + name(scope) + " only";
    }

    @Override
    public String hint() {
        return "Choose a section, then Show, Up or Down";
    }

    @Override
    public boolean ordered() {
        return true;
    }

    @Override
    public boolean removable(String id) {
        return false;
    }

    static String name(String key) {
        String words = key.replace('_', ' ');
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    /** What is in the list here, or before a usual list was read, the sections the tab list's reader names. */
    private List<Section> sections(TabChoice choice) {
        Map<String, Section> out = new LinkedHashMap<>();
        TabSheet.Plan plan = TabListStyle.seen();
        if (plan != null) {
            for (TabSheet.Group group : plan.players()) {
                out.putIfAbsent(TabChoice.key(group), new Section(TabChoice.key(group), group.title(), "Always on the left", false));
            }
            out.putIfAbsent(TabChoice.STRIP, new Section(TabChoice.STRIP, "Top line", "Place, profile and pet", false));
            for (TabSheet.Group group : choice.arranged(plan.groups())) {
                out.putIfAbsent(TabChoice.key(group), new Section(TabChoice.key(group), group.title(), "", true));
            }
            return List.copyOf(out.values());
        }
        out.put("players", new Section("players", "Players", "Always on the left", false));
        out.put(TabChoice.STRIP, new Section(TabChoice.STRIP, "Top line", "Place, profile and pet", false));
        List<TabSheet.Group> groups = new ArrayList<>();
        for (TabWidget widget : state.tabList().widgets()) {
            String title = widget.name().equals("Area") ? TabSheet.HERE : widget.name();
            groups.add(new TabSheet.Group(TabSheet.Part.HERE, title, "", List.of()));
        }
        for (TabSheet.Group group : choice.arranged(groups)) {
            out.putIfAbsent(TabChoice.key(group), new Section(TabChoice.key(group), group.title(), "", true));
        }
        return List.copyOf(out.values());
    }

    @Override
    public List<Entry> entries() {
        TabChoice choice = choice();
        List<Entry> entries = new ArrayList<>();
        List<String> here = new ArrayList<>();
        for (Section section : sections(choice)) {
            here.add(section.key());
            entries.add(entry(section.key(), section.name(), section.detail(), !choice.hidden().contains(section.key())));
        }
        for (String key : choice.hidden()) {
            if (!here.contains(key)) {
                entries.add(entry(key, name(key), "Not in your list here", false));
            }
        }
        return entries;
    }

    private static Entry entry(String key, String name, String detail, boolean shown) {
        return new Entry(key, name, detail, shown, List.of(Field.onOff("on", "Show", shown)));
    }

    @Override
    public void set(String id, String field, String value) {
        if (field.equals("on")) {
            save(choice().shown(id, value.equals("true")));
        }
    }

    @Override
    public void remove(String id) {
        // Nothing here is the player's to delete: a section is switched off.
    }

    @Override
    public String move(String id, int by) {
        TabChoice choice = choice();
        List<String> now = sections(choice).stream().filter(Section::moves).map(Section::key).toList();
        int at = now.indexOf(id);
        if (at < 0) {
            throw new IllegalArgumentException(FIXED);
        }
        if (at + by < 0 || at + by >= now.size()) {
            throw new IllegalArgumentException("Only sections that are in your list here trade places");
        }
        save(choice.moved(now, id, by));
        return id;
    }
}
