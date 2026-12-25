import React, { useCallback, useEffect, useState } from "react";
import { Navigate, Route, Routes } from "react-router-dom";
import { api, clearCsrfToken } from "./api/apiClient";
import AppLayout from "./components/AppLayout";
import Toast from "./components/Toast";
import AddAutopayPage from "./pages/AddAutopayPage";
import AnalyticsPage from "./pages/AnalyticsPage";
import AutopaysPage from "./pages/AutopaysPage";
import CalendarPage from "./pages/CalendarPage";
import DashboardPage from "./pages/DashboardPage";
import FreeTrialsPage from "./pages/FreeTrialsPage";
import HomePage from "./pages/HomePage";
import InsightsPage from "./pages/InsightsPage";
import LoginPage from "./pages/LoginPage";
import ProfilePage from "./pages/ProfilePage";
import RegisterPage from "./pages/RegisterPage";
import RemindersPage from "./pages/RemindersPage";
import SettingsPage from "./pages/SettingsPage";
import SubscriptionDetailsPage from "./pages/SubscriptionDetailsPage";
import SubscriptionDiscoveryPage from "./pages/SubscriptionDiscoveryPage";
import TransactionsPage from "./pages/TransactionsPage";

export default function App() {
  const [user, setUser] = useState(null);
  const [authChecked, setAuthChecked] = useState(false);
  const [toast, setToast] = useState(null);

  const showToast = useCallback((message, type = "info") => {
    setToast({ message, type, id: Date.now() });
  }, []);

  useEffect(() => {
    if (!toast) return;
    const timer = setTimeout(() => setToast(null), 4000);
    return () => clearTimeout(timer);
  }, [toast]);

  useEffect(() => {
    let active = true;
    async function restoreSession() {
      try {
        await api.getCsrf();
        const currentUser = await api.getCurrentUser();
        if (active) setUser(currentUser);
      } catch {
        if (active) setUser(null);
      } finally {
        if (active) setAuthChecked(true);
      }
    }
    restoreSession();
    return () => {
      active = false;
    };
  }, []);

  const handleSessionExpired = useCallback(() => {
    setUser(null);
    clearCsrfToken();
    showToast("Your session has expired. Please sign in again.", "error");
  }, [showToast]);

  const handleLogout = useCallback(async () => {
    try {
      await api.logout();
    } catch {
      clearCsrfToken();
    }
    setUser(null);
    showToast("You have been signed out safely.", "info");
  }, [showToast]);

  if (!authChecked) {
    return (
      <div className="loading-screen">
        <div className="spinner" />
        <div>Initializing secure session...</div>
      </div>
    );
  }

  const renderProtected = (element) => {
    if (!user) {
      return <Navigate to="/login" replace />;
    }
    return (
      <AppLayout user={user} onLogout={handleLogout}>
        {element}
      </AppLayout>
    );
  };

  return (
    <>
      <Toast toast={toast} onDismiss={() => setToast(null)} />

      <Routes>
        <Route
          path="/login"
          element={
            user ? (
              <Navigate to="/" replace />
            ) : (
              <LoginPage onAuthSuccess={setUser} showToast={showToast} />
            )
          }
        />
        <Route
          path="/register"
          element={
            user ? (
              <Navigate to="/" replace />
            ) : (
              <RegisterPage onAuthSuccess={setUser} showToast={showToast} />
            )
          }
        />

        <Route
          path="/"
          element={
            user ? (
              renderProtected(
                <DashboardPage
                  user={user}
                  onSessionExpired={handleSessionExpired}
                  showToast={showToast}
                />
              )
            ) : (
              <HomePage />
            )
          }
        />
        <Route
          path="/dashboard"
          element={<Navigate to={user ? "/" : "/login"} replace />}
        />

        <Route
          path="/subscriptions"
          element={<Navigate to="/autopays" replace />}
        />
        <Route
          path="/autopays"
          element={renderProtected(
            <AutopaysPage
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />
        <Route
          path="/autopays/new"
          element={renderProtected(
            <AddAutopayPage
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />
        <Route
          path="/autopays/:id"
          element={renderProtected(
            <SubscriptionDetailsPage
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />
        <Route
          path="/autopays/:id/edit"
          element={renderProtected(
            <AddAutopayPage
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />
        <Route
          path="/calendar"
          element={renderProtected(
            <CalendarPage
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />
        <Route
          path="/payments"
          element={renderProtected(
            <TransactionsPage
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />
        <Route
          path="/transactions"
          element={renderProtected(
            <TransactionsPage
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />
        <Route
          path="/reminders"
          element={renderProtected(
            <RemindersPage
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />
        <Route
          path="/trials"
          element={renderProtected(
            <FreeTrialsPage
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />
        <Route
          path="/analytics"
          element={renderProtected(
            <AnalyticsPage
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />
        <Route
          path="/insights"
          element={renderProtected(
            <InsightsPage
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />
        <Route
          path="/discovery"
          element={renderProtected(
            <SubscriptionDiscoveryPage
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />
        <Route
          path="/profile"
          element={renderProtected(
            <ProfilePage
              user={user}
              onUserUpdated={setUser}
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />
        <Route
          path="/settings"
          element={renderProtected(
            <SettingsPage
              onSessionExpired={handleSessionExpired}
              showToast={showToast}
            />
          )}
        />

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </>
  );
}
