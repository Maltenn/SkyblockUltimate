package io.github.maltenn.skyblockultimate.core.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.command.CommandTable.Entry;
import io.github.maltenn.skyblockultimate.core.command.CommandTable.Form;
import io.github.maltenn.skyblockultimate.core.command.CommandTable.Group;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/** What {@code /sbu help} says, and one helpful line for a command that is wrong, half typed or not working here. */
public final class CommandHelp {
    /** A piece of a line. A click puts {@code fill} into the chat box; empty for plain text. */
    public record Part(String text, String fill, String hover) {
        static Part plain(String text) {
            return new Part(text, "", "");
        }
    }

    /** One chat line. */
    public record Line(List<Part> parts) {
        static Line of(Part... parts) {
            return new Line(List.of(parts));
        }

        public String text() {
            return String.join("", parts.stream().map(Part::text).toList());
        }
    }

    /** One line whose click fills in a command, empty for none. */
    public record Answer(String text, String fill) {
    }

    private final Function<Id, FeatureState> states;
    private final BooleanSupplier paused;
    private final Supplier<Map<String, Id>> running;
    private Function<Id, String> names = Id::value;

    /**
     * @param states the state of a feature; may throw {@link IllegalArgumentException} for one that does not exist
     * @param running the words of the features that run now, with their owners
     */
    public CommandHelp(Function<Id, FeatureState> states, BooleanSupplier paused, Supplier<Map<String, Id>> running) {
        this.states = states;
        this.paused = paused;
        this.running = running;
    }

    /** What a feature is called in the settings. */
    public void names(Function<Id, String> source) {
        names = source;
    }

    // ---- /sbu help ------------------------------------------------------------------------------

    /** Every command by what a player wants to do. */
    public List<Line> overview() {
        var lines = new ArrayList<Line>();
        lines.add(Line.of(Part.plain("Click a command, or type "),
                new Part("/sbu help <command>", "/sbu help ", "More about one command")));
        for (Group group : Group.values()) lines.add(group(group));
        var others = new ArrayList<Part>();
        running.get().forEach((word, owner) -> {
            if (CommandTable.of(word).isPresent()) return;
            others.add(Part.plain(others.isEmpty() ? "More: " : ", "));
            others.add(new Part(word, "/sbu " + word + " ", names.apply(owner)));
        });
        if (!others.isEmpty()) lines.add(new Line(List.copyOf(others)));
        return lines;
    }

    private Line group(Group group) {
        var parts = new ArrayList<Part>();
        parts.add(new Part(group.title, "/sbu help " + group.word(), group.line));
        for (Entry entry : CommandTable.in(group)) {
            parts.add(Part.plain(parts.size() == 1 ? ": " : ", "));
            parts.add(new Part(entry.word() + (off(entry) ? " (off)" : ""), start(entry), entry.does()));
        }
        return new Line(List.copyOf(parts));
    }

    /** More about a command or a group, else the commands that fit what was typed. */
    public List<Line> about(String topic) {
        String text = topic.strip().toLowerCase(Locale.ROOT).replaceFirst("^/?(sbu\\s+)?", "");
        if (text.isEmpty()) return overview();
        var group = Arrays.stream(Group.values()).filter(g -> g.word().equals(text)).findFirst();
        if (group.isPresent()) {
            var lines = new ArrayList<Line>();
            lines.add(Line.of(Part.plain(group.get().title + ": " + group.get().line)));
            CommandTable.in(group.get()).forEach(entry -> lines.add(row(entry)));
            return lines;
        }
        var entry = CommandTable.of(text);
        if (entry.isPresent()) return forms(entry.get());
        Id owner = running.get().get(text);
        if (owner != null) {
            return List.of(Line.of(new Part("/sbu " + text, "/sbu " + text + " ", ""), Part.plain("  " + names.apply(owner))));
        }
        var found = search(text);
        if (found.size() == 1) return forms(found.getFirst());
        if (found.isEmpty()) {
            var first = CommandTable.of(text.split("\\s+", 2)[0]);
            if (first.isPresent()) return forms(first.get());
        }
        var lines = new ArrayList<Line>();
        found.forEach(e -> lines.add(row(e)));
        if (found.isEmpty()) {
            lines.add(Line.of(Part.plain("No command for \"" + topic.strip() + "\". Look in "),
                    new Part("/sbu settings " + topic.strip(), "/sbu settings " + topic.strip(), "Search the settings")));
        }
        return lines;
    }

    private List<Line> forms(Entry entry) {
        var lines = new ArrayList<Line>();
        lines.add(Line.of(new Part("/sbu " + entry.word(), start(entry), entry.does()), Part.plain("  " + entry.does())));
        unavailable(entry.word()).ifPresent(a -> lines.add(Line.of(new Part(a.text(), a.fill(), ""))));
        for (Form form : entry.forms()) {
            String command = "/sbu " + (entry.word() + " " + form.syntax()).strip();
            lines.add(Line.of(new Part(command, "/sbu " + (entry.word() + " " + form.fill()).stripLeading(),
                    form.open() ? "For example /sbu " + entry.word() + " " + form.example() : form.does()),
                    Part.plain("  " + form.does())));
        }
        return lines;
    }

