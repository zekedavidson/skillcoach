package edu.skillcoach.security;

import java.time.Clock;
import java.time.Duration;
import java.util.*;
import javax.crypto.SecretKey;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.*;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final SecretKey key;
    private final Clock clock;
    @Autowired
    public JwtService(@Value("${app.jwt-secret}") String secret) { this(secret,Clock.systemUTC()); }
    public JwtService(String secret,Clock clock) {
        try {
            byte[] bytes=Base64.getDecoder().decode(secret);
            if(bytes.length<32) throw new IllegalArgumentException();
            key=Keys.hmacShaKeyFor(bytes);
        } catch(IllegalArgumentException e) { throw new IllegalArgumentException("JWT_SECRET must be base64 of at least 32 random bytes."); }
        this.clock=clock;
    }
    public String issue(long userId) {
        var now=clock.instant();
        return Jwts.builder().subject(Long.toString(userId)).issuer("skillcoach")
            .issuedAt(Date.from(now)).expiration(Date.from(now.plus(Duration.ofMinutes(30))))
            .signWith(key,Jwts.SIG.HS256).compact();
    }
    public long verify(String token) {
        var signed=Jwts.parser().verifyWith(key).requireIssuer("skillcoach")
            .clock(()->Date.from(clock.instant())).build().parseSignedClaims(token);
        if(!"HS256".equals(signed.getHeader().getAlgorithm())) throw new IllegalArgumentException("HS256 required.");
        var claims=signed.getPayload();
        if(claims.getExpiration()==null) throw new IllegalArgumentException("Expiry required.");
        long id=Long.parseLong(claims.getSubject());
        if(id<=0) throw new IllegalArgumentException("Invalid subject.");
        return id;
    }
}
