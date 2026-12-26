# Validate authentication requests

Priority: Medium. Source: [Backend review](BACKEND_REVIEW.md).

- Add `@NotBlank`, `@Email`, and suitable length constraints to auth DTOs; enforce a documented password policy on registration.
- Add controller `@Valid` and use the centralized validation response format.
- Keep the database email uniqueness constraint authoritative; translate duplicate-registration violations to 409, including concurrent requests.
- Remove the public email-existence endpoint if clients can use registration responses; otherwise apply rate limits and reduce disclosure. Use generic login failures.
- Verify malformed requests, password boundaries, duplicate-registration races, and endpoint behavior.

## Implementation steps

1. Add constraints to `RegisterRequest` and `AuthenticationRequest`, then annotate authentication controller bodies with `@Valid`. Limit email length to the schema's 128 characters and align password limits with the configured BCrypt encoder.
2. Define registration password rules explicitly, including minimum length and BCrypt's input-size boundary. Do not trim or silently truncate passwords; apply new strength requirements to registration rather than rejecting existing users at login.
3. Decide email canonicalization once and apply it consistently to registration, lookup, and login. Before changing case-handling rules, check existing records for collisions and align database uniqueness with the chosen rule.
4. Keep an optional duplicate pre-check only for usability; catch the authoritative unique-constraint violation even when two registrations pass that check simultaneously.
5. Audit frontend use of `existsByEmail` before removing it. If retained, rate-limit it and registration at the deployment boundary; duplicate registration itself still discloses account existence when returning 409.

## Acceptance criteria

- Blank/malformed email and invalid registration passwords produce structured 400 responses without reaching persistence.
- Two simultaneous registrations for the same email create one account; the other returns 409.
- Wrong password and unknown email return the same safe 401 response. Existing valid accounts can still log in.
