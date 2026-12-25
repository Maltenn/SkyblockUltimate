package io.github.maltenn.skyblockultimate.core.storage;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.Gson;
import io.github.maltenn.skyblockultimate.api.skyblock.PetHistory;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** Bounded write frequency even when the tab updates continuously. No XP clock survives a restart. */
public final class PetStore implements PetHistory {
    private record Snapshot(int version, Map<String, PetReading> profiles) { }

    private final Gson gson = new Gson();
    private final Map<String, PetReading> profiles = new HashMap<>();
    private final Path file;
    private final SaveSlot saves;
    private int pending;

    public PetStore(Path file, Executor io, Consumer<String> problems) {
        this.file = file;
        saves = new SaveSlot(io, e -> problems.accept("Cannot save pet history: " + e));
        try {
            saves.read(file, this::valid).ifPresent(bytes -> profiles.putAll(decode(bytes).profiles()));
        } catch (IOException | RuntimeException e) {
            problems.accept("Cannot read pet history: " + e);
        }
    }

    private Snapshot decode(byte[] bytes) {
        return gson.fromJson(new String(bytes, UTF_8), Snapshot.class);
    }

    private boolean valid(byte[] bytes) {
        try {
            Snapshot data = decode(bytes);
            return data.version() == 1 && data.profiles().values().stream()
                    .allMatch(p -> p != null && p.name() != null && p.level() >= 0 && p.level() <= 200);
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Override
    public Optional<PetReading> last(String profile) {
        return Optional.ofNullable(profiles.get(profile));
    }

    @Override
    public void remember(String profile, PetReading reading) {
        if (!reading.equals(profiles.put(profile, reading)) && pending == 0) {
            pending = 100;
        }
    }

    public void tick() {
        if (pending > 0 && --pending == 0) {
            saves.later(file, snapshot());
        }
    }

    public void flush() {
        if (pending > 0) {
            pending = 0;
            saves.now(file, snapshot());
        } else {
            saves.flush();
        }
    }

    private byte[] snapshot() {
        return gson.toJson(new Snapshot(1, profiles)).getBytes(UTF_8);
    }
}
