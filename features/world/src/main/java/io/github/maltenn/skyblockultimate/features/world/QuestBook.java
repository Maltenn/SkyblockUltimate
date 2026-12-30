package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.skyblock.ChapterProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.ChapterProgress.Proof;
import io.github.maltenn.skyblockultimate.api.skyblock.ChapterProgress.State;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Chapter;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Chapters;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Quest;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Task;
import io.github.maltenn.skyblockultimate.features.world.QuestCatalog.Where;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What is known of one profile's chapters and quests, and what is followed. The game's menus say how many tasks of a chapter
 * are done, and only the page of the chapter says which: until it was open, the step to do is to open it. Nothing is guessed.
 */
final class QuestBook {
    /**
     * The step to do now.
     *
     * @param at null for no place
     * @param task the task it is, or null
     * @param open whether it only asks the player to open one of the game's menus
     */
    record Step(String title, String hint, Where at, Task task, boolean open) {}

    /** A quest of the Quest Log. @param step empty when all that we saw were done @param done steps ticked off before this one */
    record Logged(String name, String step, int done) {}

    private final Function<String, String> read;
    private final BiConsumer<String, String> write;

    /**
     * @param read a saved text, empty for none
     * @param write saves one, empty to drop it
     */
    QuestBook(Function<String, String> read, BiConsumer<String, String> write) {
        this.read = read;
        this.write = write;
    }

    // What is followed.

    Chapters following() {
        String on = read.apply("on");
        return QuestCatalog.sets().stream().filter(set -> on.equals("c:" + set.id())).findFirst().orElse(null);
    }

    /** The name of the quest that is followed, or null. */
    String quest() {
        String on = read.apply("on");
        return on.startsWith("q:") ? on.substring(2) : null;
    }

    boolean active() { return following() != null || quest() != null; }

    void follow(Chapters set) {
        write.accept("on", "c:" + set.id());
        write.accept("there", "");
    }

    void follow(String quest) {
        write.accept("on", "q:" + quest);
        write.accept("talked", "");
        write.accept("there", "");
    }

    void stop() {
        write.accept("on", "");
        write.accept("there", "");
    }

    void pick(Chapters set, Task task) {
        write.accept("at." + set.id(), task.id());
        follow(set);
    }

    // Chapters.

    /** Whether the player has begun these chapters; empty when no menu said so yet. */
    Optional<Boolean> begun(Chapters set) {
        String known = read.apply("begun." + set.id());
        return known.isEmpty() ? Optional.empty() : Optional.of(known.equals("yes"));
    }

