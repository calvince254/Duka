package duka.calpectechnologies.co.ke.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * Opaque public storefront id: the scrambled tenant id plus an HMAC tag rendered
 * as 13 base32 characters. It is stable per tenant so shared links keep
 * working, it does not reveal the business name, and links cannot be forged.
 */
@Service
public class StoreTokenService {

    private static final int TOKEN_BYTES = 8;   // tenant id (4) + tag (4)
    private static final int TOKEN_CHARS = 13;
    private static final int TAG_BYTES = 4;

    // Invertible affine scramble so neighbouring ids give unrelated-looking ids.
    private static final long SCRAMBLE_A = 2654435761L;
    private static final long SCRAMBLE_B = 2246822519L;
    private static final long SCRAMBLE_A_INV = 244002641L;
    private static final long MASK32 = 0xFFFFFFFFL;

    private final SecretKeySpec hmacKey;

    public StoreTokenService(@Value("${duka.store.secret:calpex-duka-dev-store-secret}") String secret) {
        this.hmacKey = new SecretKeySpec(QrCodeTokenService.sha256(secret), "HmacSHA256");
    }

    public String create(Long tenantId) {
        byte[] payload = ByteBuffer.allocate(4).putInt(scramble(tenantId)).array();
        byte[] tokenBytes = ByteBuffer.allocate(TOKEN_BYTES)
                .put(payload)
                .put(tag(payload))
                .array();
        return QrCodeTokenService.encodeBase32(tokenBytes);
    }

    /** Tenant id carried by a well-formed, correctly signed token, otherwise null. */
    public Long resolve(String token) {
        if (token == null || token.length() != TOKEN_CHARS) {
            return null;
        }
        byte[] tokenBytes = QrCodeTokenService.decodeBase32(token);
        if (tokenBytes == null || tokenBytes.length != TOKEN_BYTES) {
            return null;
        }
        byte[] payload = Arrays.copyOfRange(tokenBytes, 0, 4);
        byte[] tag = Arrays.copyOfRange(tokenBytes, 4, TOKEN_BYTES);
        if (!MessageDigest.isEqual(tag, tag(payload))) {
            return null;
        }
        return unscramble(ByteBuffer.wrap(payload).getInt());
    }

    private static int scramble(Long tenantId) {
        return (int) ((tenantId * SCRAMBLE_A + SCRAMBLE_B) & MASK32);
    }

    private static long unscramble(int scrambled) {
        long value = Integer.toUnsignedLong(scrambled);
        return ((value - SCRAMBLE_B) & MASK32) * SCRAMBLE_A_INV & MASK32;
    }

    private byte[] tag(byte[] payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(hmacKey);
            return Arrays.copyOf(mac.doFinal(payload), TAG_BYTES);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign store token", e);
        }
    }
}
