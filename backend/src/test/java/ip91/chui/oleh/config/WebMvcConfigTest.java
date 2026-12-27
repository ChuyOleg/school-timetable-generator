package ip91.chui.oleh.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

class WebMvcConfigTest {

  @Test
  void parsesCommaSeparatedCorsOrigins() {
    assertArrayEquals(
        new String[] {"http://localhost:4200", "https://scheduler-dev.example.com:8443"},
        WebMvcConfig.parseAllowedOrigins(" http://localhost:4200, https://scheduler-dev.example.com:8443 "));
  }
}
