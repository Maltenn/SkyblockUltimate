package io.github.maltenn.skyblockultimate.domain.command;

import io.github.maltenn.skyblockultimate.api.command.CommandCompletions;
import io.github.maltenn.skyblockultimate.api.command.Completion;
import io.github.maltenn.skyblockultimate.api.command.CompletionQuery;
import io.github.maltenn.skyblockultimate.api.command.CompletionSource;
import io.github.maltenn.skyblockultimate.domain.command.SkyblockCompletions.Candidate;
import io.github.maltenn.skyblockultimate.domain.command.SkyblockCompletions.Options;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class CompletionEngine implements CommandCompletions {
    private final Map<String, List<CompletionSource>> sources = new HashMap<>();
    private final SkyblockCompletions builtins;
    private final CompletionMemory memory;

    public CompletionEngine(SkyblockCompletions builtins, CompletionMemory memory) {
        this.builtins = builtins;
        this.memory = memory;
    }

    @Override
    public Registration register(String command, CompletionSource source) {
        String key = SkyblockCompletions.canonical(command);
        var bucket = sources.computeIfAbsent(key, _ -> new ArrayList<>());
        CompletionSource unique = source::candidates;
        bucket.add(unique);
        return () -> bucket.remove(unique);
    }

    public void sent(String command, Options options) {
        memory.enabled(options.learn());
        String input = command.startsWith("/") ? command : "/" + command;
        CommandLine.parse(input, input.length()).ifPresent(line -> builtins.sent(line, options));
    }

    public Optional<CompletionResult> complete(String input, int cursor, Options options) {
        memory.enabled(options.learn());
        return CommandLine.parse(input, cursor).flatMap(line -> {
            String cmd = SkyblockCompletions.canonical(line.command());
            if (cmd.equals("sbu") || !options.accepts(cmd)) return Optional.empty();
            var query = new CompletionQuery(cmd, line.argIndex(), line.prefix(), line.previousArgs());
            boolean amount = cmd.equals("gfs") && line.argIndex() == 1;
            var top = new Top(options.limit(), new FuzzyRank(line.prefix(), options.fuzzy() && !amount),
                    memory.scores(builtins.profile, cmd), cmd.equals("warp"));
            for (Candidate candidate : builtins.candidates(query)) top.offer(candidate);
            for (Candidate candidate : builtins.fallback(query)) top.offer(candidate);
            for (var source : sources.getOrDefault(cmd, List.of())) {
                for (Completion value : source.candidates(query)) top.offer(new Candidate(value));
            }
            if (top.size == 0) return Optional.empty();
            List<Completion> results = new ArrayList<>(top.size);
            for (int i = 0; i < top.size; i++) {
                Completion value = top.rows[i].value();
                results.add(options.tooltips() ? value
                        : new Completion(value.text(), Optional.empty(), value.boost(), value.dim()));
            }
            return Optional.of(new CompletionResult(line.start(), results));
        });
    }

    /** Keep only winners. No per-hit allocation or sorting of the full item table. */
    private static final class Top {
        private final Candidate[] rows;
        private final int[] scores;
        private final double[] uses;
        private final FuzzyRank rank;
        private final Map<String, Double> history;
        private int size;
        private final boolean warp;

        Top(int limit, FuzzyRank rank, Map<String, Double> history, boolean warp) {
            this.warp = warp;
            rows = new Candidate[limit];
            scores = new int[limit];
            uses = new double[limit];
            this.rank = rank;
            this.history = history;
        }

        void offer(Candidate row) {
            int score = rank.score(row.key());
            if (row.alternative() != null) score = Math.max(score, rank.score(row.alternative()));
            if (score == 0) return;
            Double count = history.get(row.lower());
            double use = count == null ? 0 : count;
            if (size == rows.length && !better(row, score, use, size - 1)) return;
            int pos = 0;
            while (pos < size && !better(row, score, use, pos)) {
                if (rows[pos].lower().equals(row.lower())) return;
                pos++;
            }
            int end = pos;
            while (end < size && !rows[end].lower().equals(row.lower())) end++;
            if (end == size && size < rows.length) size++;
            int length = Math.min(end, size - 1) - pos;
            System.arraycopy(rows, pos, rows, pos + 1, length);
            System.arraycopy(scores, pos, scores, pos + 1, length);
            System.arraycopy(uses, pos, uses, pos + 1, length);
            rows[pos] = row;
            scores[pos] = score;
            uses[pos] = use;
        }

        boolean better(Candidate row, int score, double use, int index) {
            if (score != scores[index]) return score > scores[index];
            Candidate other = rows[index];
            // The current island stays last among equally good matches, even for a frequent warp.
            if (warp && (row.value().boost() == -10) != (other.value().boost() == -10)) {
                return row.value().boost() != -10;
            }
            boolean first = row.value().boost() >= SkyblockCompletions.FIRST;
            if (first != (other.value().boost() >= SkyblockCompletions.FIRST)) return first;
            if (use != uses[index]) return use > uses[index];
            if (row.value().boost() != other.value().boost()) return row.value().boost() > other.value().boost();
            // Warp ids are short labels. Keep equal destinations alphabetical (galatea, garden).
            int length = warp ? 0 : row.lower().length() - other.lower().length();
            return length != 0 ? length < 0 : row.lower().compareTo(other.lower()) < 0;
        }
    }
}
