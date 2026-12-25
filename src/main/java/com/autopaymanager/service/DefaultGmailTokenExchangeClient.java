package com.autopaymanager.service;

import com.autopaymanager.config.GoogleIntegrationProperties;
import com.google.api.client.auth.oauth2.TokenResponseException;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeTokenRequest;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleRefreshTokenRequest;
import com.google.api.client.googleapis.auth.oauth2.GoogleTokenResponse;
import com.google.api.client.http.GenericUrl;
import com.google.api.client.http.HttpRequest;
import com.google.api.client.http.HttpResponse;
import com.google.api.client.http.UrlEncodedContent;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.Profile;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import java.io.IOException;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Official Google API Client implementation for Gmail OAuth token exchange, refresh, and revocation.
 */
@Service
public class DefaultGmailTokenExchangeClient implements GmailTokenExchangeClient {

    private static final String TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
    private static final String REVOKE_ENDPOINT = "https://oauth2.googleapis.com/revoke";

    private final GoogleIntegrationProperties properties;

    public DefaultGmailTokenExchangeClient(GoogleIntegrationProperties properties) {
        this.properties = properties;
    }

    @Override
    public TokenResult exchangeAuthorizationCode(String code, String redirectUri) {
        try {
            GoogleTokenResponse response = new GoogleAuthorizationCodeTokenRequest(
                    new NetHttpTransport(),
                    GsonFactory.getDefaultInstance(),
                    TOKEN_ENDPOINT,
                    properties.getOauthClientId(),
                    properties.getOauthClientSecret(),
                    code,
                    redirectUri
            ).execute();

            return new TokenResult(
                    response.getAccessToken(),
                    response.getRefreshToken(),
                    response.getExpiresInSeconds(),
                    response.getScope(),
                    response.getIdToken()
            );
        } catch (TokenResponseException ex) {
            String err = ex.getDetails() != null ? ex.getDetails().getError() : "token_exchange_failed";
            throw new IllegalStateException("Google token exchange failed: " + err);
        } catch (IOException ex) {
            throw new IllegalStateException("Network error during Google token exchange");
        }
    }

    @Override
    public TokenResult refreshAccessToken(String refreshToken) {
        try {
            GoogleTokenResponse response = new GoogleRefreshTokenRequest(
                    new NetHttpTransport(),
                    GsonFactory.getDefaultInstance(),
                    refreshToken,
                    properties.getOauthClientId(),
                    properties.getOauthClientSecret()
            ).execute();

            return new TokenResult(
                    response.getAccessToken(),
                    response.getRefreshToken(),
                    response.getExpiresInSeconds(),
                    response.getScope(),
                    response.getIdToken()
            );
        } catch (TokenResponseException ex) {
            String err = ex.getDetails() != null ? ex.getDetails().getError() : "invalid_grant";
            throw new IllegalStateException("REVOKED_OR_INVALID:" + err);
        } catch (IOException ex) {
            throw new IllegalStateException("Network error while refreshing Gmail access token");
        }
    }

    @Override
    public void revokeToken(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        try {
            HttpRequest request = new NetHttpTransport().createRequestFactory()
                    .buildPostRequest(new GenericUrl(REVOKE_ENDPOINT),
                            new UrlEncodedContent(Map.of("token", token)));
            HttpResponse response = request.execute();
            response.disconnect();
        } catch (Exception ignored) {
            // Best-effort revocation; local encrypted tokens are always purged regardless.
        }
    }

    @Override
    public GoogleUserInfo extractEmailAndSubject(String idTokenString, String accessToken) {
        String subject = null;
        String email = null;

        if (idTokenString != null && !idTokenString.isBlank()) {
            try {
                GoogleIdToken parsed = GoogleIdToken.parse(GsonFactory.getDefaultInstance(), idTokenString);
                if (parsed != null && parsed.getPayload() != null) {
                    subject = parsed.getPayload().getSubject();
                    email = parsed.getPayload().getEmail();
                }
            } catch (Exception ignored) {
                // Fallback to Gmail profile lookup below
            }
        }

        if ((email == null || email.isBlank()) && accessToken != null && !accessToken.isBlank()) {
            try {
                GoogleCredentials credentials = GoogleCredentials.create(new AccessToken(accessToken, null));
                Gmail gmail = new Gmail.Builder(
                        new NetHttpTransport(),
                        GsonFactory.getDefaultInstance(),
                        new HttpCredentialsAdapter(credentials))
                        .setApplicationName("AutoPay-Manager")
                        .build();
                Profile profile = gmail.users().getProfile("me").execute();
                if (profile != null) {
                    email = profile.getEmailAddress();
                }
            } catch (Exception ignored) {
                // Email remains null if unavailable; connection still succeeds if tokens are valid.
            }
        }

        return new GoogleUserInfo(subject, email != null ? email.trim().toLowerCase() : null);
    }
}
