package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.BingoPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.stream.Stream;

/** The whole card: 5 by 5 goals and the rows, columns and the diagonal that pay a bonus. Immutable. */
record BingoSheet(List<BingoGoal> goals, List<Line> lines, long seen) {
    /** An extreme or secret Bingo lasts 14 days, and nothing on a card outlives its event. */
    static final long LIFE = 16 * 86_400_000L;
    static final BingoSheet EMPTY = new BingoSheet(List.of(), List.of(), 0);

    private static final String BREAK = "\n";
    private static final String CELL = "\t";

    /** A bonus not earned yet. Index 0 to 4 for a row or column, 0 for the diagonal. */
    record Line(char kind, int index, int points) {
        boolean holds(BingoGoal goal) {
            return switch (kind) {
                case 'R' -> goal.row() == index;
                case 'C' -> goal.column() == index;
                default -> goal.row() + goal.column() == 4;
            };
        }

        String label() {
            return switch (kind) {
                case 'R' -> "Row " + (index + 1);
                case 'C' -> "Column " + (index + 1);
                default -> "Diagonal";
            };
        }
    }

    /** @param community whether the line also waits for its community goal */
    record Near(Line line, List<BingoGoal> left, boolean community) {
        int count() {
            return left.size() + (community ? 1 : 0);
        }
    }

    BingoSheet {
        goals = List.copyOf(goals);
        lines = List.copyOf(lines);
    }

    static boolean card(Menu menu) {
        return TITLE.compiled().matcher(menu.title()).matches();
    }

    static BingoSheet read(Menu menu, long now) {
        var goals = new ArrayList<BingoGoal>();
        var lines = new ArrayList<Line>();
        for (var item : menu.items()) {
            if (item.slot() >= 54) continue;
            goal(item, now).ifPresent(goals::add);
            line(item).filter(l -> !lines.contains(l)).ifPresent(lines::add);
        }
        return goals.isEmpty() ? EMPTY : new BingoSheet(goals, lines, now);
    }

    private static Optional<BingoGoal> goal(MenuItem item, long now) {
        int from = -1;
        boolean community = false;
        for (int i = 0; i < item.lore().size() && from < 0; i++) {
            var type = TYPE.compiled().matcher(item.lore().get(i).strip());
            if (!type.matches()) continue;
            community = type.group("type").equals("Community");
            from = i + 1;
        }
        if (from < 0 || item.name().isBlank()) return Optional.empty();
        int[] block = block(item.lore(), from);
        String text = String.join(" ", item.lore().subList(block[0], block[1])).replaceAll("\\s+", " ").strip();
        boolean done = item.lore().stream().anyMatch(l -> DONE.compiled().matcher(l).matches());
        double top = -1;
        String tier = "";
        for (String line : item.lore().subList(block[1], item.lore().size())) {
            if (!community) break;
            var place = TOP.compiled().matcher(line);
            if (place.matches()) top = Double.parseDouble(place.group("percent"));
            var next = TIER.compiled().matcher(line.strip());
            if (next.matches()) tier = next.group("tier");
        }
        var hint = NEXT_HINT.compiled().matcher(text);
        boolean secret = hint.matches();
        long hintAt = secret && hint.group("other") == null ? now + millis(hint) : 0;
        boolean hidden = !done && (secret || UNREVEALED.compiled().matcher(text).matches());
        return Optional.of(new BingoGoal(item.slot(), clean(item.name()), clean(text), community, done, hidden,
                hidden ? hintAt : 0, top, -1, tier));
    }

    /** The first run of lines with text at or after this one: from, to. */
    static int[] block(List<String> lore, int from) {
        while (from < lore.size() && lore.get(from).isBlank()) from++;
        int to = from;
        while (to < lore.size() && !lore.get(to).isBlank()) to++;
        return new int[] {from, to};
    }

    /** Where our lines go in a goal's tooltip: after the last line of what to do. */
    static int textEnd(List<String> lore) {
        for (int i = 0; i < lore.size(); i++) {
            if (TYPE.compiled().matcher(lore.get(i).strip()).matches()) return block(lore, i + 1)[1] - 1;
        }
        return lore.size() - 1;
    }

    private static Optional<Line> line(MenuItem item) {
        var row = ROW.compiled().matcher(item.name());
        var column = COLUMN.compiled().matcher(item.name());
        char kind;
        int index = 0;
        if (row.matches()) {
            kind = 'R';
            index = Integer.parseInt(row.group("number")) - 1;
        } else if (column.matches()) {
            kind = 'C';
            index = Integer.parseInt(column.group("number")) - 1;
        } else if (DIAGONAL.compiled().matcher(item.name()).matches()) {
            kind = 'D';
        } else return Optional.empty();
        // The pane sits beside its row or below its column. Anywhere else the card is not laid out as we think.
        if (kind == 'R' ? item.slot() / 9 != index : item.slot() / 9 != 5 || kind == 'C' && item.slot() % 9 - 2 != index) {
            return Optional.empty();
        }
        if (item.lore().stream().noneMatch(l -> BONUS_OPEN.compiled().matcher(l).matches())) return Optional.empty();
        int points = 0;
        for (String text : item.lore()) {
            var match = POINTS.compiled().matcher(text);
            if (!match.matches()) continue;
            if (points > 0) return Optional.of(new Line(kind, index, 0));
            points = Integer.parseInt(match.group("points"));
        }
        return Optional.of(new Line(kind, index, points));
    }

