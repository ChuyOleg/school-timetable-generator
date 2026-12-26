package ip91.chui.oleh.config.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Service
public class JwtService {

  private final Key signingKey;

  private final Long accessTokenExpiration;

  public JwtService(@Value("${security.jwt.signing-key}") String secretKey,
                    @Value("${security.jwt.access-token.expiration}") Long accessTokenExpiration) {

    if (secretKey == null || secretKey.isBlank()) {
      throw new IllegalStateException("security.jwt.signing-key must be configured");
    }
    try {
      this.signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretKey));
    } catch (RuntimeException exception) {
      throw new IllegalStateException(
          "security.jwt.signing-key must be valid Base64 and contain at least 32 bytes for HS256",
          exception);
    }
    this.accessTokenExpiration = accessTokenExpiration;
  }

  public String extractUsername(String token) {
    return extractClaim(token, Claims::getSubject);
  }

  public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
    final Claims claims = extractAllClaims(token);
    return claimsResolver.apply(claims);
  }

  public String generateToken(UserDetails userDetails) {
    return generateToken(new HashMap<>(), userDetails);
  }

  public String generateToken(Map<String, Object> extraClaims, UserDetails userDetails) {
   return Jwts
       .builder()
       .setClaims(extraClaims)
       .setSubject(userDetails.getUsername())
       .setIssuedAt(new Date(System.currentTimeMillis()))
       .setExpiration(new Date(System.currentTimeMillis() + accessTokenExpiration))
       .signWith(signingKey, SignatureAlgorithm.HS256)
       .compact();
  }

  public boolean isTokenValid(String token, UserDetails userDetails) {
    final String username = extractUsername(token);
    return username.equals(userDetails.getUsername()) && !isTokenExpired(token);
  }

  private boolean isTokenExpired(String token) {
    return extractExpiration(token).before(new Date());
  }

  private Date extractExpiration(String token) {
    return extractClaim(token, Claims::getExpiration);
  }

  private Claims extractAllClaims(String token) {
    return Jwts
        .parserBuilder()
        .setSigningKey(signingKey)
        .build()
        .parseClaimsJws(token)
        .getBody();
  }

}
