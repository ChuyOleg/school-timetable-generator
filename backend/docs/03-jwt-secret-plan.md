# Require a private JWT signing secret

Priority: High. Source: [Backend review](BACKEND_REVIEW.md).

- Remove the committed secret fallback from `application.yml`; require an environment or secret-manager value.
- Validate Base64 encoding and sufficient decoded key strength for the signing algorithm at startup.
- Supply explicit development/test secrets outside production configuration; document deployment setup without committing real keys.
- Rotate any deployed default key and require users with old tokens to authenticate again.
- Verify startup fails for absent or invalid keys and tokens signed with the old key are rejected.

## Implementation steps

1. Replace the signing-key placeholder containing a fallback with a required external value. Keep only the variable name and setup instructions in tracked configuration.
2. Decode and validate the secret when constructing `JwtService`, rather than discovering invalid configuration on the first authentication request. The current HS256 algorithm needs at least 32 random decoded bytes.
3. Store the validated signing key once and reuse it for signing and parsing. Do not include the secret or token in startup diagnostics.
4. Provide isolated test configuration and explain how developers generate a local key. Configure deployment secrets before rolling out the required setting.
5. Treat the committed fallback as compromised if it was deployed: replace it and communicate that existing sessions will expire.

## Acceptance criteria

- Missing, blank, malformed Base64, and undersized secrets fail startup with a useful configuration error.
- A valid secret supports registration/login and token verification; another secret cannot verify those tokens.
