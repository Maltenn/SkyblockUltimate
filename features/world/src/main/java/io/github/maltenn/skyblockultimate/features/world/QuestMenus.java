package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.QuestPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.GuidePatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.features.world.QuestBook.Logged;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Chapter;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Chapters;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Task;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

/** Reads the menus Chapters, one island's chapters, one chapter and Quest Log into the {@link QuestBook}. */
final class QuestMenus {
    /** Which chapter a task is in, over all islands. The same name can be on two of them. */
    private record Entry(Chapters set, Chapter chapter, Task task) {}

    /** Fewer known names on a page are chance. The smallest chapter has three. */
    private static final int A_PAGE = 2;

    private static final Map<String, List<Entry>> TASKS = new HashMap<>();

    static {
        for (var set : QuestCatalog.sets()) for (var chapter : set.list()) for (var task : chapter.tasks())
            TASKS.computeIfAbsent(QuestCatalog.fold(task.title()), name -> new ArrayList<>()).add(new Entry(set, chapter, task));
    }

    private final SkyblockState state;

    QuestMenus(SkyblockState state) { this.state = state; }

    private Matcher match(TextPattern pattern, String text) { return state.compiled(pattern).matcher(text); }

    /** @return whether this menu was one of them and said something */
    boolean read(Menu menu, QuestBook book) {
        if (menu.items().isEmpty() || menu.known()) return false;
        String title = menu.title().strip();
        if (match(QuestPatterns.CHAPTERS, title).matches()) return sets(menu, book);
        if (match(QuestPatterns.QUEST_LOG, title).matches()) return log(menu, book);
        if (match(QuestPatterns.COMPLETED, title).matches()) return completed(menu, book);
        for (var set : QuestCatalog.sets()) if (title.equals(set.name())) return chapters(menu, set, book);
        if (page(menu, title, book)) return true;
        // The page the player was sent to, and it does not say which tasks are done: then he has to.
        var name = match(QuestPatterns.CHAPTER, title);
        var set = book.following();
        return set != null && name.find() && book.current(set) == set.list().stream()
                .filter(chapter -> chapter.number() == GuidePatterns.level(name.group("number"))).findFirst().orElse(null)
                && book.unread();
    }

    private boolean sets(Menu menu, QuestBook book) {
        boolean any = false;
        for (var set : QuestCatalog.sets()) {
            var item = menu.item(set.name()).orElse(null);
            if (item == null) continue;
            int[] count = count(item);
            if (count != null) book.total(set, Math.min(count[0], set.size()));
            else if (item.lore().stream().anyMatch(line -> match(QuestPatterns.NOT_BEGUN, line.strip()).matches())) book.notBegun(set);
            else continue;
            any = true;
        }
        return any;
    }

    private boolean chapters(Menu menu, Chapters set, QuestBook book) {
        int[] done = new int[set.list().size()];
        int seen = 0;
        for (MenuItem item : menu.items()) {
            var name = match(QuestPatterns.CHAPTER, item.name().strip());
            if (!name.matches()) continue;
            int number = GuidePatterns.level(name.group("number"));
            int[] count = count(item);
            if (count == null || number > done.length) continue;
            done[number - 1] = Math.min(count[0], set.chapter(number).tasks().size());
            seen++;
        }
        if (seen < done.length) return false;
        book.read(set, done);
        return true;
    }

    private int[] count(MenuItem item) {
        for (String line : item.lore()) {
            var count = match(QuestPatterns.COUNT, line);
            if (count.matches()) return new int[] {Integer.parseInt(count.group("done")), Integer.parseInt(count.group("total"))};
        }
        return null;
    }

    /** Known by its tasks: no recording has shown this page yet, so its title is not relied on. */
    private boolean page(Menu menu, String title, QuestBook book) {
        var found = new HashMap<Chapter, Map<Task, Boolean>>();
        var sets = new HashMap<Chapter, Chapters>();
        for (MenuItem item : menu.items()) {
            // Buttons of whole lists do not hold tasks.
            var entries = TASKS.get(QuestCatalog.fold(item.name()));
            if (entries == null) continue;
            for (Entry entry : entries) {
                found.computeIfAbsent(entry.chapter, chapter -> new HashMap<>()).put(entry.task, done(item));
                sets.put(entry.chapter, entry.set);
            }
        }
        var best = found.entrySet().stream().max(java.util.Comparator.comparingInt(entry -> entry.getValue().size())).orElse(null);
        if (best == null || best.getValue().size() < A_PAGE) return false;
        var set = sets.get(best.getKey());
        // Nothing reads as done although the game counted some: the page looks other than we think.
        if (book.known(set) && book.done(set, best.getKey()) > 0 && !best.getValue().containsValue(true))
            return set == book.following() && best.getKey() == book.current(set) && book.unread();
        book.read(set, best.getKey(), best.getValue());
        return true;
    }

    /** The word for it, or the color that done chapters have. */
    private boolean done(MenuItem item) {
        String icon = item.itemId();
        return icon.contains(":lime_") || item.lore().stream().anyMatch(line -> match(QuestPatterns.TASK_DONE, line).matches());
    }

    private boolean log(Menu menu, QuestBook book) {
        var quests = new ArrayList<Logged>();
        for (MenuItem item : menu.items()) {
            // "Find all Fairy Souls" has steps and no "Started:".
            if (item.lore().stream().noneMatch(line -> match(QuestPatterns.STEP, line).matches())) continue;
            var quest = quest(item.name().strip(), item.lore());
            if (!quest.step().isEmpty()) quests.add(quest);
        }
        // The button is the last to come, so the page is complete with it.
        boolean whole = menu.item("Completed Quests").isPresent() && menu.item("Next Page").isEmpty() && menu.item("Previous Page").isEmpty();
        book.log(quests, whole);
        return true;
    }

    /**
     * The quest under the mouse of "OBJECTIVE COMPLETE", its step empty when all of them have a tick.
     *
     * @return null when there is none
     */
    Logged objective(String line, List<String> hover) {
        if (!match(QuestPatterns.OBJECTIVE_DONE, line).matches()) return null;
        // Every piece of the line can carry the same text.
        for (String text : hover) {
            var lines = text.lines().toList();
            for (int i = 0; i < lines.size(); i++) {
                var name = match(QuestPatterns.OBJECTIVE_QUEST, lines.get(i));
                if (name.matches()) return quest(name.group("quest"), lines.subList(i + 1, lines.size()));
            }
        }
        return null;
    }

    /** The first step with a cross, joined from its lines, or an empty one. The mark decides: a done step can read (0/512). */
    private Logged quest(String quest, List<String> lines) {
        int done = 0;
        StringBuilder open = null;
        for (String line : lines) {
            var step = match(QuestPatterns.STEP, line);
            if (step.matches()) {
                if (open != null) break;
                if (step.group("mark").equals("✔")) done++;
                else open = new StringBuilder(step.group("step"));
                continue;
            }
            if (open == null) continue;
            var more = match(QuestPatterns.MORE, line);
            if (!more.matches()) break;
            open.append(' ').append(more.group("more"));
        }
        String text = open == null ? "" : open.toString();
        return new Logged(quest, text.endsWith(".") ? text.substring(0, text.length() - 1) : text, done);
    }

    private boolean completed(Menu menu, QuestBook book) {
        var names = menu.items().stream().map(item -> item.name().strip())
                .filter(name -> QuestBook.known(name).isPresent()).toList();
        if (!names.isEmpty()) book.completed(names);
        return !names.isEmpty();
    }
}