    private static long millis(Matcher time) {
        return 1000 * (part(time, "d") * 86400 + part(time, "h") * 3600 + part(time, "m") * 60 + part(time, "s"));
    }

    private static long part(Matcher time, String unit) {
        String count = time.group(unit);
        return count == null ? 0 : Long.parseLong(count);
    }

    boolean empty() {
        return goals.isEmpty();
    }

    boolean old(long now) {
        return now - seen > LIFE || seen - now > LIFE;
    }

    BingoSheet since(BingoSheet before, boolean again) {
        return new BingoSheet(goals.stream().map(g -> g.since(before.at(g.slot()).orElse(null), again)).toList(), lines, seen);
    }

    Optional<BingoGoal> at(int slot) {
        return goals.stream().filter(g -> g.slot() == slot).findFirst();
    }

    /** What tells this goal from the others: its name, or what it asks for where two goals have one name. */
    String title(BingoGoal goal) {
        boolean twin = !goal.text().isEmpty() && personal().anyMatch(g -> g.slot() != goal.slot() && g.name().equals(goal.name()));
        return !twin ? goal.name() : goal.text().endsWith(".") ? goal.text().substring(0, goal.text().length() - 1) : goal.text();
    }

    /**
     * The chat says a personal goal by its name. Empty if nothing changes, and while two open goals have that name: the
     * menu says on the next look which one it was.
     */
    Optional<BingoSheet> finish(String name) {
        var open = personal().filter(g -> !g.done() && g.name().equals(name)).toList();
        return open.size() != 1 ? Optional.empty() : Optional.of(open.getFirst()).map(done -> {
            var next = new BingoSheet(goals.stream().map(g -> g == done ? g.finish() : g).toList(), lines, seen);
            // A line may still wait for its community goal. The menu says so on the next look.
            return new BingoSheet(next.goals, lines.stream().filter(l -> !next.left(l).isEmpty()).toList(), seen);
        });
    }

    Stream<BingoGoal> personal() {
        return goals.stream().filter(g -> !g.community());
    }

    long done() {
        return personal().filter(BingoGoal::done).count();
    }

    long total() {
        return personal().count();
    }

    private List<BingoGoal> left(Line line) {
        return personal().filter(g -> !g.done() && line.holds(g)).toList();
    }

    /** What a line still waits for. Each has one community goal, the diagonal the one in the middle. Empty unless all five of its goals were read and their state is known. */
    private Optional<Near> near(Line line) {
        var cells = goals.stream().filter(line::holds).toList();
        var shared = cells.stream().filter(BingoGoal::community).toList();
        if (cells.size() != 5 || shared.size() != 1) return Optional.empty();
        if (shared.stream().anyMatch(g -> g.reached().isEmpty())) return Optional.empty();
        return Optional.of(new Near(line, left(line), shared.stream().anyMatch(g -> !g.reached().orElseThrow())));
    }

    /** The bonus with the fewest goals left, the richer one of two. */
    Optional<Near> nearest() {
        return lines.stream().map(this::near).flatMap(Optional::stream).filter(n -> !n.left().isEmpty())
                .min(Comparator.comparingInt(Near::count).thenComparingInt(n -> -n.line().points()));
    }

    /** The first moment at which a hidden personal goal gets a hint, 0 if none is known. */
    long nextHint() {
        return personal().filter(g -> g.hidden() && g.hintAt() > 0).mapToLong(BingoGoal::hintAt).min().orElse(0);
    }

    private static String clean(String text) {
        return text.replace('\t', ' ').replace('\n', ' ').strip();
    }

    String encode() {
        var text = new StringBuilder().append(seen);
        for (var g : goals) {
            text.append(BREAK).append(String.join(CELL, "G", "" + g.slot(), g.name(), g.text(),
                    (g.community() ? "c" : "") + (g.done() ? "d" : "") + (g.hidden() ? "h" : ""), "" + g.hintAt(),
                    "" + g.top(), "" + g.topBefore(), g.tier()));
        }
        for (var l : lines) text.append(BREAK).append(String.join(CELL, "" + l.kind(), "" + l.index(), "" + l.points()));
        return text.toString();
    }

    /** Damaged text is no card: the menu fills it again. */
    static BingoSheet decode(String text) {
        try {
            String[] rows = text.split(BREAK);
            var goals = new ArrayList<BingoGoal>();
            var lines = new ArrayList<Line>();
            for (int i = 1; i < rows.length; i++) {
                String[] f = rows[i].split(CELL, -1);
                if (f[0].equals("G")) {
                    var goal = new BingoGoal(Integer.parseInt(f[1]), f[2], f[3], f[4].contains("c"), f[4].contains("d"),
                            f[4].contains("h"), Long.parseLong(f[5]), Double.parseDouble(f[6]), Double.parseDouble(f[7]), f[8]);
                    if (goal.slot() < 0 || goal.slot() >= 54 || goal.name().isBlank()
                            || !Double.isFinite(goal.top()) || !Double.isFinite(goal.topBefore())) return EMPTY;
                    goals.add(goal);
                } else if (f[0].length() == 1 && "RCD".contains(f[0])) {
                    lines.add(new Line(f[0].charAt(0), Integer.parseInt(f[1]), Integer.parseInt(f[2])));
                } else return EMPTY;
            }
            return goals.isEmpty() ? EMPTY : new BingoSheet(goals, lines, Long.parseLong(rows[0]));
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException damaged) {
            return EMPTY;
        }
    }
}
