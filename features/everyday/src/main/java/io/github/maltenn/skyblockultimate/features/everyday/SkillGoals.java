package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.skyblock.LevelBuyer;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.everyday.profile.SkillXp;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Choosing a skill goal: {@code /sbu skill} and the card beside a skill's own menu. Skills whose levels can be bought
 * open the page of a {@link LevelBuyer} as well.
 */
final class SkillGoals implements ModCommands.Command, MenuPanels.Provider, MenuPanels.PartProvider {
    private final SkillBook book;
    private final Supplier<Optional<LevelBuyer>> buyer;
    private final Runnable changed;
    private final Map<Element, Runnable> buttons = new IdentityHashMap<>();

    /**
     * @param buyer empty while nothing shows what levels cost
     * @param changed called after a goal was set or removed
     */
    SkillGoals(SkillBook book, Supplier<Optional<LevelBuyer>> buyer, Runnable changed) {
        this.book = book;
        this.buyer = buyer;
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
        int buys = bought(skill);
        if (words.length == 1 && buys > 0) {
            // A goal past the maximum can't be bought.
            return buy(skill, book.goal(skill).stream().filter(goal -> goal <= buys).findFirst().orElse(buys));
        }
        if (words.length != 2) throw new IllegalArgumentException("Say which level: /sbu skill " + words[0] + " 60");
        if (words[1].equalsIgnoreCase("off")) {
            remove(skill);
            return skill + ": no goal";
        }
        if (!words[1].matches("[0-9]{1,4}")) throw new IllegalArgumentException("Give a level, such as 60, or off");
        int level = Integer.parseInt(words[1]);
        boolean buy = level > 0 && level <= buys;
        // The page can count from the start, a goal can't.
        if (buy && !known(skill)) return buy(skill, level);
        set(skill, level);
        if (buy && open(skill, level)) return "";
        return skill + " " + level + ": " + describe(skill, level);
    }

    private boolean known(String skill) {
        return book.reached(skill) >= 0 && book.xp(skill) > 0;
    }

    /** The highest level of a skill that coins can buy, or 0. */
    private int bought(String skill) {
        return buyer.get().map(b -> b.highest(skill)).orElse(0);
    }

    private String buy(String skill, int level) {
        return open(skill, level) ? "" : "Can't open it right now";
    }

    private boolean open(String skill, int level) {
        return buyer.get().filter(b -> b.open(skill, level, () -> known(skill)
                ? OptionalDouble.of(book.xp(skill)) : OptionalDouble.empty())).isPresent();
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
            var first = new ArrayList<Element>(List.of(button("+ Level " + level, () -> set(skill, level))));
            buyButton(first, skill, level);
            return Ui.card(Ui.header("Skill goal"), first);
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
        buyButton(rows, skill, goal);
        rows.add(button("Remove", () -> remove(skill)));
        return Ui.card(Ui.header("Goal", Ui.value("Level " + goal)), rows);
    }

    private void buyButton(List<Element> rows, String skill, int level) {
        if (level <= bought(skill)) rows.add(button("Buy the levels", () -> open(skill, level)));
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
