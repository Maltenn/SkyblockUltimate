package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Chapter;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Chapters;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Task;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * {@code /sbu quests}, or its key: the step to do now, the chapters of every island with their tasks, the quests that run
 * and who gives the others. A press follows it. Words search all of them.
 */
final class QuestList extends StepList {
    /** Lines shown for a search. */
    private static final int FOUND = 24;
    private static final String BOOK = "minecraft:writable_book";

    /** What a press or closing does. */
    interface Host {
        String here();
        void follow(Chapters set);
        void follow(String quest);
        void pick(Chapters set, Task task);
        void next();
        void skip();
        void stop();
        void close();
        void closed();
    }

    private final QuestBook book;
    private final Host host;
    private Chapters shown;

    QuestList(QuestBook book, Host host) {
        this.book = book;
        this.host = host;
        render();
    }

    @Override public String title() { return "Quests & Chapters"; }
    @Override public void closed() { host.closed(); }

    @Override
    ItemPages build(List<ItemPages.Page> lists) {
        String key = words.toLowerCase(Locale.ROOT);
        if (!key.isEmpty()) found(lists, key);
        else {
            now(lists);
            if (shown != null) tasks(lists);
            else {
                sets(lists);
                log(lists);
                others(lists);
            }
        }
        boolean back = shown != null && key.isEmpty();
        if (back) press(BACK, () -> show(null));
        return new ItemPages(title(), "You do every step yourself", "Nothing with that word", lists,
                back ? Optional.of(new ItemPages.Action(BACK, "All chapters")) : Optional.empty());
    }

    private void show(Chapters set) {
        shown = set;
        words = "";
        render();
    }

    private void leave(Runnable then) {
        host.close();
        then.run();
    }

    private void now(List<ItemPages.Page> lists) {
        var step = book.now(host.here());
        if (step == null) return;
        var set = book.following();
        String icon = set == null ? BOOK : set.icon();
        var page = new Rows();
        if (step.task() == null) {
            page.add(step.title(), "", step.hint(), "", tip(icon, step.title(), step.hint()), () -> {});
            if (book.asks()) page.add("Go through its tasks here", "", "You say which are done", "Show tasks",
                    tip(icon, "Go through its tasks here", "For when the game's page does not help."), () -> {
                host.skip();
                render();
            });
        } else {
            page.add(step.title(), "", step.hint(), "Task done", tip(icon, step.title(), step.hint()), () -> {
                host.next();
                render();
            });
            page.add("Another task first", "", "This one comes back later", "Next task",
                    tip(icon, "Another task first", "Tasks of a chapter can be done in any order."), () -> {
                host.skip();
                render();
            });
        }
        page.add("Stop", "", "What is done stays", "Stop", tip(icon, "Stop", "The card and the line go."), () -> leave(host::stop));
        page.into(lists, "Now: " + (set == null ? book.quest() : set.name()), set == null ? "" : count(set));
    }

    private void sets(List<ItemPages.Page> lists) {
        var page = new Rows();
        for (var set : QuestCatalog.sets()) {
            var chapter = book.current(set);
            String where = book.begun(set).equals(Optional.of(false)) ? "Begins at " + QuestBook.person(set.opener().name())
                    : chapter == null ? "All chapters done" : book.known(set) ? "Chapter " + chapter.roman() : "Open /chapters once";
            page.add(set.icon(), set.name(), count(set), where, "Show tasks",
                    tip(set.icon(), set.name(), set.list().size() + " chapters, " + set.size() + " tasks"), () -> show(set));
        }
        page.into(lists, "Island chapters", "");
    }

    private String count(Chapters set) {
        return book.known(set) && book.finished(set) ? "Done"
                : book.total(set).map(done -> done + "/" + set.size()).orElse(set.size() + " tasks");
    }