    private Line row(Entry entry) {
        return Line.of(new Part("/sbu " + entry.word(), start(entry), "Click to fill it in"),
                Part.plain("  " + entry.does() + (off(entry) ? " (off)" : "")));
    }

    /** A command that says nothing by itself gets a space, ready for more. */
    private static String start(Entry entry) {
        return "/sbu " + entry.word() + (entry.forms().stream().anyMatch(f -> f.syntax().isEmpty()) ? "" : " ");
    }

    private static List<Entry> search(String text) {
        var words = new LinkedHashMap<String, Entry>();
        for (Entry entry : CommandTable.ALL) {
            words.put(entry.word(), entry);
        }
        for (Entry entry : CommandTable.ALL) {
            entry.other().forEach(word -> words.putIfAbsent(word, entry));
        }
        if (words.containsKey(text)) {
            return words.get(text).word().equals(text) ? List.of(words.get(text))
                    : CommandTable.ALL.stream().filter(e -> e.other().contains(text)).toList();
        }
        var found = new LinkedHashSet<Entry>();
        for (Entry entry : CommandTable.ALL) {
            String all = entry.word() + " " + entry.does().toLowerCase(Locale.ROOT) + " " + String.join(" ", entry.other());
            if (Arrays.stream(text.split("\\s+")).allMatch(all::contains)) found.add(entry);
        }
        if (found.isEmpty()) Nearest.of(text, words.keySet()).ifPresent(word -> found.add(words.get(word)));
        return List.copyOf(found);
    }

    /** What to offer after {@code /sbu help}. */
    public List<String> topics() {
        var out = new ArrayList<String>();
        for (Group group : Group.values()) out.add(group.word());
        CommandTable.ALL.stream().map(Entry::word).filter(word -> !out.contains(word)).sorted().forEach(out::add);
        return out;
    }

    // ---- Answers --------------------------------------------------------------------------------

    /** Why a command's feature does not run now; empty when it runs or the command needs none. */
    public Optional<Answer> unavailable(String word) {
        var entry = CommandTable.of(word).orElse(null);
        if (entry == null || entry.feature().isEmpty()) return Optional.empty();
        return unavailable(entry.word(), entry.feature().get(), entry.place());
    }

    public Optional<Answer> unavailable(String word, Id feature, String place) {
        String name = names.apply(feature);
        return switch (state(feature)) {
            case ACTIVE -> Optional.empty();
            case FAILED -> Optional.of(new Answer(name + " stopped after an error. See /sbu diagnostics", "/sbu diagnostics"));
            case ENABLED -> Optional.of(new Answer("/sbu " + word + " works " + (place.isEmpty() ? "somewhere else" : place), ""));
            case DISABLED -> Optional.of(paused.getAsBoolean()
                    ? new Answer("The mod is paused. Go on with /sbu pause off", "/sbu pause off")
                    : new Answer(name + " is off. Turn it on in /sbu settings " + name, "/sbu settings " + name));
        };
    }

    private FeatureState state(Id feature) {
        try {
            return states.apply(feature);
        } catch (IllegalArgumentException unknown) {
            return FeatureState.DISABLED;
        }
    }

    /** Whether the feature behind a command is switched off. */
    public boolean off(String word) {
        return CommandTable.of(word).filter(this::off).isPresent();
    }

    private boolean off(Entry entry) {
        return !paused.getAsBoolean() && entry.feature().filter(id -> state(id) == FeatureState.DISABLED).isPresent();
    }

    /** For a first word that no running command has. */
    Answer unknown(String line) {
        String[] parts = line.strip().split("\\s+", 2);
        String word = parts[0].toLowerCase(Locale.ROOT);
        if (CommandTable.of(word).isPresent()) {
            var why = unavailable(word);
            if (why.isPresent()) return why.get();
            if (parts[0].equals(word)) return new Answer("/sbu " + word + " is not ready yet", "");
            // Minecraft reads our own words only in small letters.
            return new Answer("No command /sbu " + parts[0] + ". Did you mean /sbu " + word + "?",
                    "/sbu " + word + (parts.length > 1 ? " " + parts[1] : ""));
        }
        var fits = CommandTable.ALL.stream().filter(e -> e.other().contains(word)).toList();
        // One word for two things: say both. With more words after it, the player has used the first one before.
        if (fits.size() > 1 && parts.length == 1) {
            var both = new StringBuilder("No command /sbu " + word);
            for (Entry entry : fits) both.append(". /sbu ").append(entry.word()).append(": ").append(entry.does());
            return new Answer(both.toString(), "/sbu " + fits.getFirst().word());
        }
        var meant = meant(word);
        if (meant.isEmpty()) return new Answer("No command /sbu " + word + ". See /sbu help", "/sbu help");
        String fill = ("/sbu " + meant.get() + (parts.length > 1 ? " " + parts[1] : ""));
        return new Answer("No command /sbu " + word + ". Did you mean /sbu " + meant.get() + "?", fill);
    }

