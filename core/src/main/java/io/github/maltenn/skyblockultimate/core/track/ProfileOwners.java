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
 */
public final class ProfileOwners {
    private final Path folder;
    private final Consumer<String> problems;
    private final Map<String, UUID> owners = new HashMap<>();
    private UUID account;

    public ProfileOwners(Path folder, Consumer<String> problems) {
        this.folder = folder;
        this.problems = problems;
    }

    /** By id, so a new name changes nothing. */
    public void account(UUID id) {
        // Hypixel lets in real accounts only, and those have random ids. One made from an offline name is nobody.
        account = id != null && id.version() == 4 ? id : null;
    }

    /** The key for this profile, as Hypixel names it or with the prefix of the Alpha network. */
    public String key(String profile) {
        if (account == null || Profiles.isMember(profile)) return profile;
        String own = Profiles.member(profile, account);
        Path file = folder.resolve(own + ".json");
        // Whoever has a file of its own stays with it, whatever happened to the note about the owner.
        if (Files.exists(file) || Files.exists(AtomicFiles.backupOf(file))) return own;
        UUID owner = owners.get(profile);
        if (owner == null) owner = read(profile);
        return owner == null || owner.equals(account) ? profile : own;
    }

    /** The owner, after making this account the owner when there is none. Null while the note cannot be read. */
    private UUID read(String profile) {
        Path note = folder.resolve(profile + ".owner");
        UUID owner;
        try {
            owner = parse(text(note));
        } catch (NoSuchFileException none) {
            owner = null;
        } catch (IOException held) {
            problems.accept("Cannot read whose profile this is: " + held.getClass().getSimpleName());
            return null;
        }
        if (owner == null) owner = claim(note);
        owners.put(profile, owner);
        return owner;
    }

    private UUID claim(Path note) {
        try {
            Files.createDirectories(folder);
            try {
                // Fails when a second game on this computer was a moment faster.
                Files.writeString(note, account.toString(), UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            } catch (FileAlreadyExistsException there) {
                UUID other = parse(text(note));
                if (other != null) return other;
                AtomicFiles.write(note, account.toString().getBytes(UTF_8));
            }
        } catch (IOException e) {
            problems.accept("Cannot note whose profile this is: " + e.getClass().getSimpleName());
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
