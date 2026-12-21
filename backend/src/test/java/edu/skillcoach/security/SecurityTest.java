package edu.skillcoach.security;

import java.time.*;
import java.util.*;
import java.security.SecureRandom;
import edu.skillcoach.model.Models.Encrypted;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

class SecurityTest {
    private String key() { byte[] b=new byte[32]; new SecureRandom().nextBytes(b); return Base64.getEncoder().encodeToString(b); }
    @Test void bcryptMatchesOnlyCorrectPassword() {
        var b=new BCryptPasswordEncoder(10); var hash=b.encode("correct horse battery");
        assertTrue(b.matches("correct horse battery",hash)); assertFalse(b.matches("wrong",hash));
    }
    @Test void jwtValidExpiredAndTampered() {
        String secret=key(); var time=Instant.parse("2025-01-01T00:00:00Z");
        var jwt=new JwtService(secret,Clock.fixed(time,ZoneOffset.UTC)); String token=jwt.issue(42);
        assertEquals(42,jwt.verify(token));
        assertThrows(io.jsonwebtoken.ExpiredJwtException.class,()->new JwtService(secret,Clock.fixed(time.plusSeconds(1801),ZoneOffset.UTC)).verify(token));
        String[] parts=token.split("\\.");
        String payload=new String(Base64.getUrlDecoder().decode(parts[1]),java.nio.charset.StandardCharsets.UTF_8).replace("42","43");
        parts[1]=Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertThrows(io.jsonwebtoken.JwtException.class,()->jwt.verify(String.join(".",parts)));
    }
    @Test void aesRoundTripRandomnessAndTamperRejection() {
        var crypto=new CryptoService(key()); byte[] bytes="private transcript".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        var a=crypto.encrypt(bytes); var b=crypto.encrypt(bytes);
        assertArrayEquals(bytes,crypto.decrypt(a));
        assertFalse(Arrays.equals(a.iv(),b.iv())); assertFalse(Arrays.equals(a.ciphertext(),b.ciphertext()));
        byte[] broken=a.ciphertext().clone(); broken[0]^=1;
        assertThrows(IllegalStateException.class,()->crypto.decrypt(new Encrypted(broken,a.iv())));
    }
    @Test void missingKeysFailFast() {
        assertThrows(IllegalArgumentException.class,()->new JwtService(""));
        assertThrows(IllegalArgumentException.class,()->new CryptoService(""));
    }
}
