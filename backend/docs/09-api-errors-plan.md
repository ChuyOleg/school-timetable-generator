# Standardize API and authentication errors

Priority: Medium. Source: [Backend review](BACKEND_REVIEW.md).

- Centralize `ProblemDetail` responses in `GlobalExceptionHandler`; distinguish missing resources from other processing failures, including shift-intersection errors.
- Map validation to 400, authentication to 401, authorization to 403, missing/foreign scoped resources to 404, and unique conflicts to 409.
- Catch JWT parsing and expiry failures in `JwtAuthenticationFilter`; use the authentication entry point because controller advice does not cover filter failures.
- Return consistent field errors without internal exception details.
- Verify representative controller failures and malformed, expired, and incorrectly signed tokens.

## Current behavior to change

`GlobalExceptionHandler` returns plain strings, maps resource lookup failures to 400, and maps authentication exceptions to 403. It does not handle `ShiftsIntersectionProcessingException`. JWT parsing happens before the controller, so those exceptions can bypass controller advice entirely.

## Response contract

Use `application/problem+json` with standard `ProblemDetail` fields (`type`, `title`, `status`, `detail`, `instance`). Add a stable application `code` and an `errors` collection for field-level validation failures. Clients should use status/code rather than parsing message text.

| Situation | Status | Example code |
|---|---|---|
| Invalid DTO, malformed JSON, invalid parameter | 400 | `VALIDATION_FAILED` |
| Missing authentication, invalid credentials or JWT | 401 | `AUTHENTICATION_REQUIRED` |
| Authenticated user lacks permission | 403 | `ACCESS_DENIED` |
| Missing resource or foreign resource hidden by scoped lookup | 404 | `RESOURCE_NOT_FOUND` |
| Known uniqueness or concurrent-update conflict | 409 | `RESOURCE_CONFLICT` |
| Unexpected application failure | 500 | `INTERNAL_ERROR` |

Example missing-resource response:

```json
{
  "type": "about:blank",
  "title": "Not Found",
  "status": 404,
  "detail": "Subject was not found",
  "instance": "/v1/subjects/42",
  "code": "RESOURCE_NOT_FOUND"
}
```

## Implementation steps

1. Refactor `GlobalExceptionHandler` into `@RestControllerAdvice`, optionally extending `ResponseEntityExceptionHandler` to normalize framework failures such as malformed JSON, missing parameters, and bean validation.
2. Introduce meaningful exception categories such as resource-not-found, business-validation, and conflict. Update service throw sites instead of mapping every existing `*ProcessingException` to 404; some represent different failures. Include shift-intersection operations explicitly.
3. Translate only recognized database uniqueness constraints into 409 with safe messages. Keep unrelated integrity errors separate rather than treating every persistence failure as a duplicate.
4. Create a shared problem-response factory/writer for MVC handlers and security handlers. Configure `AuthenticationEntryPoint` for 401 and `AccessDeniedHandler` for 403 in `SecurityConfig`; retain applicable authentication headers.
5. Catch token parsing/signature/expiry failures around JWT processing in `JwtAuthenticationFilter`, clear the security context, write the 401 response through the entry point, and return. Keep downstream `filterChain.doFilter` outside that catch so unrelated failures are not misclassified.
6. Let missing credentials proceed through the chain: public routes stay public and protected routes invoke the entry point. Define invalid supplied bearer credentials consistently, including on public routes.
7. Replace the broad `Throwable` fallback with an appropriate unexpected-exception handler. Log diagnostic details server-side and return a generic 500 message without SQL, stack traces, tokens, or account-disclosure details.

## Verification and rollout

- Use MVC tests for missing resources, shift-intersection failures, invalid DTOs, unreadable JSON, and known uniqueness conflicts.
- Test the real security filter chain for absent, empty, malformed, expired, and incorrectly signed JWTs, plus authenticated access denial. Assert status, content type, body shape, and that protected controllers are not executed.
- Confirm foreign-resource lookups return the same 404 as nonexistent IDs, while explicit permission failures return 403.
- Update OpenAPI error schemas and frontend consumers together: changing plain-text bodies to JSON is an API contract change.
- Coordinate with [authorization](01-object-authorization-plan.md), [auth validation](10-auth-validation-plan.md), and [bean validation](12-bean-validation-plan.md) to avoid multiple error formats.
