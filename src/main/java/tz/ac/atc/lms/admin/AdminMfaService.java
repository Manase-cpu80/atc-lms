package tz.ac.atc.lms.admin;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminMfaService {
    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int PERIOD_SECONDS = 30;
    private final UserRepository users;
    private final AdminMfaRecoveryCodeRepository codes;
    private final PasswordEncoder encoder;
    private final Clock clock;
    private final String encryptionKey;
    private final SecureRandom random = new SecureRandom();
    private final ConcurrentHashMap<Long, FailureWindow> failures = new ConcurrentHashMap<>();

    public AdminMfaService(
            UserRepository users,
            AdminMfaRecoveryCodeRepository codes,
            PasswordEncoder encoder,
            Clock clock,
            @Value("${app.security.admin-mfa-encryption-key:}") String encryptionKey) {
        this.users = users;
        this.codes = codes;
        this.encoder = encoder;
        this.clock = clock;
        this.encryptionKey = encryptionKey;
    }

    @Transactional(readOnly = true)
    public boolean isEnabled(long adminId) {
        return requireAdmin(adminId).getMfaSecret() != null;
    }

    public Setup setup(long adminId) {
        Admin admin = requireAdmin(adminId);
        byte[] secret = new byte[20];
        random.nextBytes(secret);
        String encoded = base32(secret);
        String account = java.net.URLEncoder.encode(admin.getEmail(), StandardCharsets.UTF_8);
        return new Setup(
                encoded,
                "otpauth://totp/ATC%20Learning:"
                        + account
                        + "?secret="
                        + encoded
                        + "&issuer=ATC%20Learning&algorithm=SHA1&digits=6&period=30");
    }

    @Transactional
    public List<String> enable(long adminId, String secret, String code) {
        Admin admin = requireAdmin(adminId);
        if (encryptionKey == null || encryptionKey.isBlank())
            throw new IllegalStateException(
                    "Set ADMIN_MFA_ENCRYPTION_KEY before enabling administrator MFA");
        if (admin.getMfaSecret() != null)
            throw new IllegalStateException("Administrator MFA is already enabled");
        if (!validTotp(secret, code, clock.instant().getEpochSecond())) {
            recordFailure(adminId);
            throw new IllegalArgumentException("The authenticator code is invalid");
        }
        admin.setMfaSecret(encrypt(secret));
        codes.deleteAllByAdminId(adminId);
        List<String> recovery = new ArrayList<>();
        for (int index = 0; index < 8; index++) {
            byte[] raw = new byte[10];
            random.nextBytes(raw);
            String value =
                    Base64.getEncoder()
                            .withoutPadding()
                            .encodeToString(raw)
                            .toUpperCase(java.util.Locale.ROOT);
            recovery.add(value);
            codes.save(new AdminMfaRecoveryCode(admin, encoder.encode(value)));
        }
        return List.copyOf(recovery);
    }

    @Transactional
    public boolean verify(long adminId, String submittedCode) {
        Admin admin = requireAdmin(adminId);
        if (admin.getMfaSecret() == null || submittedCode == null || submittedCode.isBlank())
            return false;
        FailureWindow window = failures.get(adminId);
        if (window != null && clock.instant().isBefore(window.blockedUntil())) return false;
        if (validTotp(
                decrypt(admin.getMfaSecret()),
                submittedCode.strip(),
                clock.instant().getEpochSecond())) return clearFailures(adminId);
        for (AdminMfaRecoveryCode recovery : codes.findAllByAdminIdAndUsedAtIsNull(adminId)) {
            if (encoder.matches(
                    submittedCode.strip().toUpperCase(java.util.Locale.ROOT),
                    recovery.getCodeHash())) {
                recovery.use(clock.instant());
                return clearFailures(adminId);
            }
        }
        recordFailure(adminId);
        return false;
    }

    private boolean clearFailures(long adminId) {
        failures.remove(adminId);
        return true;
    }

    private void recordFailure(long adminId) {
        failures.compute(
                adminId,
                (ignored, previous) -> {
                    int next =
                            previous == null || !clock.instant().isBefore(previous.windowEndsAt())
                                    ? 1
                                    : previous.count() + 1;
                    return new FailureWindow(
                            next,
                            previous == null || !clock.instant().isBefore(previous.windowEndsAt())
                                    ? clock.instant().plusSeconds(900)
                                    : previous.windowEndsAt(),
                            next >= 5 ? clock.instant().plusSeconds(900) : java.time.Instant.EPOCH);
                });
    }

    private Admin requireAdmin(long id) {
        User user = users.findById(id).orElseThrow();
        if (!(user instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
        return admin;
    }

    private String encrypt(String value) {
        try {
            byte[] iv = new byte[12];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(128, iv));
            byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            return "v1:"
                    + Base64.getEncoder().encodeToString(iv)
                    + ":"
                    + Base64.getEncoder().encodeToString(encrypted);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not protect authenticator secret", exception);
        }
    }

    private String decrypt(String value) {
        try {
            String[] parts = value.split(":", 3);
            if (parts.length != 3 || !parts[0].equals("v1"))
                throw new IllegalStateException("Unknown authenticator secret format");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.DECRYPT_MODE,
                    key(),
                    new GCMParameterSpec(128, Base64.getDecoder().decode(parts[1])));
            return new String(
                    cipher.doFinal(Base64.getDecoder().decode(parts[2])), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(
                    "Could not read authenticator secret; check ADMIN_MFA_ENCRYPTION_KEY",
                    exception);
        }
    }

    private SecretKeySpec key() {
        try {
            return new SecretKeySpec(
                    MessageDigest.getInstance("SHA-256")
                            .digest(encryptionKey.getBytes(StandardCharsets.UTF_8)),
                    "AES");
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public static boolean validTotp(String secret, String submitted, long epochSeconds) {
        if (submitted == null || !submitted.matches("[0-9]{6}")) return false;
        byte[] expected = submitted.getBytes(StandardCharsets.US_ASCII);
        for (long offset = -1; offset <= 1; offset++) {
            String generated = totp(decodeBase32(secret), epochSeconds / PERIOD_SECONDS + offset);
            if (MessageDigest.isEqual(expected, generated.getBytes(StandardCharsets.US_ASCII)))
                return true;
        }
        return false;
    }

    public static String totpForBase32(String secret, long epochSeconds) {
        return totp(decodeBase32(secret), epochSeconds / PERIOD_SECONDS);
    }

    public static String totp(byte[] secret, long counter) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secret, "HmacSHA1"));
            byte[] digest = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(counter).array());
            int offset = digest[digest.length - 1] & 0x0f;
            int binary =
                    ((digest[offset] & 0x7f) << 24)
                            | ((digest[offset + 1] & 0xff) << 16)
                            | ((digest[offset + 2] & 0xff) << 8)
                            | (digest[offset + 3] & 0xff);
            return String.format(java.util.Locale.ROOT, "%06d", binary % 1_000_000);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC is unavailable", exception);
        }
    }

    private static String base32(byte[] bytes) {
        StringBuilder output = new StringBuilder();
        int buffer = 0;
        int bits = 0;
        for (byte value : bytes) {
            buffer = (buffer << 8) | (value & 0xff);
            bits += 8;
            while (bits >= 5) {
                output.append(BASE32.charAt((buffer >> (bits - 5)) & 31));
                bits -= 5;
            }
        }
        if (bits > 0) output.append(BASE32.charAt((buffer << (5 - bits)) & 31));
        return output.toString();
    }

    private static byte[] decodeBase32(String input) {
        if (input == null || input.isBlank()) return new byte[0];
        String clean = input.replace("=", "").toUpperCase(java.util.Locale.ROOT);
        byte[] result = new byte[clean.length() * 5 / 8];
        int buffer = 0;
        int bits = 0;
        int index = 0;
        for (char value : clean.toCharArray()) {
            int digit = BASE32.indexOf(value);
            if (digit < 0) return new byte[0];
            buffer = (buffer << 5) | digit;
            bits += 5;
            if (bits >= 8) {
                result[index++] = (byte) (buffer >> (bits - 8));
                bits -= 8;
            }
        }
        return result;
    }

    public record Setup(String secret, String otpauthUri) {}

    private record FailureWindow(
            int count, java.time.Instant windowEndsAt, java.time.Instant blockedUntil) {}
}
