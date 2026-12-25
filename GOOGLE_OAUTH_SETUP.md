# Google Sign-In & Gmail OAuth Setup Guide

AutoPay-Manager implements **two independent Google integrations**:

1. **Google Sign-In** (Google Identity Services) — authentication & optional account linking via `POST /api/auth/google`.
2. **Gmail OAuth** (Server-side Authorization Code flow) — read-only subscription discovery via `/api/integrations/gmail/**`.

---

## 1. Environment Variables (`.env`)

Copy `.env.example` to `.env` (never commit `.env` or any `client_secret*.json` file to Git):

```env
GOOGLE_SIGNIN_CLIENT_ID=<your-web-client-id>.apps.googleusercontent.com
GOOGLE_CLIENT_ID=<your-oauth-client-id>.apps.googleusercontent.com
GOOGLE_CLIENT_SECRET=<your-oauth-client-secret>
GOOGLE_REDIRECT_URI=http://localhost:8080/api/integrations/gmail/callback
GOOGLE_TOKEN_ENCRYPTION_KEY=<base64-encoded-32-byte-key>
FRONTEND_URL=http://localhost:5173
```

Generate a strong 256-bit AES-GCM encryption key:

```bash
openssl rand -base64 32
```

---

## 2. Google Cloud Console Configuration

1. Create or select a Google Cloud project.
2. Enable the **Gmail API**.
3. Configure the **OAuth consent screen**:
   - Add scopes: `openid`, `email`, `https://www.googleapis.com/auth/gmail.readonly`.
   - While in **Testing** mode, add test user Gmail addresses explicitly.
4. Under **Credentials → Create Credentials → OAuth client ID (Web application)**:
   - **Authorized JavaScript origins:**
     - `http://localhost:5173` (Vite dev)
     - `http://localhost:3001` (Docker Compose)
     - `https://your-production-domain.example` (production)
   - **Authorized redirect URIs:**
     - `http://localhost:8080/api/integrations/gmail/callback`
     - `https://your-production-domain.example/api/integrations/gmail/callback`

---

## 3. Google Restricted Scope Verification Requirements (Before Public Release)

`https://www.googleapis.com/auth/gmail.readonly` is classified by Google as a **restricted scope**. Before making Gmail Discovery available to the general public (moving the consent screen from *Testing* to *Production*):

1. **Google OAuth App Verification:** Submit a demo video showing the full consent screen, scope justification, disconnect/revocation flow, and minimal data use.
2. **Privacy Policy & Limited Use Compliance:** Publish a privacy policy explicitly disclosing Google API Services User Data Policy Limited Use adherence (no ads, no selling/transferring data, minimal storage).
3. **Security Assessment (CASA):** Complete Google's required third-party **Cloud Application Security Assessment (CASA)** (typically Tier 2) and maintain annual re-verification.
4. **HTTPS Only:** Production deployment must terminate TLS with `GOOGLE_REDIRECT_URI` and `FRONTEND_URL` using `https://`.
5. **User Revocation & Data Deletion:** Users can revoke access and delete stored encrypted tokens (plus optionally delete detections and sync history) via **Settings → Connected Accounts → Gmail → Disconnect Gmail**.

---

## 4. Security Architecture Summary

- **Google Sign-In:** Verifies RS256 signature, issuer, audience, and expiry via Google's official `GoogleIdTokenVerifier`. Uses Google's stable `sub` claim. Never auto-merges an existing password account based only on matching email (returns HTTP 409 Conflict instead).
- **Gmail OAuth:** Separate authorization code flow with `access_type=offline`, CSPRNG session/user-bound single-use `state`, and **AES-256-GCM** encrypted token storage (random 96-bit IV per token). Tokens are never logged or returned to the frontend.
- **Data Minimization:** Uses keyword + date-range Gmail search queries, incremental `historyId` sync with 404 fallback, deduplication via `gmail_processed_messages` and `dedupe_key`, and stores only parsed fields + capped evidence snippets.
