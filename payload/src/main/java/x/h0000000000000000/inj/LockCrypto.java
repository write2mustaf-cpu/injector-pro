package x.h0000000000000000.inj;

import android.util.Base64;

import java.security.MessageDigest;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * PBKDF2 verifier for the injected password gate. Mirrors `PasswordHash.kt` in `:core`;
 * `PasswordHashTest` asserts both implementations agree byte for byte.
 */
final class LockCrypto {

    private LockCrypto() {
    }

    static boolean verify(String secret, String saltBase64, String expectedBase64, int iterations) {
        if (secret == null || saltBase64 == null || expectedBase64 == null) {
            return false;
        }
        if (saltBase64.isEmpty() || expectedBase64.isEmpty()) {
            return false;
        }
        try {
            byte[] salt = Base64.decode(saltBase64, Base64.NO_WRAP);
            PBEKeySpec spec = new PBEKeySpec(secret.toCharArray(), salt,
                    Math.max(1000, iterations), 256);
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
            byte[] hash = factory.generateSecret(spec).getEncoded();
            String actual = Base64.encodeToString(hash, Base64.NO_WRAP);
            return MessageDigest.isEqual(
                    actual.getBytes("UTF-8"), expectedBase64.getBytes("UTF-8"));
        } catch (Throwable ignored) {
            return false;
        }
    }
}
