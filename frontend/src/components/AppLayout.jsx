import React, { useCallback, useEffect, useLayoutEffect, useRef, useState } from "react";
import { Link, NavLink, useLocation, useNavigate } from "react-router-dom";
import {
  ArrowRight,
  BarChart3,
  Bell,
  BellRing,
  CalendarDays,
  CreditCard,
  LayoutGrid,
  Lightbulb,
  Link2,
  LogOut,
  PlusCircle,
  ReceiptIndianRupee,
  Settings,
  ShieldCheck,
  Sparkles,
  Timer,
  User,
} from "lucide-react";
import { api } from "../api/apiClient";
import { formatCurrency, formatDateDisplay } from "../utils/formatters";
import BrandLogo from "./BrandLogo";
import HeaderCoinTrack from "./HeaderCoinTrack";

const NAV_ITEMS = [
  {
    to: "/",
    label: "Overview",
    mobileLabel: "Overview",
    icon: LayoutGrid,
    iconKey: "overview",
    match: (path) => path === "/" || path === "/dashboard",
  },
  {
    to: "/autopays",
    label: "Autopays",
    mobileLabel: "Autopays",
    icon: CreditCard,
    iconKey: "autopays",
    match: (path) =>
      path === "/autopays" ||
      path === "/subscriptions" ||
      (path.startsWith("/autopays/") && path !== "/autopays/new"),
  },
  {
    to: "/transactions",
    label: "Transactions",
    mobileLabel: "Transactions",
    icon: ReceiptIndianRupee,
    iconKey: "transactions",
    match: (path) => path === "/transactions" || path.startsWith("/transactions/") || path === "/payments",
  },
];

const SUBSCRIPTION_TOOLS = [
  { to: "/autopays/new", label: "Add Subscription", icon: PlusCircle, match: (p) => p === "/autopays/new" },
  { to: "/discovery", label: "Subscription Discovery", icon: Sparkles, match: (p) => p === "/discovery" || p.startsWith("/discovery/") },
  { to: "/calendar", label: "Calendar", icon: CalendarDays, match: (p) => p === "/calendar" },
  { to: "/reminders", label: "Reminders", icon: BellRing, match: (p) => p === "/reminders" },
  { to: "/trials", label: "Trials", icon: Timer, match: (p) => p === "/trials" },
  { to: "/analytics", label: "Analytics", icon: BarChart3, match: (p) => p === "/analytics" },
  { to: "/insights", label: "Smart Insights", icon: Lightbulb, match: (p) => p === "/insights" },
];

const ACCOUNT_ITEMS = [
  {
    to: "/profile",
    label: "My Profile",
    icon: User,
    match: (p, s, h) => p === "/profile" && h !== "#security",
  },
  {
    to: "/settings",
    label: "Settings",
    icon: Settings,
    match: (p, s) => p === "/settings" && !s.includes("section=connected-accounts"),
  },
  {
    to: "/settings?section=connected-accounts",
    label: "Connected Accounts",
    icon: Link2,
    match: (p, s) => p === "/settings" && s.includes("section=connected-accounts"),
  },
  {
    to: "/profile#security",
    label: "Security & Privacy",
    icon: ShieldCheck,
    match: (p, s, h) => p === "/profile" && h === "#security",
  },
];