    /** Tasks done in each chapter, or null when no menu said so yet. */
    private int[] counts(Chapters set) {
        String[] parts = read.apply("count." + set.id()).split(" ");
        if (parts.length != set.list().size()) return null;
        int[] counts = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].matches("\\d{1,3}")) return null;
            counts[i] = Math.min(Integer.parseInt(parts[i]), set.list().get(i).tasks().size());
        }
        return counts;
    }

    private void counts(Chapters set, int[] counts) {
        write.accept("count." + set.id(), Arrays.stream(counts).mapToObj(Integer::toString).collect(Collectors.joining(" ")));
        write.accept("begun." + set.id(), "yes");
        write.accept("total." + set.id(), Integer.toString(Arrays.stream(counts).sum()));
    }

    private Set<String> ticked(Chapters set) {
        String text = read.apply("done." + set.id());
        return text.isEmpty() ? new LinkedHashSet<>() : new LinkedHashSet<>(List.of(text.split(" ")));
    }

    private static int ticked(Chapter chapter, Set<String> ticked) {
        return (int) chapter.tasks().stream().filter(task -> ticked.contains(task.id())).count();
    }

    boolean known(Chapters set) { return counts(set) != null; }

    int done(Chapters set, Chapter chapter) {
        int[] counts = counts(set);
        return counts == null ? 0 : counts[chapter.number() - 1];
    }

    /** Tasks done in all chapters, or empty when no menu said so yet. */
    Optional<Integer> total(Chapters set) {
        String text = read.apply("total." + set.id());
        return text.matches("\\d{1,3}") ? Optional.of(Integer.parseInt(text)) : Optional.empty();
    }

    boolean finished(Chapters set) { return current(set) == null; }

    /** The first chapter with something left, or null when all are done. */
    Chapter current(Chapters set) {
        for (Chapter chapter : set.list()) if (done(set, chapter) < chapter.tasks().size()) return chapter;
        return null;
    }

    /** Whether it is known which tasks are done, not only how many. */
    boolean sure(Chapters set, Chapter chapter) {
        int done = done(set, chapter);
        return known(set) && (done == 0 || done == chapter.tasks().size() || ticked(chapter, ticked(set)) == done);
    }

    /** Empty when only the number of done tasks is known. */
    Optional<Boolean> done(Chapters set, Chapter chapter, Task task) {
        if (known(set) && done(set, chapter) == chapter.tasks().size() || ticked(set).contains(task.id())) return Optional.of(true);
        return sure(set, chapter) ? Optional.of(false) : Optional.empty();
    }

    /** @return whether that was news */
    boolean tick(Chapters set, Chapter chapter, Task task, Proof proof) {
        int[] counts = counts(set);
        var ticked = ticked(set);
        if (counts == null || counts[chapter.number() - 1] >= chapter.tasks().size() || ticked.contains(task.id())) return false;
        boolean sure = sure(set, chapter);
        ticked.add(task.id());
        write.accept("done." + set.id(), String.join(" ", ticked));
        if (proof != Proof.FOUND) prove(set, List.of(task), proof);
        counts[chapter.number() - 1] = sure ? counts[chapter.number() - 1] + 1
                : Math.max(counts[chapter.number() - 1], ticked(chapter, ticked));
        counts(set, counts);
        if (read.apply("at." + set.id()).equals(task.id())) write.accept("at." + set.id(), "");
        return true;
    }

    /** Remembers how it is known that these are done: seen live, only by the player's word, or else found. */
    private void prove(Chapters set, Collection<Task> tasks, Proof proof) {
        for (Proof kind : List.of(Proof.LIVE, Proof.HAND)) {
            String key = kind.name().toLowerCase(Locale.ROOT) + "." + set.id();
            var known = new LinkedHashSet<>(List.of(read.apply(key).split(" ")));
            known.remove("");
            boolean changed = false;
            for (Task task : tasks) changed |= kind == proof ? known.add(task.id()) : known.remove(task.id());
            if (changed) write.accept(key, String.join(" ", known));
        }
    }

    private Proof proof(Chapters set, Task task) {
        for (Proof kind : List.of(Proof.LIVE, Proof.HAND))
            if (List.of(read.apply(kind.name().toLowerCase(Locale.ROOT) + "." + set.id()).split(" ")).contains(task.id()))
                return kind;
        return Proof.FOUND;
    }

    /** Goes on with another task of the same chapter. @return false when there is no other */
    boolean skip(Chapters set, String here) {
        var step = now(here);
        if (step == null || step.task() == null) return false;
        var chapter = current(set);
        var left = left(set, chapter);
        int at = left.indexOf(step.task());
        if (left.size() < 2) return false;
        write.accept("at." + set.id(), left.get((at + 1) % left.size()).id());
        return true;
    }

    private List<Task> left(Chapters set, Chapter chapter) {
        var ticked = ticked(set);
        return chapter.tasks().stream().filter(task -> !ticked.contains(task.id())).toList();
    }

    // What the game's menus say.

    void notBegun(Chapters set) {
        for (String key : List.of("count.", "done.", "total.", "live.", "hand.")) write.accept(key + set.id(), "");
        write.accept("begun." + set.id(), "no");
    }

    /** From the menu of all sets. */
    void total(Chapters set, int done) {
        if (done == set.size()) counts(set, set.list().stream().mapToInt(chapter -> chapter.tasks().size()).toArray());
        else if (done == 0) {
            for (String key : List.of("done.", "live.", "hand.")) write.accept(key + set.id(), "");
            counts(set, new int[set.list().size()]);
        }
        else {
            // The chapters are read on their own menu. What was read there and does not add up any more is old.
            int[] counts = counts(set);
            if (counts != null && Arrays.stream(counts).sum() != done) write.accept("count." + set.id(), "");
            write.accept("begun." + set.id(), "yes");
            write.accept("total." + set.id(), Integer.toString(done));
        }
    }

    /** From the menu of one island: tasks done by chapter. */
    void read(Chapters set, int[] done) {
        var ticked = ticked(set);
        for (Chapter chapter : set.list()) {
            int now = done[chapter.number() - 1];
            // More ticks than the game knows of: at least one of ours is wrong, and nobody knows which.
            if (ticked(chapter, ticked) > now) {
                chapter.tasks().forEach(task -> ticked.remove(task.id()));
                prove(set, chapter.tasks(), Proof.FOUND);
            }
            // The game agrees: it is no longer only the player's word.
            if (now == chapter.tasks().size()) confirm(set, chapter.tasks());
        }
        write.accept("done." + set.id(), String.join(" ", ticked));
        counts(set, done);
    }

    private void confirm(Chapters set, List<Task> done) {
        prove(set, done.stream().filter(task -> proof(set, task) == Proof.HAND).toList(), Proof.FOUND);
    }

    /** From the page of one chapter. */
    void read(Chapters set, Chapter chapter, Map<Task, Boolean> page) {
        var ticked = ticked(set);
        page.forEach((task, done) -> {
            if (done) ticked.add(task.id());
            else {
                ticked.remove(task.id());
                prove(set, List.of(task), Proof.FOUND);
            }
        });
        confirm(set, page.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey).toList());
        write.accept("done." + set.id(), String.join(" ", ticked));
        int[] counts = counts(set);
        if (counts == null) {
            // A chapter opens when the one before it is done.
            counts = new int[set.list().size()];
            for (int i = 0; i < chapter.number() - 1; i++) counts[i] = set.list().get(i).tasks().size();
        }
        if (page.size() == chapter.tasks().size()) counts[chapter.number() - 1] = ticked(chapter, ticked);
        counts(set, counts);
    }

    // The Quest Log.

    /** The quests that run, as the Quest Log showed them last, or null when it was never open. */
    List<Logged> log() {
        String text = read.apply("log");
        if (text.isEmpty()) return null;
        var quests = new ArrayList<Logged>();
        for (String line : text.split("\n")) {
            String[] fields = line.split("\t", -1);
            if (fields.length == 3 && fields[2].matches("\\d{1,3}"))
                quests.add(new Logged(fields[0], fields[1], Integer.parseInt(fields[2])));
        }
        return quests;
    }

    /** @param whole whether these are all there are; else the others stay */
    void log(List<Logged> quests, boolean whole) {
        // A quest that ran and is no longer there is done: the log has no way to drop one.
        if (whole && log() != null) completed(log().stream().map(Logged::name)
                .filter(name -> quests.stream().noneMatch(quest -> same(quest.name(), name))).toList());
        // They spoke with its giver and it does not run: it was finished before, or cannot begin yet.
        String followed = quest();
        boolean missing = whole && followed != null && !read.apply("talked").isEmpty() && !completed(followed)
                && quests.stream().noneMatch(quest -> same(quest.name(), followed));
        var all = new HashMap<String, Logged>();
        var order = new ArrayList<String>();
        var before = log();
        for (var from : whole || before == null ? List.of(quests) : List.of(before, quests)) for (Logged quest : from) {
            if (all.put(quest.name(), quest) == null) order.add(quest.name());
        }
        write.accept("talked", missing ? "missing" : "");
        // The first line keeps an empty log apart from one that was never open.
        write.accept("log", "-" + order.stream().map(all::get)
                .map(quest -> "\n" + quest.name() + "\t" + quest.step() + "\t" + quest.done()).collect(Collectors.joining()));
    }

    /** One quest went on, as the chat says. Whether it is over when all steps have a tick, the Quest Log says. */
    void went(Logged quest) {
        var log = log();
        boolean followed = quest() != null && same(quest(), quest.name());
        String talked = read.apply("talked");
        // A log that was never open stays unread: one quest is not all of them.
        if (log != null) {
            String name = logged(quest.name()).map(Logged::name).orElse(quest.name());
            log(List.of(new Logged(name, quest.step(), quest.done())), false);
        }
        write.accept("talked", !followed ? talked : log == null || quest.step().isEmpty() ? "yes" : "");
    }

    Optional<Logged> logged(String quest) {
        var log = log();
        return log == null ? Optional.empty() : log.stream().filter(known -> same(known.name(), quest)).findFirst();
    }

    void completed(List<String> quests) {
        if (quests.isEmpty()) return;
        var all = new LinkedHashSet<>(completed());
        quests.stream().map(QuestCatalog::fold).forEach(all::add);
        write.accept("completed", String.join(" ", all));
    }

    boolean completed(String quest) { return completed().contains(QuestCatalog.fold(quest)); }

    private Set<String> completed() {
        String text = read.apply("completed");
        return text.isEmpty() ? Set.of() : Set.of(text.split(" "));
    }

    /** Whether the quest that is followed is not in the Quest Log although its giver was asked. */
    boolean missing() { return quest() != null && read.apply("talked").equals("missing"); }

    /** The quest that is followed went on: what to do next is in the Quest Log. */
    void talked() { write.accept("talked", "yes"); }

    static Optional<Quest> known(String quest) {
        return QuestCatalog.quests().stream().filter(known -> same(known.name(), quest)).findFirst();
    }

    private static boolean same(String a, String b) { return QuestCatalog.fold(a).equals(QuestCatalog.fold(b)); }

    /** Everything that {@link #progress()} comes from. */
    String saved() {
        var all = new StringBuilder(read.apply("completed")).append('|').append(read.apply("log"));
        for (Chapters set : QuestCatalog.sets()) for (String key : List.of("begun.", "count.", "done.", "live.", "hand."))
            all.append('|').append(read.apply(key + set.id()));
        return all.toString();
    }

    /** All of it, for whoever else wants to know. */
    ChapterProgress progress() {
        var islands = QuestCatalog.sets().stream().map(set -> new ChapterProgress.Island(set.id(), set.name(),
                set.list().stream().map(chapter -> new ChapterProgress.Chapter(chapter.number(), chapter.tasks().stream().map(task -> {
                    var done = begun(set).equals(Optional.of(false)) ? Optional.of(false) : done(set, chapter, task);
                    return new ChapterProgress.Task(task.id(), task.title(), state(done),
                            done.orElse(false) ? Optional.of(proof(set, task)) : Optional.empty());
                }).toList())).toList())).toList();
        var quests = new ArrayList<ChapterProgress.Quest>();
        var log = log();
        for (Quest quest : QuestCatalog.quests()) quests.add(quest(quest.id(), quest.name()));
        if (log != null) for (Logged quest : log)
            if (known(quest.name()).isEmpty()) quests.add(quest(QuestCatalog.fold(quest.name()), quest.name()));
        return new ChapterProgress(islands, quests);
    }

    private ChapterProgress.Quest quest(String id, String name) {
        boolean over = completed(name);
        return new ChapterProgress.Quest(id, name, logged(name).isPresent() ? State.OPEN : over ? State.DONE : State.UNKNOWN,
                over && logged(name).isEmpty() ? Optional.of(Proof.FOUND) : Optional.empty());
    }

    private static State state(Optional<Boolean> done) {
        return done.map(yes -> yes ? State.DONE : State.OPEN).orElse(State.UNKNOWN);
    }

    // The step to do now.

    /**
     * @param here the island the player is on
     * @return null when nothing is followed or all of it is done
     */
    Step now(String here) {
        var set = following();
        if (set != null) return now(set, here);
        String quest = quest();
        return quest == null ? null : now(quest, here);
    }

    private Step now(Chapters set, String here) {
        if (begun(set).equals(Optional.of(false)))
            return new Step("Talk to " + person(set.opener().name()), "The chapters begin there", set.opener(), null, false);
        String command = "/chapters " + set.command();
        if (!known(set)) return new Step("Open " + command, "It shows how far you are", null, null, true);
        var chapter = current(set);
        if (chapter == null) return null;
        String picked = read.apply("at." + set.id());
        var left = left(set, chapter);
        for (Chapter other : set.list()) for (Task task : other.tasks())
            if (task.id().equals(picked) && !done(set, other, task).orElse(false)) return step(task);
        if (asks(set, chapter))
            return new Step("Click Chapter " + chapter.roman() + " in " + command, "It shows which tasks are left", null, null, true);
        // Kat is in the Hub: first what can be done here.
        return step(left.stream().filter(task -> task.at() == null ? task.anywhere() || here.equals(set.island()) : task.at().island().equals(here))
                .findFirst().orElse(left.getFirst()));
    }

    /** Only the number of done tasks is known, and the chapter's page can still say more. */
    private boolean asks(Chapters set, Chapter chapter) {
        return !sure(set, chapter) && !read.apply("unread." + set.id()).equals(chapter.roman());
    }

    /**
     * The page of the chapter does not say which tasks are done: from now on they are steps, for the player to tick.
     *
     * @return whether that changed the step
     */
    boolean unread() {
        if (!asks()) return false;
        var set = following();
        write.accept("unread." + set.id(), current(set).roman());
        return true;
    }

    /** Whether the step is to open the page of a chapter. */
    boolean asks() {
        var set = following();
        var chapter = set == null || !known(set) ? null : current(set);
        return chapter != null && asks(set, chapter);
    }

    private static Step step(Task task) { return new Step(task.title(), task.hint(), task.at(), task, false); }

    private Step now(String quest, String here) {
        var known = known(quest);
        var logged = logged(quest).orElse(null);
        if (logged != null && !logged.step().isEmpty() && read.apply("talked").isEmpty()) return new Step(logged.step(), logged.done() < 2 ? known.map(Quest::hint).orElse("") : "",
                person(logged.step(), known.map(Quest::at).map(Where::island).orElse(""), here), null, false);
        if (logged != null || known.isEmpty() || !read.apply("talked").isEmpty())
            return new Step("Open /quests", "It shows your next step", null, null, true);
        var at = known.get().at();
        return new Step(at == null ? quest : "Talk to " + person(at.name()), known.get().hint(), at, null, false);
    }

    /** {@code Lift Operator (Lapis Quarry)} without the place. */
    static String person(String name) {
        int at = name.indexOf(" (");
        return at < 0 ? name : name.substring(0, at);
    }

    /** Whom a step of the game names, on the island of the quest first, or null. */
    private static Where person(String step, String home, String here) {
        String text = " " + words(step) + " ";
        if (!text.contains(" talk ")) return null;
        var islands = new LinkedHashSet<>(List.of(home, here));
        islands.addAll(AreaPlaces.islands());
        for (String island : islands) {
            String best = "";
            for (var place : AreaPlaces.on(island))
                if (place.kind() == AreaPlaces.Kind.NPC && place.name().length() > best.length()
                        && text.contains(" " + words(place.name()) + " ")) best = place.name();
            if (!best.isEmpty()) return new Where(island, AreaPlaces.Kind.NPC, best);
        }
        return null;
    }

    private static String words(String text) { return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9']+", " ").strip(); }

    // Whether the player was at the place of this step: the way there is not shown twice.

    boolean visited(Step step) { return read.apply("there").equals(QuestCatalog.fold(step.title())); }
    void visit(Step step) { write.accept("there", QuestCatalog.fold(step.title())); }
}
