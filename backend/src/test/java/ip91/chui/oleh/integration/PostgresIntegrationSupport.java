package ip91.chui.oleh.integration;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.PortBinding;
import com.github.dockerjava.api.model.Ports;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/** One database per test JVM. Testcontainers' resource reaper cleans it up on exit. */
abstract class PostgresIntegrationSupport {

  static final String TEST_SIGNING_KEY = Base64.getEncoder().encodeToString(
      "school-scheduler-integration-test-signing-key".getBytes(StandardCharsets.UTF_8));

  private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15-alpine")
      .withDatabaseName("school_timetable")
      .withUsername("scheduler_test")
      .withPassword("scheduler_test")
      .withCreateContainerCmdModifier(command -> command.withHostConfig(
          command.getHostConfig().withPortBindings(new Ports(
              new PortBinding(Ports.Binding.bindIp("127.0.0.1"), new ExposedPort(5432))))));

  static {
    POSTGRES.start();
  }

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry properties) {
    properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    properties.add("spring.datasource.username", POSTGRES::getUsername);
    properties.add("spring.datasource.password", POSTGRES::getPassword);
    properties.add("security.jwt.signing-key", () -> TEST_SIGNING_KEY);
  }
}
