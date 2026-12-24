package ip91.chui.oleh.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthenticationSecurityIT extends PostgresIntegrationSupport {

  @Autowired private MockMvc mvc;
  @Autowired private ObjectMapper json;
  private String testEmail;

  @Test
  void protectedSubjectsRejectRequestsWithoutCredentials() throws Exception {
    mvc.perform(get("/subjects"))
        .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(401, 403));
  }

  @Test
  void anonymousCannotCreateSubject() throws Exception {
    mvc.perform(post("/subjects").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(Map.of("name", "Mathematics"))))
        .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(401, 403));
  }

  @Test
  void incorrectPasswordIsRejected() throws Exception {
    registerAndAuthenticate();

    mvc.perform(post("/v1/auth/authenticate").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(Map.of("email", testEmail, "password", "incorrect-password"))))
        .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Authorization"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "not-a-jwt", "abc.def.ghi"})
  void malformedTokensAreRejected(String token) throws Exception {
    mvc.perform(get("/subjects").header("Authorization", "Bearer " + token))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void expiredTokenIsRejected() throws Exception {
    registerAndAuthenticate();
    String token = signedToken(testEmail, Instant.now().minusSeconds(60), false);

    mvc.perform(get("/subjects").header("Authorization", "Bearer " + token))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void invalidSignatureIsRejected() throws Exception {
    String token = signedToken("unknown@example.com", Instant.now().plusSeconds(300), true);

    mvc.perform(get("/subjects").header("Authorization", "Bearer " + token))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void tokenForUnknownUserIsRejected() throws Exception {
    String token = signedToken("unknown-" + UUID.randomUUID() + "@example.com", Instant.now().plusSeconds(300), false);

    mvc.perform(get("/subjects").header("Authorization", "Bearer " + token))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void authenticatedRequestDoesNotClearStoredPassword() throws Exception {
    String token = registerAndAuthenticate();

    mvc.perform(get("/subjects").header("Authorization", token))
        .andExpect(status().isOk());

    mvc.perform(post("/v1/auth/authenticate").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsBytes(Map.of("email", testEmail, "password", "integration-test-password"))))
        .andExpect(status().isNoContent())
        .andExpect(header().string("Authorization", org.hamcrest.Matchers.startsWith("Bearer ")));
  }

  private String signedToken(String email, Instant expiration, boolean wrongKey) {
    byte[] key = wrongKey
        ? "different-test-signing-key-32-bytes-minimum".getBytes(StandardCharsets.UTF_8)
        : Base64.getDecoder().decode(TEST_SIGNING_KEY);
    return Jwts.builder().setSubject(email).setExpiration(Date.from(expiration))
        .signWith(Keys.hmacShaKeyFor(key), SignatureAlgorithm.HS256).compact();
  }

  private String registerAndAuthenticate() throws Exception {
    testEmail = "security-it-" + UUID.randomUUID() + "@example.com";
    byte[] credentials = json.writeValueAsBytes(Map.of(
        "email", testEmail, "password", "integration-test-password"));
    mvc.perform(post("/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(credentials))
        .andExpect(status().isNoContent())
        .andExpect(header().string("Authorization", org.hamcrest.Matchers.startsWith("Bearer ")));
    String token = mvc.perform(post("/v1/auth/authenticate").contentType(MediaType.APPLICATION_JSON).content(credentials))
        .andExpect(status().isNoContent()).andExpect(header().exists("Authorization"))
        .andReturn().getResponse().getHeader("Authorization");
    assertThat(token).startsWith("Bearer ");
    return token;
  }
}
