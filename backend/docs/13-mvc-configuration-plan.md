# Restore Spring Boot MVC auto-configuration

Priority: Low. Source: [Backend review](BACKEND_REVIEW.md).

- Remove `@EnableWebMvc` from `WebMvcConfig` while retaining its `WebMvcConfigurer` CORS customization.
- Review custom converters and resource handlers for assumptions about manual MVC configuration.
- Verify JSON serialization, validation responses, OpenAPI/static resources, and allowed/disallowed CORS preflights with the security filter chain enabled.

## Implementation steps

1. Remove the `@EnableWebMvc` annotation and its import from `WebMvcConfig`. Keep `@Configuration`, `WebMvcConfigurer`, and the existing property-backed CORS registration.
2. Check for other MVC configuration classes or `WebMvcConfigurationSupport` subclasses that could still take over configuration. Inspect custom converters/resource mappings before removing any further overrides.
3. Keep CORS integrated with `SecurityConfig.cors()` so preflight requests work before authentication. Preserve the intended origin and method restrictions.
4. Confirm the restored Boot configuration uses the intended JSON/date formatting and validation/error handling; document any observed response-contract changes.

## Acceptance criteria

- The application starts with the intended Boot MVC configuration and existing controller routes remain available.
- Allowed-origin preflight and actual requests receive expected headers; disallowed origins do not.
- Swagger UI/API docs, JSON requests/responses, and centralized validation responses work with the full security chain.