    private void tasks(List<ItemPages.Page> lists) {
        Chapters set = shown;
        boolean followed = set.equals(book.following());
        var step = followed ? book.now(host.here()) : null;
        if (!followed && !(book.known(set) && book.finished(set))) {
            var page = new Rows();
            page.add(set.icon(), "Follow these chapters", "", "One task at a time, with the way to it", "Follow",
                    tip(set.icon(), set.name(), "A small card shows the task to do now."), () -> leave(() -> host.follow(set)));
            page.into(lists, set.name(), count(set));
        }
        for (Chapter chapter : set.list()) {
            var page = new Rows();
            for (Task task : chapter.tasks()) {
                var done = book.done(set, chapter, task);
                boolean over = done.orElse(false);
                page.add(task.title(), over ? "Done" : step != null && task.equals(step.task()) ? "Now" : "", task.hint(),
                        over ? "" : "Do this next", tip(set.icon(), task.title(), task.hint()),
                        over ? () -> {} : () -> leave(() -> host.pick(set, task)));
            }
            page.into(lists, "Chapter " + chapter.roman(), book.known(set)
                    ? book.done(set, chapter) + "/" + chapter.tasks().size() + (book.sure(set, chapter) ? "" : " · open it in /chapters " + set.command())
                    : chapter.tasks().size() + " tasks");
        }
    }

    private void log(List<ItemPages.Page> lists) {
        var log = book.log();
        var page = new Rows();
        if (log == null) page.add(BOOK, "Open /quests once", "", "Then your quests are listed here", "",
                tip(BOOK, "Quest Log", "Its steps are read when you open it."), () -> {});
        else for (var quest : log) running(page, quest);
        if (page.size() > 0) page.into(lists, "Your quests", log == null ? "" : Integer.toString(log.size()));
    }

    private void running(Rows page, QuestBook.Logged quest) {
        String step = quest.step().isEmpty() ? "Open /quests" : quest.step();
        page.add(BOOK, quest.name(), quest.name().equals(book.quest()) ? "Now" : "", step, "Follow",
                tip(BOOK, quest.name(), step), () -> leave(() -> host.follow(quest.name())));
    }

    /** Quests we know of that do not run. Whether they were done long ago is only known once Completed Quests was open. */
    private void others(List<ItemPages.Page> lists) {
        var page = new Rows();
        for (var quest : QuestCatalog.quests())
            if (book.logged(quest.name()).isEmpty() && !book.completed(quest.name())) other(page, quest);
        if (page.size() > 0) page.into(lists, "Other quests", "Not seen as done");
    }

    private void other(Rows page, QuestCatalog.Quest quest) {
        String where = quest.at() == null ? quest.hint() : QuestBook.person(quest.at().name()) + ", " + AreaList.island(quest.at().island());
        page.add(BOOK, quest.name(), "", where, "Follow", tip(BOOK, quest.name(), quest.hint()),
                () -> leave(() -> host.follow(quest.name())));
    }

    private void found(List<ItemPages.Page> lists, String key) {
        var tasks = new Rows();
        for (var set : QuestCatalog.sets()) for (var chapter : set.list()) for (var task : chapter.tasks()) {
            if (tasks.size() >= FOUND || !has(key, set.name(), task.title(), task.hint())) continue;
            boolean over = book.done(set, chapter, task).orElse(false);
            tasks.add(set.icon(), task.title(), over ? "Done" : "", set.name() + " " + chapter.roman(), over ? "" : "Do this next",
                    tip(set.icon(), task.title(), task.hint()), over ? () -> {} : () -> leave(() -> host.pick(set, task)));
        }
        if (tasks.size() > 0) tasks.into(lists, "Tasks", Integer.toString(tasks.size()));
        var quests = new Rows();
        var log = new ArrayList<QuestBook.Logged>();
        if (book.log() != null) log.addAll(book.log());
        for (var quest : log) if (has(key, quest.name(), quest.step(), "")) running(quests, quest);
        for (var quest : QuestCatalog.quests()) if (book.logged(quest.name()).isEmpty() && has(key, quest.name(), quest.hint(),
                quest.at() == null ? "" : quest.at().name())) other(quests, quest);
        if (quests.size() > 0) quests.into(lists, "Quests", Integer.toString(quests.size()));
    }

    private static boolean has(String key, String... texts) {
        for (String text : texts) if (text.toLowerCase(Locale.ROOT).contains(key)) return true;
        return false;
    }

    private static ItemTip tip(String icon, String name, String text) {
        return new ItemTip(icon, name, text.isEmpty() ? List.of() : List.of(text));
    }
}
