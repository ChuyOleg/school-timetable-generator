# Centralize DTO validation

Priority: Low. Source: [Backend review](BACKEND_REVIEW.md).

- Add `@Valid` at controller request boundaries and on nested DTO fields that require recursive validation.
- Remove manual `ValidatorFactory` creation from `DtoValidator`; inject Spring's `Validator` where programmatic validation remains necessary.
- Keep ownership and business-rule checks in services; remove duplicated structural validation and formatting.
- Route constraint failures through the shared API error handler.
- Verify nested violations produce consistent field errors and business rules still reject invalid operations.

## Implementation steps

1. Inventory controller request DTOs and existing custom validation calls. Separate structural constraints (required fields, ranges, lengths) from business rules (ownership, teacher-subject compatibility).
2. Place structural constraints on DTO fields and cascade with `@Valid` into limits and collection elements. Add collection-size constraints where empty input is invalid.
3. Add request-boundary `@Valid`; retain injected-validator use for non-HTTP entry points such as background jobs where needed. Avoid validating identical data repeatedly in the same call path.
4. Handle request validation, constraint violations, and existing custom DTO exceptions through the same error contract. Represent nested paths predictably, for example `lessons[0].teacherId`.
5. Remove unused DTO exception wrappers and duplicated message joining only after all callers migrate. Keep service rules active regardless of transport.

## Acceptance criteria

- Invalid nested requests fail before database mutation with stable field paths and no duplicate messages.
- Programmatic validation uses the Spring-managed validator and creates no private validation factories.
- Valid requests retain their behavior, and service business checks still run for non-controller callers.