    /** Running commands count before the others, and a command's name before the words that mean the same. */
    private Optional<String> meant(String word) {
        for (Entry entry : CommandTable.ALL) {
            if (entry.other().contains(word)) return Optional.of(entry.word());
        }
        var words = new LinkedHashSet<>(running.get().keySet());
        CommandTable.ALL.stream().filter(e -> !off(e)).map(Entry::word).forEach(words::add);
        CommandTable.ALL.stream().map(Entry::word).forEach(words::add);
        return Nearest.of(word, words);
    }

    /**
     * For a line one of our own commands cannot use: something is missing, wrong or too much.
     *
     * @param line everything after {@code /sbu}
     */
    public static Answer wrong(String line) {
        String[] words = line.strip().split("\\s+");
        var entry = CommandTable.of(words[0]).orElse(null);
        if (entry == null) return new Answer("See /sbu help", "/sbu help");
        String command = "/sbu " + entry.word();
        List<String> typed = List.of(words).subList(1, words.length);
        int fits = 0;
        for (Form form : entry.forms()) fits = Math.max(fits, shared(form.fixed(), typed));
        String done = (command + " " + String.join(" ", typed.subList(0, fits))).strip();
        var next = new LinkedHashSet<String>();
        Form open = null;
        boolean complete = false;
        for (Form form : entry.forms()) {
            var fixed = form.fixed();
            if (shared(fixed, typed) < fits) continue;
            if (fixed.size() > fits) next.add(fixed.get(fits).toLowerCase(Locale.ROOT));
            else if (form.open() && open == null) open = form;
            else complete |= !form.open();
        }
        String wrong = typed.size() > fits ? typed.get(fits) : "";
        if (wrong.isEmpty() && open != null) {
            return new Answer(done + " needs " + open.needs() + ": " + command + " " + open.example(), done + " ");
        }
        var meant = wrong.isEmpty() ? Optional.<String>empty() : Nearest.of(wrong, next);
        if (meant.isPresent()) {
            String fixed = done + " " + meant.get();
            String rest = String.join(" ", typed.subList(fits + 1, typed.size()));
            return new Answer("No " + done + " " + wrong + ". Did you mean " + fixed + "?", (fixed + " " + rest).strip());
        }
        if (open != null) {
            return new Answer("Cannot use \"" + String.join(" ", typed.subList(fits, typed.size())) + "\" here. Try "
                    + command + " " + open.example(), done + " ");
        }
        if (complete && next.isEmpty()) return new Answer("Type only " + done, done);
        String help = "/sbu help " + entry.word();
        return wrong.isEmpty() ? new Answer(done + " needs one more word: " + choices(next), done + " ")
                : new Answer("No " + done + " " + wrong + ". See " + help, help);
    }

    private static String choices(java.util.Collection<String> words) {
        var some = words.stream().limit(4).toList();
        return some.size() == 1 ? some.getFirst() : String.join(", ", some.subList(0, some.size() - 1)) + " or " + some.getLast();
    }

    private static int shared(List<String> fixed, List<String> typed) {
        int n = 0;
        while (n < fixed.size() && n < typed.size() && fixed.get(n).equalsIgnoreCase(typed.get(n))) n++;
        return n;
    }

    /** For a command whose words are read elsewhere: what is missing or unknown by the table; empty when it can run. */
    public static Optional<Answer> check(String word, String input) {
        var entry = CommandTable.of(word).orElse(null);
        if (entry == null) return Optional.empty();
        List<String> typed = input.isBlank() ? List.of() : List.of(input.strip().split("\\s+"));
        boolean fixed = entry.forms().stream().noneMatch(form -> form.open() && form.fixed().isEmpty());
        if (fixed && !typed.isEmpty() && entry.forms().stream().map(Form::fixed)
                .noneMatch(words -> !words.isEmpty() && words.getFirst().equalsIgnoreCase(typed.getFirst()))) {
            return Optional.of(wrong(word + " " + input));
        }
        boolean needs = false;
        for (Form form : entry.forms()) {
            if (form.fixed().size() != typed.size() || shared(form.fixed(), typed) != typed.size()) continue;
            if (!form.open()) return Optional.empty();
            needs = true;
        }
        return needs ? Optional.of(wrong(word + " " + input)) : Optional.empty();
    }

    /** Our own words as the command knows them: {@code tag remove Bob} is {@code tag Bob off}. */
    public static String translate(String word, String input) {
        return CommandTable.translate(word, input.strip());
    }

    /** An error of ours as a sentence: they are written small because editors show them after a name. */
    public static String sentence(String text) {
        if (text == null || text.isBlank()) return "That did not work";
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
