package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.everyday.profile.SkillXp;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** Choosing a skill goal: {@code /sbu skill} and the card beside a skill's own menu. */
final class SkillGoals implements ModCommands.Command, MenuPanels.Provider, MenuPanels.PartProvider {
    private final SkillBook book;
    private final Runnable changed;
    private final Map<Element, Runnable> buttons = new IdentityHashMap<>();

    /** @param changed called after a goal was set or removed */
    SkillGoals(SkillBook book, Runnable changed) {
        this.book = book;
        this.changed = changed;
    }

    /** Sets a goal, or says in words for the player why not. */
    void set(String skill, int level) {
        int from = book.reached(skill);
        if (from < 0) throw new IllegalArgumentException("Open /skills once, so your " + skill + " level is known");
        if (level > SkillLevels.LIMIT) throw new IllegalArgumentException("Goals go up to level " + SkillLevels.LIMIT);
        if (level <= from) throw new IllegalArgumentException(skill + " is already level " + from);
        if (book.xp(skill) <= 0) throw new IllegalArgumentException("Open /skills once, so your " + skill + " XP is known");
        if (book.left(skill, level) <= 0) {
            throw new IllegalArgumentException("You have the XP for " + skill + " " + level + ": raise its level cap");
        }
        book.setGoal(skill, level);
        changed.run();
    }

    private void remove(String skill) {
        book.removeGoal(skill);
        changed.run();
    }

    /** What is left, with a note when the goal lies past the skill's maximum. */
    private String describe(String skill, int goal) {
        return Format.shortNumber(book.left(skill, goal)) + " XP left" + (book.max(skill) ? ", past the maximum" : "");
    }

    @Override
    public String run(String input) {
        if (input.isEmpty()) {
            var lines = new ArrayList<String>();
            for (String skill : SkillXp.SKILLS) {
                book.goal(skill).ifPresent(goal -> lines.add(skill + " " + goal + " (" + describe(skill, goal) + ")"));
            }
            return lines.isEmpty() ? "Set a goal with /sbu skill farming 60" : String.join(" · ", lines);
        }
        String[] words = input.split("\\s+");
        String skill = SkillXp.SKILLS.stream().filter(s -> s.equalsIgnoreCase(words[0])).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No skill called \"" + words[0] + "\". Try /sbu skill farming 60"));
        if (words.length != 2) throw new IllegalArgumentException("Say which level: /sbu skill " + words[0] + " 60");
        if (words[1].equalsIgnoreCase("off")) {
            remove(skill);
            return skill + ": no goal";
        }
        if (!words[1].matches("[0-9]{1,4}")) throw new IllegalArgumentException("Give a level, such as 60, or off");
        int level = Integer.parseInt(words[1]);
        set(skill, level);
        return skill + " " + level + ": " + describe(skill, level);
    }

    @Override
    public List<String> suggest(String typed) {
        return SkillXp.SKILLS.stream().flatMap(skill -> {
            String word = skill.toLowerCase(Locale.ROOT);
            if (!typed.toLowerCase(Locale.ROOT).startsWith(word + " ")) return Stream.of(word);
            return Stream.of(word + " " + suggested(skill), word + " off");
        }).toList();
    }

    /** The next round level, or the very next one past the maximum. */
    private int suggested(String skill) {
        int from = Math.max(0, book.reached(skill));
        int level = book.max(skill) ? from + 1 : Math.min(SkillLevels.LAST, (from / 5 + 1) * 5);
        while (level < SkillLevels.LIMIT && book.left(skill, level) <= 0) level++;
        return level;
    }

    @Override
    public Element panel(MenuContents contents) {
        buttons.clear();
        Menu menu = contents.menu().orElse(null);
        if (menu == null) return Element.EMPTY;
        if (menu.type().equals("your_skills")) return overview();
        if (!menu.type().equals("skill")) return Element.EMPTY;
        String skill = menu.titleDetail().orElse("");
        return SkillBook.covers(skill) && book.xp(skill) > 0 ? one(skill) : Element.EMPTY;
    }

    private Element overview() {
        var rows = new ArrayList<Element>();
        for (String skill : SkillXp.SKILLS) {
            book.goal(skill).ifPresent(goal -> rows.add(Ui.row(skill + " " + goal, Format.shortNumber(book.left(skill, goal)))));
        }
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Skill goals", Ui.value("XP left")), rows);
    }

    private Element one(String skill) {
        var saved = book.goal(skill);
        if (saved.isEmpty()) {
            int level = suggested(skill);
            if (book.left(skill, level) <= 0) return Element.EMPTY;
            return Ui.card(Ui.header("Skill goal"), List.of(button("+ Level " + level, () -> set(skill, level))));
        }
        int goal = saved.getAsInt();
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("XP left", Format.shortNumber(book.left(skill, goal))));
        if (book.max(skill)) rows.add(Ui.hint("Past the maximum"));
        for (int step : new int[] {1, 5}) {
            if (goal + step <= SkillLevels.LIMIT) rows.add(button("+" + step + " level" + (step == 1 ? "" : "s"), () -> set(skill, goal + step)));
        }
        if (goal - 1 > book.reached(skill) && book.left(skill, goal - 1) > 0) {
            rows.add(button("−1 level", () -> set(skill, goal - 1)));
        }
        rows.add(button("Remove", () -> remove(skill)));
        return Ui.card(Ui.header("Goal", Ui.value("Level " + goal, Tone.ACCENT)), rows);
    }

    private Element button(String text, Runnable action) {
        Element button = Ui.header(text);
        buttons.put(button, action);
        return button;
    }

    @Override
    public Optional<PanelPart> part(Element element) {
        return Optional.ofNullable(buttons.get(element)).map(PanelPart::local);
    }
}
