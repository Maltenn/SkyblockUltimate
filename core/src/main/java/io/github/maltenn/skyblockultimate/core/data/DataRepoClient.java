package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Keeps the game data current: bundled copy, then the cached download, then new releases.
 *
 * <p>Order of trust, from {@link #start}: the copy in the jar; replaced by the cached download if
 * that is newer and still verifies. {@link #refresh} (on a background worker, every few minutes)
 * fetches the small signed index, and only when its sequence is higher than the data in use,
 * the bundle it names. The bundle must match the index's SHA-256, the index must carry a valid
 * signature of a key built into the mod, and each data set must parse; a failing data set keeps
 * its previous copy. Only then is the download written to the cache and handed out.
 *
 * <p>Not thread-safe: call {@code start} once, then {@code refresh} from one worker at a time.
 * {@link #current} may be read from any thread. Applying the data to the game (kill switch,
 * pattern overrides) happens on the client thread, by whoever receives the result.
 */
public final class DataRepoClient {
    static final String INDEX = "index.json";
    static final String SIGNATURE = "index.json.sig";
    static final String BUNDLE = "bundle.json.gz";
    /** Before the names above: the release before the first with a data set that is bad now. */
    static final String WHOLE = "whole-";

    /**
     * @param releases the data repository's releases URL, for example
     *     {@code https://github.com/Maltenn/SkyblockUltimate-Data/releases}
     * @param cacheDir where the last good download is kept, for example
     *     {@code .minecraft/skyblockultimate/data}
     * @param allowUnsigned accept unsigned data; only for development against a local data build
     */
    public record Config(URI releases, Path cacheDir, boolean allowUnsigned) {
        public URI latest(String file) {
            return URI.create(releases + "/latest/download/" + file);
        }

        public URI inRelease(long sequence, String file) {
            return URI.create(releases + "/download/data-" + sequence + "/" + file);
        }
    }

    /** Outcome of one {@link #refresh}, for logging and the debug report. */
    public sealed interface Result {
        record Unchanged(long sequence) implements Result {
        }

        record Updated(GameData data) implements Result {
        }

        record Failed(String reason) implements Result {
        }
    }

    private final Config config;
    private final DataFetcher fetcher;
    private final SignatureVerifier verifier;
    private volatile GameData current = GameData.EMPTY;
    private Optional<String> indexEtag = Optional.empty();

    public DataRepoClient(Config config, DataFetcher fetcher, SignatureVerifier verifier) {
        this.config = Objects.requireNonNull(config);
        this.fetcher = Objects.requireNonNull(fetcher);
        this.verifier = Objects.requireNonNull(verifier);
    }

    public GameData current() {
        return current;
    }

    /**
     * Loads the bundled copy and, if newer and still valid, the cached download. Reads only
     * small local files, so it may run during startup.
     */
    public GameData start(GameData bundled) {
        current = cached("", cached(WHOLE, bundled));
        return current;
    }

    /** The cached release under this name if it is newer than {@code previous}, else {@code previous}. */
    private GameData cached(String prefix, GameData previous) {
        try {
            Path dir = config.cacheDir();
            byte[] indexBytes = read(dir.resolve(prefix + INDEX), DataLimits.MAX_INDEX_BYTES);
            byte[] signature = readOptional(dir.resolve(prefix + SIGNATURE));
            DataIndex index = DataIndex.parse(indexBytes);
            if (index.sequence() > previous.sequence()) {
                verify(indexBytes, signature);
                byte[] bundle = read(dir.resolve(prefix + BUNDLE), DataLimits.MAX_BUNDLE_DOWNLOAD);
                return GameDataParser.parse(BundleCodec.decode(index, bundle), index.sequence(),
                        GameData.Origin.CACHE, previous);
            }
        } catch (NoSuchFileException e) {
            // nothing cached yet
        } catch (IOException | DataFormatException | RuntimeException e) {
            // a damaged or stale cache is ignored; the next refresh replaces it
        }
        return previous;
    }

    /**
     * Before a release with a bad data set replaces the cache: sets the one before it aside. {@link #start} takes that
     * data set from there. Otherwise a restart would go back to the copy in the jar and lose its kill switches.
     */
    private void keepWhole(GameData fresh) throws IOException {
        Path dir = config.cacheDir();
        if (fresh.problems().isEmpty()) {
            Files.deleteIfExists(dir.resolve(WHOLE + INDEX));
        } else if (!current.problems().keySet().containsAll(fresh.problems().keySet())
                && List.of(BUNDLE, SIGNATURE, INDEX).stream().allMatch(file -> Files.exists(dir.resolve(file)))) {
            // Of a cache with a file missing there is nothing to keep, and trying must not stop the new release's save.
            for (String file : new String[] {BUNDLE, SIGNATURE, INDEX}) {
                AtomicFiles.write(dir.resolve(WHOLE + file), Files.readAllBytes(dir.resolve(file)));
            }
        }
    }

    /** Checks for a newer release and, if there is one, downloads, verifies and caches it. Never throws. */
    public Result refresh() {
        if (!verifier.hasKeys() && !config.allowUnsigned()) {
            return new Result.Failed("no data signing key is built into this mod; using bundled data only");
        }
        try {
            DataFetcher.Response indexResponse = fetcher.fetch(config.latest(INDEX), indexEtag, DataLimits.MAX_INDEX_BYTES);
            if (indexResponse.status() == 304) {
                return new Result.Unchanged(current.sequence());
            }
            byte[] indexBytes = indexResponse.body();
            DataIndex index = DataIndex.parse(indexBytes);
            if (index.sequence() <= current.sequence()) {
                indexEtag = indexResponse.etag();
                return new Result.Unchanged(current.sequence());
            }
            byte[] signature = new byte[0];
            if (verifier.hasKeys()) {
                signature = fetcher.fetch(config.inRelease(index.sequence(), SIGNATURE), Optional.empty(),
                        DataLimits.MAX_INDEX_BYTES).body();
            }
            verify(indexBytes, signature);
            byte[] bundle = fetcher.fetch(config.inRelease(index.sequence(), index.bundleName()), Optional.empty(),
                    DataLimits.MAX_BUNDLE_DOWNLOAD).body();
            GameData data = GameDataParser.parse(BundleCodec.decode(index, bundle), index.sequence(),
                    GameData.Origin.DOWNLOAD, current);
            try {
                // The index goes last: a crash between the writes leaves an index that does not match
                // the bundle, which start() then ignores.
                keepWhole(data);
                AtomicFiles.write(config.cacheDir().resolve(BUNDLE), bundle);
                AtomicFiles.write(config.cacheDir().resolve(SIGNATURE), signature);
                AtomicFiles.write(config.cacheDir().resolve(INDEX), indexBytes);
            } catch (IOException e) {
                // A full or read-only disk must not keep a kill switch from applying in this session.
            }
            indexEtag = indexResponse.etag();
            current = data;
            return new Result.Updated(data);
        } catch (IOException | DataFormatException | RuntimeException e) {
            return new Result.Failed(e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private void verify(byte[] indexBytes, byte[] signature) throws DataFormatException {
        if (!verifier.hasKeys() && config.allowUnsigned()) {
            return;
        }
        verifier.verify(indexBytes, signature);
    }

    /** A damaged cache can be any size, and this runs while the game starts. */
    private static byte[] read(Path file, int limit) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            return BundleCodec.readLimited(in, limit);
        }
    }

    private static byte[] readOptional(Path file) throws IOException {
        try {
            return read(file, DataLimits.MAX_INDEX_BYTES);
        } catch (NoSuchFileException e) {
            return new byte[0];
        }
    }
}
