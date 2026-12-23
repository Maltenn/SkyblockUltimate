package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.TabSectionPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.*;

/** One snapshot per changed tab. The parser splits only at the first colon, so the chip for
 * Skills: Farming 50: 23.4% keeps Farming 50: 23.4% (SkyHanni TabWidget.kt DUNGEON_SKILLS_AND_STATS). */
final class TabSections {
    record Section(String key, String title, String value, List<String> lines, List<Section> members) {
        Section {
            lines = List.copyOf(lines);
            members = List.copyOf(members);
        }

        boolean empty(boolean hideNone) {
            if (!members.isEmpty()) return members.stream().allMatch(m -> m.empty(hideNone));
            return blank(value, hideNone) && lines.stream().allMatch(l -> blank(l, hideNone));
        }

        private static boolean blank(String text, boolean hideNone) {
            return text.isBlank() || hideNone && EMPTY_VALUE.compiled().matcher(text).matches();
        }
    }

    private record Group(String key, String title, TextPattern names) {}
    private static final List<Group> GROUPS = List.of(
            new Group("group_profile", "Profile group", GROUP_PROFILE),
            new Group("group_traps", "Pest traps group", GROUP_TRAPS),
            new Group("group_pet", "Pet group", GROUP_PET),
            new Group("group_area", "Area group", GROUP_AREA),
            new Group("group_dungeon_party", "Dungeon party", GROUP_DUNGEON_PARTY));

    static boolean isGroup(String key) {
        return GROUPS.stream().anyMatch(group -> group.key.equals(key));
    }

    static String key(String name) {
        StringBuilder out = new StringBuilder();
        boolean gap = false;
        for (char c : name.toLowerCase(Locale.ROOT).toCharArray()) {
            if (c == '\'') continue;
            if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9') {
                if (gap && !out.isEmpty()) out.append('_');
                if (out.isEmpty() && Character.isDigit(c)) out.append("section_");
                out.append(c);
                gap = false;
            } else gap = true;
        }
        return out.isEmpty() ? "section" : out.toString();
    }

    /** What a widget's name alone says; {@code null} for one that is never shown. Names repeat with every tab list. */
    private record Name(String key, Group group) {}
    private final TextMemo<Name> names = new TextMemo<>(TabSections::name);

    private static Name name(String title) {
        if (NEVER.compiled().matcher(title).matches()) return null;
        Group group = null;
        for (Group candidate : GROUPS) {
            if (candidate.names.compiled().matcher(title).matches()) {
                group = candidate;
                break;
            }
        }
        return new Name(key(title), group);
    }

    private record Input(TabWidget widget, TabWidget timer) {}
    private record Cached(Input input, Section section, Group group) {}
    private final Map<String, Cached> cache = new HashMap<>();
    private final Map<Group, Section> combined = new HashMap<>();
    private int unknown;

    int unknown() { return unknown; }

    List<Section> read(TabList tab, boolean groups) {
        var sections = new ArrayList<Section>();
        var members = new LinkedHashMap<Group, List<Section>>();
        var used = new HashSet<String>();
        for (Group group : GROUPS) used.add(group.key);
        unknown = 0;
        names.begin(NEVER.compiled(), GROUP_PROFILE.compiled(), GROUP_TRAPS.compiled(), GROUP_PET.compiled(),
                GROUP_AREA.compiled(), GROUP_DUNGEON_PARTY.compiled());
        var widgets = tab.widgets();
        for (int i = 0; i < widgets.size(); i++) {
            TabWidget w = widgets.get(i);
            Name name = names.get(w.name());
            if (name == null) continue;
            TabWidget timer = null;
            if ((w.name().equals("Mining Event") || w.name().equals("Event")) && i + 1 < widgets.size()
                    && CONTINUATION.compiled().matcher(widgets.get(i + 1).header()).matches()) {
                timer = widgets.get(++i);
            }
            String base = name.key;
            String id = base;
            for (int n = 2; !used.add(id); n++) id = base + "_" + n;
            Input input = new Input(w, timer);
            Cached entry = cache.get(id);
            if (entry == null || !entry.input.equals(input)) {
                entry = derive(id, input, name.group);
                cache.put(id, entry);
            }
            if (!w.known()) unknown++;
            sections.add(entry.section);
            if (groups && entry.group != null)
                members.computeIfAbsent(entry.group, ignored -> new ArrayList<>()).add(entry.section);
        }
        cache.keySet().retainAll(used);
        combined.keySet().retainAll(members.keySet());
        members.forEach((group, parts) -> {
            Section old = combined.get(group);
            if (old == null || !old.members.equals(parts)) {
                List<String> lines = new ArrayList<>();
                for (Section part : parts) {
                    lines.add(part.title + (part.value.isEmpty() ? ":" : ": " + part.value));
                    lines.addAll(part.lines);
                }
                combined.put(group, new Section(group.key, group.title, "", lines, parts));
            }
            sections.add(combined.get(group));
        });
        return sections;
    }

    private static Cached derive(String id, Input input, Group group) {
        TabWidget w = input.widget;
        var count = HEADER_COUNT.compiled().matcher(w.header());
        String value = count.matches() ? count.group("chip") : w.headerValue();
        var lines = new ArrayList<>(w.lines());
        if (input.timer != null) {
            lines.add(input.timer.header());
            lines.addAll(input.timer.lines());
        }
        return new Cached(input, new Section(id, w.name(), value, lines, List.of()), group);
    }
}
