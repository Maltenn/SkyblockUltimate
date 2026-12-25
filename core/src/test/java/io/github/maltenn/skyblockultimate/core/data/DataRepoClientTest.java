package io.github.maltenn.skyblockultimate.core.data;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DataRepoClientTest {
    private static final String RELEASES = "https://github.com/test/SkyblockUltimate-Data/releases";
    private static final String KILL = "{\"schema\":1,\"entries\":[{\"id\":\"k1\",\"kind\":\"feature\","
            + "\"target\":\"garden.*\",\"reason\":\"Rule change\",\"issued\":\"2026-12-14\"}]}";
    /** Far above the copy in data/, which every sync raises; an older release would be ignored. */
    private static final long NEWER = 1_000_000;

    @TempDir
    Path cache;

    private final Map<URI, byte[]> server = new HashMap<>();
    private final List<URI> requests = new ArrayList<>();
    private KeyPair key;
    private GameData bundled;

    @BeforeEach
    void setUp() throws GeneralSecurityException, IOException {
        key = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        bundled = BundledData.load();
    }

    private DataFetcher fetcher() {
        return (uri, etag, maxBytes) -> {
            requests.add(uri);
            byte[] body = server.get(uri);
            if (body == null) {
                throw new IOException("HTTP 404 for " + uri);
            }
            return new DataFetcher.Response(200, body, Optional.empty());
        };
    }

    private DataRepoClient client(KeyPair... trusted) {
        List<java.security.PublicKey> keys = new ArrayList<>();
        for (KeyPair pair : trusted) {
            keys.add(pair.getPublic());
        }
        DataRepoClient client = new DataRepoClient(new DataRepoClient.Config(URI.create(RELEASES), cache, false),
                fetcher(), new SignatureVerifier(keys));
        client.start(bundled);
        return client;
    }

    /** Publishes a release the way tools/build.mjs and the publish workflow do. */
    private void publish(long sequence, String killswitch, KeyPair signer) throws Exception {
        String packed = "{\"format\":1,\"sequence\":" + sequence + ",\"files\":{"
                + "\"datasets/killswitch/v1/killswitch.json\":" + killswitch + "}}";
        ByteArrayOutputStream gz = new ByteArrayOutputStream();
        try (GZIPOutputStream out = new GZIPOutputStream(gz)) {
            out.write(packed.getBytes(UTF_8));
        }
        byte[] bundle = gz.toByteArray();
        byte[] index = ("{\"format\":1,\"sequence\":" + sequence + ",\"published\":\"x\",\"commit\":\"abcdef1\","
                + "\"bundle\":{\"name\":\"bundle.json.gz\",\"sha256\":\"" + BundleCodec.sha256(bundle)
                + "\",\"size\":" + bundle.length + "},\"datasets\":{\"killswitch\":[1]}}").getBytes(UTF_8);
        Signature signature = Signature.getInstance("Ed25519");
        signature.initSign(signer.getPrivate());
        signature.update(index);
        byte[] sig = (Base64.getEncoder().encodeToString(signature.sign()) + "\n").getBytes(UTF_8);
        server.put(URI.create(RELEASES + "/latest/download/index.json"), index);
        server.put(URI.create(RELEASES + "/download/data-" + sequence + "/index.json.sig"), sig);
        server.put(URI.create(RELEASES + "/download/data-" + sequence + "/bundle.json.gz"), bundle);
    }

    @Test
    void downloadsVerifiesAndCachesANewRelease() throws Exception {
        publish(NEWER, KILL, key);
        DataRepoClient client = client(key);

        DataRepoClient.Result result = client.refresh();

        GameData data = assertInstanceOf(DataRepoClient.Result.Updated.class, result).data();
        assertEquals(NEWER, data.sequence());
        assertEquals(1, data.killSwitch().size());
        assertEquals(bundled.islands(), data.islands(), "data sets missing from the bundle keep the bundled copy");
        assertTrue(Files.exists(cache.resolve("bundle.json.gz")));

        GameData restarted = client(key).current();
        assertEquals(GameData.Origin.CACHE, restarted.origin());
        assertEquals(NEWER, restarted.sequence());
    }

    @Test
    void aBadDataSetKeepsItsLastGoodCopyAfterARestartToo() throws Exception {
        publish(NEWER, KILL, key);
        client(key).refresh();
        // Two bad releases in a row, the second one seen by a game that was started again.
        for (long sequence = NEWER + 1; sequence <= NEWER + 2; sequence++) {
            publish(sequence, "{\"schema\":1,\"entries\":[{\"id\":\"broken\"}]}", key);
            DataRepoClient client = client(key);
            client.refresh();
            assertEquals(1, client.current().killSwitch().size());
            GameData restarted = client(key).current();
            assertEquals(sequence, restarted.sequence());
            assertEquals(1, restarted.killSwitch().size(), "the feature must stay off");
        }
        publish(NEWER + 3, "{\"schema\":1,\"entries\":[]}", key);
        client(key).refresh();
        GameData restarted = client(key).current();
        assertEquals(NEWER + 3, restarted.sequence());
        assertEquals(0, restarted.killSwitch().size());
    }

    @Test
    void anUnchangedIndexDownloadsNothingElse() throws Exception {
        publish(NEWER, KILL, key);
        DataRepoClient client = client(key);
        client.refresh();
        requests.clear();
        assertInstanceOf(DataRepoClient.Result.Unchanged.class, client.refresh());
        assertEquals(1, requests.size());
    }

    @Test
    void aForeignSignatureIsRefusedAndNothingIsCached() throws Exception {
        KeyPair attacker = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        publish(NEWER, KILL, attacker);
        DataRepoClient client = client(key);
        assertInstanceOf(DataRepoClient.Result.Failed.class, client.refresh());
        assertEquals(GameData.Origin.BUNDLED, client.current().origin());
        assertTrue(Files.notExists(cache.resolve("index.json")));
    }

    @Test
    void aTamperedBundleIsRefused() throws Exception {
        publish(NEWER, KILL, key);
        URI bundle = URI.create(RELEASES + "/download/data-" + NEWER + "/bundle.json.gz");
        byte[] bytes = server.get(bundle).clone();
        bytes[bytes.length - 5] ^= 1;
        server.put(bundle, bytes);
        DataRepoClient.Result result = client(key).refresh();
        assertTrue(assertInstanceOf(DataRepoClient.Result.Failed.class, result).reason().contains("SHA-256"));
    }

    @Test
    void anOlderReleaseCannotRollTheDataBack() throws Exception {
        publish(NEWER + 1, KILL, key);
        DataRepoClient client = client(key);
        client.refresh();
        publish(NEWER, "{\"schema\":1,\"entries\":[]}", key);
        assertInstanceOf(DataRepoClient.Result.Unchanged.class, client.refresh());
        assertEquals(NEWER + 1, client.current().sequence());
        assertEquals(1, client.current().killSwitch().size());
    }

    @Test
    void withoutABuiltInKeyNothingIsDownloaded() throws Exception {
        publish(NEWER, KILL, key);
        DataRepoClient client = client();
        assertInstanceOf(DataRepoClient.Result.Failed.class, client.refresh());
        assertTrue(requests.isEmpty());
    }

    @Test
    void aDamagedCacheFallsBackToTheBundledData() throws Exception {
        publish(NEWER, KILL, key);
        client(key).refresh();
        Files.writeString(cache.resolve("bundle.json.gz"), "garbage");
        Files.deleteIfExists(cache.resolve("bundle.json.gz.bak"));
        assertEquals(GameData.Origin.BUNDLED, client(key).current().origin());
    }

    @Test
    void aReleaseAppliesEvenWhenItCannotBeCached() throws Exception {
        publish(NEWER, KILL, key);
        cache = Files.writeString(cache.resolve("a-file"), "x").resolve("below"); // no folder can be made here
        assertInstanceOf(DataRepoClient.Result.Updated.class, client(key).refresh());
    }
}
