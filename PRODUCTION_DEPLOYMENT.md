# Autopay Manager — Production Deployment Guide

> **Note:** This guide documents how to run Autopay Manager safely in a production environment using the `prod` Spring profile. Do not deploy directly over plain HTTP, and always supply real secrets through environment variables or a secret manager rather than storing them in source files.

---

## 1. Activating the Production Profile

Start the packaged application with the `prod` profile enabled:

```bash
java -jar autopay-manager-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

Or via environment variable:

```bash
export SPRING_PROFILES_ACTIVE=prod
```

`application-prod.properties` overrides development defaults from `application.properties` and fails startup immediately if any required environment variable or security invariant is missing.

---

## 2. Required Environment Variables

| Variable | Required | Description | Example Placeholder |
|---|---|---|---|
| `DB_URL` | Yes | MySQL 8 JDBC URL with verified TLS enabled (no localhost fallback) | `jdbc:mysql://<db-host>:3306/autopay_manager?sslMode=VERIFY_IDENTITY&serverTimezone=UTC` |
| `DB_USERNAME` | Yes | Dedicated least-privilege MySQL application user | `<db-app-username>` |
| `DB_PASSWORD` | Yes | Strong database password injected by secret manager | `<db-app-password>` |
| `CORS_ALLOWED_ORIGINS` | Yes | Comma-separated explicit HTTPS frontend origins (no `*` wildcard) | `https://<frontend-domain>` |
| `SERVER_PORT` | Optional | Internal listening port (defaults to `8080`) | `8080` |
| `SERVER_BIND_ADDRESS` | Optional | Bind address (defaults to `127.0.0.1`; set `0.0.0.0` only inside private VPC/container networks) | `127.0.0.1` |
| `TRUSTED_PROXY_REGEX` | Optional | Regex of trusted internal reverse-proxy IPs allowed to send `X-Forwarded-*` headers | `127\.\d+\.\d+\.\d+\|10\.\d+\.\d+\.\d+` |

---

## 3. Database TLS Certificate Requirements

`ProductionSecurityConfig` enforces verified MySQL TLS connections on startup when the `prod` profile is active:

- **Forbidden URL flags:** `useSSL=false`, `sslMode=DISABLED`, `sslMode=PREFERRED`, `sslMode=REQUIRED`, `verifyServerCertificate=false`, and `allowPublicKeyRetrieval=true` are rejected.
- **Required TLS mode:** Use `sslMode=VERIFY_IDENTITY` (recommended) or `sslMode=VERIFY_CA`.
- **Truststore setup:** Configure Java's truststore (`-Djavax.net.ssl.trustStore=/path/to/truststore.jks -Djavax.net.ssl.trustStorePassword=<truststore-password>`) or append `trustCertificateKeyStoreUrl=file:/path/to/truststore.jks` so the MySQL server CA certificate is verified.

---

## 4. Database Schema & Migration Policy

- `spring.jpa.hibernate.ddl-auto=validate` is enforced in both `application.properties` and `application-prod.properties`.
- Hibernate will **never** auto-create, alter, or drop tables in production.
- Apply schema changes manually via reviewed SQL scripts (or a dedicated migration tool) after backing up `autopay_manager`, before starting the updated application.
- Integration tests remain strictly isolated to `autopay_manager_test` via `src/test/resources/application-test.properties`.

---

## 5. Reverse Proxy & HTTPS Requirements

The Spring Boot application does not terminate public TLS directly; deploy it behind a trusted HTTPS reverse proxy or load balancer (such as Nginx, Caddy, or a cloud ALB):

1. **Terminate HTTPS at the proxy:** Serve public traffic exclusively over `https://<api-domain>` with valid TLS certificates and HTTP-to-HTTPS redirection.
2. **Do not expose port 8080 publicly:** Keep `SERVER_BIND_ADDRESS=127.0.0.1` (or firewall rules restricting access solely to the trusted reverse proxy).
3. **Overwrite forwarded headers at the proxy:** Configure the proxy to overwrite (not append/pass through) client-supplied `X-Forwarded-For`, `X-Forwarded-Proto`, and `X-Forwarded-Host` headers so untrusted clients cannot spoof HTTPS or source IPs.
4. **Native forwarded header processing:** `server.forward-headers-strategy=native` configures Tomcat's `RemoteIpValve` to honor `X-Forwarded-*` headers **only** from IPs matching `TRUSTED_PROXY_REGEX`.

Example Nginx reverse-proxy header configuration:

```nginx
proxy_set_header Host $host;
proxy_set_header X-Real-IP $remote_addr;
proxy_set_header X-Forwarded-For $remote_addr;
proxy_set_header X-Forwarded-Proto $scheme;
```

---

## 6. Session, Cookie & CORS Behavior

- **Secure Cookies:** `server.servlet.session.cookie.secure=true`, `http-only=true`, `same-site=lax`, `tracking-modes=cookie`, and `timeout=30m` ensure `JSESSIONID` is transmitted only over HTTPS, inaccessible to JavaScript, and never placed in URLs.
- **CSRF Protection:** `RestCsrfService` and `CsrfProtectionInterceptor` require `GET /api/auth/csrf` and `X-CSRF-TOKEN` on all state-changing `/api/**` calls (`POST`, `PUT`, `PATCH`, `DELETE`), with token rotation on login/registration and invalidation on logout.
- **CORS:** `CorsConfig` restricts `/api/**` strictly to `CORS_ALLOWED_ORIGINS` with `allowCredentials(true)` and rejects wildcards (`*`) or blank origins.

---

## 7. Production Deployment Checklist

- [ ] Provision MySQL 8 database with TLS enabled and import CA certificate into JVM truststore.
- [ ] Verify `autopay_manager` schema backup is taken and schema matches JPA entities (`ddl-auto=validate`).
- [ ] Set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `CORS_ALLOWED_ORIGINS` via secret manager / host environment.
- [ ] Configure trusted HTTPS reverse proxy to terminate TLS, overwrite `X-Forwarded-*` headers, and block direct external access to port `8080`.
- [ ] Launch with `--spring.profiles.active=prod` and verify startup succeeds cleanly without SQL logging or stack trace exposure.
- [ ] Verify browser cookie attributes (`Secure`, `HttpOnly`, `SameSite=Lax`), CSRF flow (`GET /api/auth/csrf` -> `POST /api/auth/login`), and CORS headers from `https://<frontend-domain>`.
