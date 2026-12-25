import React, { useEffect, useRef, useState } from "react";
import { api } from "../api/apiClient";

/**
 * Renders the official Google Identity Services (GIS) "Continue with Google" button.
 * Falls back gracefully when GOOGLE_SIGNIN_CLIENT_ID is not configured or GIS script is offline.
 */
export default function GoogleSignInButton({
  text = "continue_with",
  onCredential,
  onError,
  disabled = false,
}) {
  const buttonRef = useRef(null);
  const [config, setConfig] = useState({ loaded: false, enabled: false, clientId: null });
  const [gisReady, setGisReady] = useState(false);

  useEffect(() => {
    let active = true;
    async function loadConfig() {
      try {
        const res = await api.getAuthProviders();
        if (active) {
          setConfig({
            loaded: true,
            enabled: Boolean(res?.googleSignInEnabled && res?.googleSignInClientId),
            clientId: res?.googleSignInClientId || null,
          });
        }
      } catch {
        if (active) {
          setConfig({ loaded: true, enabled: false, clientId: null });
        }
      }
    }
    loadConfig();
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (!config.enabled || !config.clientId) return;

    const tryInit = () => {
      if (window.google?.accounts?.id && buttonRef.current) {
        try {
          window.google.accounts.id.initialize({
            client_id: config.clientId,
            callback: (response) => {
              if (response?.credential) {
                onCredential?.(response.credential);
              } else {
                onError?.("Google did not return an ID token. Please try again.");
              }
            },
            auto_select: false,
            cancel_on_tap_outside: true,
          });
          buttonRef.current.innerHTML = "";
          window.google.accounts.id.renderButton(buttonRef.current, {
            type: "standard",
            theme: "outline",
            size: "large",
            text,
            shape: "pill",
            width: Math.min(340, buttonRef.current.offsetWidth || 320),
          });
          setGisReady(true);
        } catch {
          onError?.("Unable to initialize Google Sign-In button.");
        }
        return true;
      }
      return false;
    };

    if (tryInit()) return;

    let attempts = 0;
    const timer = setInterval(() => {
      attempts += 1;
      if (tryInit() || attempts > 25) {
        clearInterval(timer);
      }
    }, 200);
    return () => clearInterval(timer);
  }, [config.enabled, config.clientId, text, onCredential, onError]);

  if (!config.loaded) {
    return null;
  }

  if (!config.enabled) {
    return (
      <div
        className="fs-xs text-secondary"
        style={{
          textAlign: "center",
          padding: "0.55rem 0.75rem",
          borderRadius: "999px",
          border: "1px dashed var(--border-strong)",
          background: "var(--surface-subtle)",
        }}
      >
        Google Sign-In is disabled until <code>GOOGLE_SIGNIN_CLIENT_ID</code> is configured.
      </div>
    );
  }

  return (
    <div style={{ display: "flex", flexDirection: "column", alignItems: "center", gap: "0.35rem", opacity: disabled ? 0.6 : 1, pointerEvents: disabled ? "none" : "auto" }}>
      <div ref={buttonRef} style={{ width: "100%", display: "flex", justifyContent: "center", minHeight: "40px" }} />
      {!gisReady && (
        <span className="fs-xs text-secondary">Loading Google Sign-In...</span>
      )}
    </div>
  );
}