export default function AppLayout({ user, onLogout, children }) {
  const location = useLocation();
  const navigate = useNavigate();

  const [loggingOut, setLoggingOut] = useState(false);
  const [scrolled, setScrolled] = useState(false);
  const [profileOpen, setProfileOpen] = useState(false);
  const [notifOpen, setNotifOpen] = useState(false);
  const [pendingReminders, setPendingReminders] = useState([]);
  const [notifications, setNotifications] = useState([]);

  const navTrackRef = useRef(null);
  const linkRefs = useRef([]);
  const hasMountedPillRef = useRef(false);
  const [pillStyle, setPillStyle] = useState({
    x: 0,
    y: 0,
    width: 0,
    height: 0,
    visible: false,
    animate: false,
  });

  const profileAnchorRef = useRef(null);
  const notifAnchorRef = useRef(null);

  const initials = (user?.fullName || "User")
    .trim()
    .split(/\s+/)
    .map((part) => part[0])
    .join("")
    .slice(0, 2)
    .toUpperCase();

  const activeNavIndex = NAV_ITEMS.findIndex((item) => item.match(location.pathname));

  const measureActivePill = useCallback(() => {
    const track = navTrackRef.current;
    const activeEl = activeNavIndex >= 0 ? linkRefs.current[activeNavIndex] : null;
    if (!track || !activeEl) {
      setPillStyle((prev) => ({ ...prev, visible: false, animate: hasMountedPillRef.current }));
      return;
    }

    const shouldAnimate = hasMountedPillRef.current;
    setPillStyle({
      x: activeEl.offsetLeft,
      y: activeEl.offsetTop,
      width: activeEl.offsetWidth,
      height: activeEl.offsetHeight,
      visible: true,
      animate: shouldAnimate,
    });
    hasMountedPillRef.current = true;
  }, [activeNavIndex]);

  useLayoutEffect(() => {
    measureActivePill();
  }, [measureActivePill]);

  useEffect(() => {
    const track = navTrackRef.current;
    if (!track) return;

    const handleResize = () => measureActivePill();
    window.addEventListener("resize", handleResize);

    let observer;
    if (typeof ResizeObserver !== "undefined") {
      observer = new ResizeObserver(handleResize);
      observer.observe(track);
    }

    return () => {
      window.removeEventListener("resize", handleResize);
      if (observer) observer.disconnect();
    };
  }, [measureActivePill]);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 12);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);

  const refreshAlerts = useCallback(async () => {
    try {
      const remData = await api.getReminders();
      const pending = Array.isArray(remData)
        ? remData.filter((item) => item.reminderStatus === "PENDING" || item.reminderStatus === "SNOOZED")
        : [];
      setPendingReminders(pending);
    } catch {
      // Silently ignore so navigation stays smooth
    }
    try {
      if (api.getNotifications) {
        const notifData = await api.getNotifications(true);
        setNotifications(Array.isArray(notifData) ? notifData : []);
      }
    } catch {
      // Silently ignore
    }
  }, []);

  useEffect(() => {
    refreshAlerts();
  }, [refreshAlerts, location.pathname]);

  useEffect(() => {
    setProfileOpen(false);
    setNotifOpen(false);
  }, [location.pathname, location.search, location.hash]);

  useEffect(() => {
    if (!profileOpen && !notifOpen) return;

    const handlePointerDown = (e) => {
      if (profileAnchorRef.current && !profileAnchorRef.current.contains(e.target)) {
        setProfileOpen(false);
      }
      if (notifAnchorRef.current && !notifAnchorRef.current.contains(e.target)) {
        setNotifOpen(false);
      }
    };

    const handleKeyDown = (e) => {
      if (e.key === "Escape") {
        setProfileOpen(false);
        setNotifOpen(false);
      }
    };

    document.addEventListener("mousedown", handlePointerDown);
    window.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("mousedown", handlePointerDown);
      window.removeEventListener("keydown", handleKeyDown);
    };
  }, [profileOpen, notifOpen]);

  const handleToggleNotif = () => {
    setProfileOpen(false);
    setNotifOpen((prev) => {
      const next = !prev;
      if (next) refreshAlerts();
      return next;
    });
  };

  const handleToggleProfile = () => {
    setNotifOpen(false);
    setProfileOpen((prev) => !prev);
  };

  const handleLogoutClick = async () => {
    setLoggingOut(true);
    setProfileOpen(false);
    try {
      await onLogout();
      navigate("/login", { replace: true });
    } finally {
      setLoggingOut(false);
    }
  };

  const pendingCount = pendingReminders.length;
  const unreadNotifCount = notifications.length;
  const totalBadge = unreadNotifCount > 0 ? unreadNotifCount : pendingCount;

  return (
    <div className="app-shell">
      <div className="app-frame">
        <header className="top-nav-wrap">
          <div className={`top-nav-shell ${scrolled ? "is-scrolled" : ""}`}>
            <HeaderCoinTrack />
            <Link to="/" className="nav-brand-link" aria-label="Autopay Manager home">
              <BrandLogo variant="full" responsive size={38} />
            </Link>

            <div className="nav-center">
              <nav
                ref={navTrackRef}
                className="nav-track nav-track-compact"
                aria-label="Primary navigation"
              >
                <span
                  aria-hidden="true"
                  className={`nav-sliding-pill ${pillStyle.animate ? "" : "no-anim"}`}
                  style={{
                    transform: `translate3d(${pillStyle.x}px, ${pillStyle.y}px, 0)`,
                    width: `${pillStyle.width}px`,
                    height: `${pillStyle.height}px`,
                    opacity: pillStyle.visible ? 1 : 0,
                  }}
                />

                {NAV_ITEMS.map((item, idx) => {
                  const Icon = item.icon;
                  const isActive = idx === activeNavIndex;
                  return (
                    <NavLink
                      key={item.to}
                      to={item.to}
                      ref={(el) => {
                        linkRefs.current[idx] = el;
                      }}
                      className={`nav-link nav-link-primary ${isActive ? "nav-link-active" : ""}`}
                    >
                      <span className={`nav-icon-wrap nav-icon-${item.iconKey}`}>
                        <Icon size={16} strokeWidth={2.1} aria-hidden="true" />
                      </span>
                      <span className="nav-label">{item.label}</span>
                    </NavLink>
                  );
                })}
              </nav>
            </div>

            <div className="nav-right">
              <div className="nav-popover-anchor" ref={notifAnchorRef}>
                <button
                  type="button"
                  className="nav-icon-btn"
                  aria-label={
                    pendingCount > 0
                      ? `Notifications (${pendingCount} pending reminders)`
                      : "Notifications"
                  }
                  aria-expanded={notifOpen}
                  aria-haspopup="true"
                  onClick={handleToggleNotif}
                  title="Reminders & notifications"
                >
                  <Bell
                    size={18}
                    strokeWidth={2}
                    className={totalBadge > 0 ? "nav-bell-ring" : ""}
                    aria-hidden="true"
                  />
                  {totalBadge > 0 && (
                    <span className="nav-notif-badge num" aria-hidden="true">
                      {totalBadge > 9 ? "9+" : totalBadge}
                    </span>
                  )}
                </button>

                {notifOpen && (
                  <div className="nav-dropdown nav-dropdown-wide dropdown-enter" role="menu" aria-label="Pending reminders">
                    <div className="dropdown-header">
                      <div className="dropdown-header-row">
                        <span className="dropdown-user-name">Alerts &amp; Reminders</span>
                        <span className="badge badge-info num">
                          {unreadNotifCount} unread · {pendingCount} due
                        </span>
                      </div>
                      <div className="dropdown-user-email">
                        Scheduled daily at 9:00 AM IST
                      </div>
                    </div>

                    {unreadNotifCount === 0 && pendingCount === 0 ? (
                      <div className="notif-empty">
                        No unread notifications or pending reminders right now.
                      </div>
                    ) : (
                      <div className="notif-list">
                        {notifications.slice(0, 3).map((n) => (
                          <Link
                            key={`n-${n.id}`}
                            to="/reminders"
                            className="notif-item"
                            role="menuitem"
                            onClick={() => setNotifOpen(false)}
                          >
                            <div>
                              <div className="notif-item-title">{n.title}</div>
                              <div className="notif-item-meta">{n.message}</div>
                            </div>
                          </Link>
                        ))}
                        {pendingReminders.slice(0, 4).map((rem) => (
                          <Link
                            key={`r-${rem.id}`}
                            to="/reminders"
                            className="notif-item"
                            role="menuitem"
                            onClick={() => setNotifOpen(false)}
                          >
                            <div>
                              <div className="notif-item-title">{rem.merchantName || "Mandate"}</div>
                              <div className="notif-item-meta">
                                {formatDateDisplay(rem.reminderDate)} •{" "}
                                {rem.daysBefore === 0
                                  ? "Payment day"
                                  : `${rem.daysBefore}d before`}
                              </div>
                            </div>
                            <span className="notif-item-amount num">
                              {formatCurrency(rem.amount, rem.currency)}
                            </span>
                          </Link>
                        ))}
                      </div>
                    )}

                    <Link
                      to="/reminders"
                      className="notif-footer"
                      role="menuitem"
                      onClick={() => setNotifOpen(false)}
                    >
                      <span>View all reminders</span>
                      <ArrowRight size={14} />
                    </Link>
                  </div>
                )}
              </div>

              <div className="nav-popover-anchor" ref={profileAnchorRef}>
                <button
                  type="button"
                  className="avatar-trigger"
                  aria-label="Open profile menu"
                  aria-expanded={profileOpen}
                  aria-haspopup="menu"
                  onClick={handleToggleProfile}
                  title={user?.fullName || "Account"}
                >
                  {initials || "U"}
                </button>

                {profileOpen && (
                  <div className="nav-dropdown nav-dropdown-scrollable dropdown-enter" role="menu" aria-label="Profile menu">
                    <div className="dropdown-header">
                      <div className="dropdown-user-name">{user?.fullName || "User"}</div>
                      <div className="dropdown-user-email">{user?.email || ""}</div>
                    </div>

                    <div className="dropdown-menu">
                      <div className="dropdown-section-label" aria-hidden="true">
                        Subscription Tools
                      </div>
                      {SUBSCRIPTION_TOOLS.map((item) => {
                        const Icon = item.icon;
                        const active = item.match(location.pathname);
                        return (
                          <Link
                            key={item.to}
                            to={item.to}
                            className={`dropdown-item ${active ? "is-active" : ""}`}
                            role="menuitem"
                            aria-current={active ? "page" : undefined}
                            onClick={() => setProfileOpen(false)}
                          >
                            <Icon size={16} aria-hidden="true" />
                            <span>{item.label}</span>
                          </Link>
                        );
                      })}

                      <div className="dropdown-divider" role="separator" />

                      <div className="dropdown-section-label" aria-hidden="true">
                        Account
                      </div>
                      {ACCOUNT_ITEMS.map((item) => {
                        const Icon = item.icon;
                        const active = item.match(location.pathname, location.search, location.hash);
                        return (
                          <Link
                            key={item.to}
                            to={item.to}
                            className={`dropdown-item ${active ? "is-active" : ""}`}
                            role="menuitem"
                            aria-current={active ? "page" : undefined}
                            onClick={() => setProfileOpen(false)}
                          >
                            <Icon size={16} aria-hidden="true" />
                            <span>{item.label}</span>
                          </Link>
                        );
                      })}

                      <button
                        type="button"
                        className="dropdown-item dropdown-item-danger"
                        role="menuitem"
                        onClick={handleLogoutClick}
                        disabled={loggingOut}
                      >
                        <LogOut size={16} aria-hidden="true" />
                        <span>{loggingOut ? "Signing out..." : "Sign Out"}</span>
                      </button>
                    </div>
                  </div>
                )}
              </div>
            </div>
          </div>
        </header>

        <main className="main-workspace">
          <div key={location.pathname} className="page-transition">
            {children}
          </div>
        </main>
      </div>

      {/* Responsive Mobile Bottom Navigation — exact 3 primary tabs */}
      <nav className="mobile-bottom-nav" aria-label="Mobile navigation">
        <div className="mobile-nav-track mobile-nav-three">
          {NAV_ITEMS.map((item, idx) => {
            const Icon = item.icon;
            const isActive = idx === activeNavIndex;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                className={`mobile-nav-link ${isActive ? "is-active" : ""}`}
              >
                <Icon size={18} strokeWidth={2.1} aria-hidden="true" />
                <span>{item.mobileLabel}</span>
              </NavLink>
            );
          })}
        </div>
      </nav>
    </div>
  );
}
