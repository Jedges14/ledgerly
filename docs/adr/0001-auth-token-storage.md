# ADR 0001: Access token storage and transport

- Status: accepted
- Date: 2026-11-29

## Context

The API issues a JWT access token at register/login. The SPA must send it on every request.
In production the frontend and API will likely live on different hosts (e.g. a static host for the
SPA and a separate host for the API), which makes cookies cross-site.

Options considered:

1. **httpOnly cookie.** JavaScript can't read the token, so XSS can't steal it. But cookies are
   sent automatically, so the API needs CSRF protection, and a cross-site deployment needs
   `SameSite=None; Secure` cookies plus credentialed CORS, which browsers increasingly restrict
   (third-party cookie blocking).
2. **Bearer token held by the SPA** (memory plus `sessionStorage`), sent in the `Authorization` header.
   No CSRF exposure because nothing is sent automatically, and it works cross-origin with plain CORS.
   The risk is that a successful XSS could read the token.

## Decision

Option 2: a short-lived bearer token (default 60 minutes, `JWT_ACCESS_TOKEN_TTL`) stored in
`sessionStorage` (cleared when the tab closes) and sent as `Authorization: Bearer`.

Mitigations for the XSS risk:
- React escapes rendered content; the app never uses `dangerouslySetInnerHTML`.
- No third-party scripts are loaded.
- Short token lifetime; logout clears the token; a 401 from the API clears it and redirects to login.
- CORS only allows the configured frontend origin.

## Consequences

- The API is stateless and CSRF protection is disabled on purpose (no cookie auth).
- There is no refresh token yet: users log in again after the token expires. A refresh-token
  flow with an httpOnly cookie scoped to `/api/v1/auth/refresh` is a possible follow-up.
