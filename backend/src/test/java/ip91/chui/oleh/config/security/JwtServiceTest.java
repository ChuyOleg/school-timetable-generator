package ip91.chui.oleh.config.security;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Properties;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.core.userdetails.User;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

  private static final long TOKEN_EXPIRATION_MILLIS = 60_000L;
  private static final String VALID_KEY = Base64.getEncoder().encodeToString(
      "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

  @Test
  void applicationConfigHasNoSigningKeyFallback() {
    YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
    yaml.setResources(new ClassPathResource("application.yml"));
    Properties applicationProperties = yaml.getObject();

    assertThat(applicationProperties).isNotNull();
    assertThat(applicationProperties.getProperty("security.jwt.signing-key"))
        .isEqualTo("${SCHOOL_TIMETABLE_GENERATOR_SIGNING_KEY}");
  }

  @Test
  void applicationContextFailsWhenSigningKeyIsMissing() {
    new ApplicationContextRunner()
        .withUserConfiguration(JwtServiceConfiguration.class)
        .withPropertyValues("security.jwt.access-token.expiration=" + TOKEN_EXPIRATION_MILLIS)
        .run(context -> {
          assertThat(context.getStartupFailure()).isNotNull();
          assertThat(context.getStartupFailure())
              .hasStackTraceContaining("security.jwt.signing-key");
        });
  }

  @Test
  void rejectsBlankSigningKey() {
    assertThatThrownBy(() -> new JwtService("  ", TOKEN_EXPIRATION_MILLIS))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("security.jwt.signing-key");
  }

  @Test
  void rejectsMalformedBase64WithoutEchoingTheKey() {
    String malformedKey = "not-a-valid-base64-key!";

    assertThatThrownBy(() -> new JwtService(malformedKey, TOKEN_EXPIRATION_MILLIS))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("valid Base64")
        .hasMessageNotContaining(malformedKey);
  }

  @Test
  void rejectsNonBase64SuffixOnOtherwiseValidKey() {
    String malformedKey = VALID_KEY + "!";

    assertThatThrownBy(() -> new JwtService(malformedKey, TOKEN_EXPIRATION_MILLIS))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("valid Base64")
        .hasMessageNotContaining(malformedKey);
  }

  @Test
  void rejectsBase64KeyShorterThan256Bits() {
    String shortKey = Base64.getEncoder().encodeToString("too-short".getBytes(StandardCharsets.UTF_8));

    assertThatThrownBy(() -> new JwtService(shortKey, TOKEN_EXPIRATION_MILLIS))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("at least 32 bytes");
  }

  @Test
  void validKeySignsAndVerifiesTokens() {
    JwtService jwtService = new JwtService(VALID_KEY, TOKEN_EXPIRATION_MILLIS);
    var user = User.withUsername("test@example.com").password("password").roles("USER").build();

    String token = jwtService.generateToken(user);

    assertThat(jwtService.extractUsername(token)).isEqualTo("test@example.com");
    assertThat(jwtService.isTokenValid(token, user)).isTrue();
  }

  @Configuration(proxyBeanMethods = false)
  @Import(JwtService.class)
  static class JwtServiceConfiguration {
  }
}
