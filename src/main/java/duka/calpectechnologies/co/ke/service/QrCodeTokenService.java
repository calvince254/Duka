package duka.calpectechnologies.co.ke.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

/**
 * Issues short, opaque QR tokens. A token is a random nonce plus the tenant id,
 * authenticated with an HMAC tag and rendered as 26 Crockford base32 characters.
 * The payload is unreadable to an external scanner and cannot be forged; the
 * tenant binding is checked by the backend on every lookup.
 */
@Service
public class QrCodeTokenService {

    private static final char[] ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    private static final int TOKEN_BYTES = 16;   // nonce (8) + tenant id (4) + tag (4)
    private static final int TOKEN_CHARS = 26;   // ceil(16 * 8 / 5)
    private static final int TAG_BYTES = 4;

    private final SecretKeySpec hmacKey;
    private final SecureRandom random = new SecureRandom();

    public QrCodeTokenService(@Value("${duka.qr.secret:calpex-duka-dev-qr-secret}") String secret) {
        this.hmacKey = new SecretKeySpec(sha256(secret), "HmacSHA256");
    }

    public String createToken(Long tenantId) {
        byte[] nonce = new byte[8];
        random.nextBytes(nonce);
        byte[] payload = ByteBuffer.allocate(12)
                .put(nonce)
                .putInt(tenantId.intValue())
                .array();

        byte[] tag = tag(payload);
        byte[] tokenBytes = ByteBuffer.allocate(TOKEN_BYTES)
                .put(payload)
                .put(tag)
                .array();
        return encodeBase32(tokenBytes);
    }

    /**
     * True when the token is well formed, carries this tenant, and was signed by us.
     */
    public boolean isValid(String token, Long tenantId) {
        if (token == null || token.length() != TOKEN_CHARS) {
            return false;
        }
        byte[] tokenBytes = decodeBase32(token);
        if (tokenBytes == null || tokenBytes.length != TOKEN_BYTES) {
            return false;
        }
        byte[] payload = Arrays.copyOfRange(tokenBytes, 0, 12);
        byte[] tag = Arrays.copyOfRange(tokenBytes, 12, TOKEN_BYTES);

        int tokenTenant = ByteBuffer.wrap(payload, 8, 4).getInt();
        if (tenantId == null || tokenTenant != tenantId.intValue()) {
            return false;
        }
        return MessageDigest.isEqual(tag, tag(payload));
    }

    public boolean isToken(String value) {
        if (value == null || value.length() != TOKEN_CHARS) {
            return false;
        }
        for (char c : value.toCharArray()) {
            if (indexOf(c) < 0) {
                return false;
            }
        }
        return true;
    }

    private byte[] tag(byte[] payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(hmacKey);
            return Arrays.copyOf(mac.doFinal(payload), TAG_BYTES);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign QR token", e);
        }
    }

    private static String encodeBase32(byte[] data) {
        StringBuilder out = new StringBuilder(TOKEN_CHARS);
        int buffer = 0;
        int bits = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xFF);
            bits += 8;
            while (bits >= 5) {
                out.append(ALPHABET[(buffer >> (bits - 5)) & 0x1F]);
                bits -= 5;
            }
        }
        if (bits > 0) {
            out.append(ALPHABET[(buffer << (5 - bits)) & 0x1F]);
        }
        return out.toString();
    }

    private static byte[] decodeBase32(String value) {
        byte[] out = new byte[value.length() * 5 / 8];
        int buffer = 0;
        int bits = 0;
        int index = 0;
        for (char c : value.toCharArray()) {
            int digit = indexOf(c);
            if (digit < 0) {
                return null;
            }
            buffer = (buffer << 5) | digit;
            bits += 5;
            if (bits >= 8) {
                out[index++] = (byte) ((buffer >> (bits - 8)) & 0xFF);
                bits -= 8;
            }
        }
        return index == out.length ? out : null;
    }

    private static int indexOf(char c) {
        char upper = Character.toUpperCase(c);
        for (int i = 0; i < ALPHABET.length; i++) {
            if (ALPHABET[i] == upper) {
                return i;
            }
        }
        return -1;
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
