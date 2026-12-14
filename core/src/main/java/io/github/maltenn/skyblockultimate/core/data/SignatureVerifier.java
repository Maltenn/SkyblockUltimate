package io.github.maltenn.skyblockultimate.core.data;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Checks the Ed25519 signature of {@code index.json} against the public keys built into the mod.
 * More than one key may be trusted at a time, so a key can be replaced without breaking older
 * mod versions: publish with the new key only after a mod release that trusts both.
 */
public final class SignatureVerifier {
    /** Classpath resource with one base64 public key (X.509 / SPKI) per line; # starts a comment. */
    public static final String KEYS_RESOURCE = "/skyblockultimate/data-keys.txt";

    private final List<PublicKey> keys;

    public SignatureVerifier(List<PublicKey> keys) {
        this.keys = List.copyOf(keys);
    }

    /** The keys from {@link #KEYS_RESOURCE}; none if the resource is missing. */
    public static SignatureVerifier fromClasspath() throws IOException {
        List<String> lines = new ArrayList<>();
        try (InputStream in = SignatureVerifier.class.getResourceAsStream(KEYS_RESOURCE)) {
            if (in != null) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    reader.lines().map(String::strip).filter(l -> !l.isEmpty() && !l.startsWith("#")).forEach(lines::add);
                }
            }
        }
        List<PublicKey> keys = new ArrayList<>();
        for (String line : lines) {
            keys.add(publicKey(line));
        }
        return new SignatureVerifier(keys);
    }

    public static PublicKey publicKey(String base64) {
        try {
            return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(base64)));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalArgumentException("not an Ed25519 public key: " + e.getMessage(), e);
        }
    }

    public boolean hasKeys() {
        return !keys.isEmpty();
    }

    /**
     * @param signatureFile content of {@code index.json.sig}: base64, surrounding whitespace allowed
     * @throws DataFormatException unless one trusted key signed exactly these bytes
     */
    public void verify(byte[] signed, byte[] signatureFile) throws DataFormatException {
        if (keys.isEmpty()) {
            throw new DataFormatException("no data signing key is built into this mod");
        }
        byte[] signature;
        try {
            signature = Base64.getDecoder().decode(new String(signatureFile, StandardCharsets.US_ASCII).strip());
        } catch (IllegalArgumentException e) {
            throw new DataFormatException("signature is not base64", e);
        }
        for (PublicKey key : keys) {
            try {
                Signature check = Signature.getInstance("Ed25519");
                check.initVerify(key);
                check.update(signed);
                if (check.verify(signature)) {
                    return;
                }
            } catch (GeneralSecurityException e) {
                // a malformed signature fails this key; try the next
            }
        }
        throw new DataFormatException("signature does not match any trusted key");
    }
}
