package io.github.maltenn.skyblockultimate.domain.chat;

import static io.github.maltenn.skyblockultimate.domain.chat.ChatHistoryLog.JSON;
import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** All operations use the same single-threaded IO queue, including a quick reconnect after saving. */
public record ChatHistoryStore(Path folder, Executor io, Consumer<String> problems) {
    private record Header(int v, String scope, long saved) {}
    public record Stats(int count, int bytes) {}

    public void save(ChatHistoryScope scope, List<ChatHistoryEntry> entries) {
        var copy = List.copyOf(entries);
        io.execute(() -> {
            try {
                StringBuilder body = new StringBuilder(JSON.toJson(new Header(1, scope.key(),
                        System.currentTimeMillis()))).append('\n');
                int remaining = ChatHistoryLimits.MAX_FILE_BYTES - body.toString().getBytes(UTF_8).length;
                for (var entry : copy) {
                    String line = JSON.toJson(entry);
                    remaining -= line.getBytes(UTF_8).length + 1;
                    if (remaining < 0) break;
                    body.append(line).append('\n');
                }
                AtomicFiles.write(folder.resolve(scope.fileName()), body.toString().getBytes(UTF_8));
                try (var paths = Files.list(folder)) {
                    var expired = paths.filter(path -> path.getFileName().toString().matches("[a-f0-9]{8}-[a-z0-9._-]*[.]jsonl"))
                            .sorted(Comparator.comparingLong((Path path) -> path.toFile().lastModified()).reversed())
                            .skip(ChatHistoryLimits.MAX_SCOPES).toList();
                    for (Path path : expired) delete(path);
                }
            } catch (IOException | RuntimeException e) {
                problems.accept("Cannot save chat history: " + e);
            }
        });
    }

    private Optional<String> read(ChatHistoryScope scope) {
        try {
            return AtomicFiles.readExpendable(folder.resolve(scope.fileName()), bytes -> {
                try {
                    if (bytes.length > ChatHistoryLimits.MAX_FILE_BYTES) return false;
                    String first = new String(bytes, UTF_8).lines().findFirst().orElseThrow();
                    Header header = JSON.fromJson(first, Header.class);
                    if (header.v() == 1 && scope.key().equals(header.scope())) return true;
                } catch (RuntimeException ignored) {
                    // Let AtomicFiles try the previous version.
                }
                problems.accept("Invalid chat history header");
                return false;
            }).map(bytes -> new String(bytes, UTF_8));
        } catch (IOException | RuntimeException e) {
            problems.accept("Cannot load chat history: " + e);
            return Optional.empty();
        }
    }

    public CompletableFuture<List<ChatHistoryEntry>> load(ChatHistoryScope scope) {
        return CompletableFuture.supplyAsync(() -> read(scope).stream().flatMap(String::lines).skip(1)
                .map(this::parse).flatMap(Optional::stream).toList(), io);
    }

    private Optional<ChatHistoryEntry> parse(String line) {
        try {
            return Optional.of(JSON.fromJson(line, ChatHistoryEntry.class));
        } catch (RuntimeException e) {
            problems.accept("Skipped damaged chat history entry");
            return Optional.empty();
        }
    }

    public CompletableFuture<Stats> stats(ChatHistoryScope scope) {
        return CompletableFuture.supplyAsync(() -> read(scope).map(body ->
                new Stats((int) body.lines().skip(1).filter(line -> parse(line).isPresent()).count(),
                        body.getBytes(UTF_8).length)).orElse(new Stats(0, 0)), io);
    }

    public CompletableFuture<Boolean> clear(ChatHistoryScope scope) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                delete(folder.resolve(scope.fileName()));
                return true;
            } catch (IOException | RuntimeException e) {
                problems.accept("Cannot clear chat history: " + e);
                return false;
            }
        }, io);
    }

    private static void delete(Path path) throws IOException {
        Files.deleteIfExists(AtomicFiles.backupOf(path));
        Files.deleteIfExists(path);
    }

    public void flush() {
        CompletableFuture.runAsync(() -> {}, io).join();
    }
}
