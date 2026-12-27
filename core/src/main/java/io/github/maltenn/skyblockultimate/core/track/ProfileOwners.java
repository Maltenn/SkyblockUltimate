package io.github.maltenn.skyblockultimate.core.track;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Two Minecraft accounts can play in one co-op, whose profile id is the same for both. The first account that joins a
 * profile owns the plain key and everything saved under it so far, which is every key of a player with one account. Any
 * other account gets a key of its own ({@link Profiles#member}) and with it files and readings of its own.
 *
 * <p>The owner stands in {@code trackers/<profile>.owner}, apart from the numbers, so a damaged save cannot make
 * somebody else its owner. Without a real account (an offline start) the plain key is used and nobody becomes an owner.
 *
 * <p>While that note is there and cannot be read, such as held by a virus scanner, nobody knows whose numbers the plain
 * key has, so there is no key and the caller asks again. After {@link #TRIES} the plain key is used when no other account
 * has left anything here. With another one there stays no key: a wrong guess would mix two players or hide one's numbers.
 */
public final class ProfileOwners {
    /** Once a second, so half a minute. */
    static final int TRIES = 30;

    private final Path folder;
    private final Consumer<String> problems;
    private final Map<String, UUID> owners = new HashMap<>();
    /** How often the note of a profile could not be read. */
    private final Map<String, Integer> failed = new HashMap<>();
    private UUID account;

    public ProfileOwners(Path folder, Consumer<String> problems) {
        this.folder = folder;
        this.problems = problems;
    }

    /** By id, so a new name changes nothing. */
    public void account(UUID id) {
        // Hypixel lets in real accounts only, and those have random ids. One made from an offline name is nobody.
        UUID next = id != null && id.version() == 4 ? id : null;
        // Every warp says who plays. Only another account has to wait again.
        if (!java.util.Objects.equals(account, next)) failed.clear();
        account = next;
    }

    /** Whether {@link #key} gave up on a note that cannot be read: it needs the player. */
    public boolean stuck(String profile) {
        return failed.getOrDefault(profile, 0) >= TRIES;
    }

    /**
     * The key for this profile, as Hypixel names it or with the prefix of the Alpha network. Null while it cannot be
     * told whose numbers are there: ask again in a second.
     */
    public String key(String profile) {
        if (account == null || Profiles.isMember(profile)) return profile;
        String own = Profiles.member(profile, account);
        Path file = folder.resolve(own + ".json");
        // Whoever has a file of its own stays with it, whatever happened to the note about the owner.
        if (Files.exists(file) || Files.exists(AtomicFiles.backupOf(file))) return own;
        UUID owner = owners.get(profile);
        if (owner == null) {
            try {
                owner = read(profile);
            } catch (IOException held) {
                int tries = failed.merge(profile, 1, Integer::sum);
                if (tries == 1) problems.accept("Cannot read whose profile this is: " + held.getClass().getSimpleName());
                return tries >= TRIES && !others(profile) ? profile : null;
            }
            failed.remove(profile);
        }
        return owner.equals(account) ? profile : own;
    }

    /** Whether another account has played here, going by the names of the files and the notes of other profiles. */
    private boolean others(String profile) {
        String mine = Profiles.member("", account);
        try (var files = Files.list(folder)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                String name = file.getFileName().toString();
                if (name.endsWith(".owner") && !name.equals(profile + ".owner")) {
                    if (foreign(file)) return true;
                } else if (name.endsWith(".json")) {
                    String key = name.substring(0, name.length() - ".json".length());
                    if (Profiles.isMember(key) && !key.endsWith(mine)) return true;
                    if (key.startsWith(TrackerStore.ACCOUNT + "-") && !key.endsWith(account.toString())
                            && parse(key.substring(TrackerStore.ACCOUNT.length() + 1)) != null) return true;
                }
            }
            return false;
        } catch (IOException | java.io.UncheckedIOException unreadable) {
            // Then the numbers cannot be read either, and there is nothing to mix.
            return false;
        }
    }

    private boolean foreign(Path note) {
        try {
            UUID owner = parse(text(note));
            return owner != null && !owner.equals(account);
        } catch (IOException held) {
            return false;
        }
    }

    /** The owner, after making this account the owner when there is none. */
    private UUID read(String profile) throws IOException {
        Path note = folder.resolve(profile + ".owner");
        UUID owner;
        try {
            owner = parse(text(note));
        } catch (NoSuchFileException none) {
            owner = null;
        }
        if (owner == null) owner = claim(note);
        owners.put(profile, owner);
        return owner;
    }

    private UUID claim(Path note) throws IOException {
        boolean raced = false;
        try {
            Files.createDirectories(folder);
            try {
                // Fails when a second game on this computer was a moment faster.
                Files.writeString(note, account.toString(), UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            } catch (FileAlreadyExistsException there) {
                raced = true;
            }
        } catch (IOException e) {
            problems.accept("Cannot note whose profile this is: " + e.getClass().getSimpleName());
        }
        if (raced) {
            UUID other = parse(text(note));
            if (other != null) return other;
            try {
                AtomicFiles.write(note, account.toString().getBytes(UTF_8));
            } catch (IOException e) {
                problems.accept("Cannot note whose profile this is: " + e.getClass().getSimpleName());
            }
        }
        return account;
    }

    /** Every byte is a letter here. As UTF-8 a damaged note could not be read at all, and so never be written again. */
    private static String text(Path note) throws IOException {
        return Files.readString(note, ISO_8859_1);
    }

    private static UUID parse(String text) {
        try {
            return UUID.fromString(text.strip());
        } catch (IllegalArgumentException damaged) {
            return null;
        }
    }
}
