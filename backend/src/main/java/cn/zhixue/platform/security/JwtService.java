package cn.zhixue.platform.security;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
@Service
public class JwtService {
    private final SecretKey key;
    private final long expireMinutes;
    public JwtService(@Value("${app.jwt.secret}") String secret,@Value("${app.jwt.expire-minutes:720}") long expireMinutes) {
        if(secret.getBytes(StandardCharsets.UTF_8).length<32) throw new IllegalArgumentException("JWT_SECRET 至少32字节");
        key=Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)); this.expireMinutes=expireMinutes;
    }
    public String generate(UserPrincipal p) {
        Instant now=Instant.now();
        return Jwts.builder().subject(p.getUsername()).claim("uid",p.getId()).claim("role",p.getRole()).claim("ver",p.getTokenVersion())
            .issuedAt(Date.from(now)).expiration(Date.from(now.plus(expireMinutes,ChronoUnit.MINUTES))).signWith(key).compact();
    }
    public String subject(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload().getSubject();
    }
    public int tokenVersion(String token) {
        Object value = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload().get("ver");
        return value instanceof Number number ? number.intValue() : 0;
    }
}