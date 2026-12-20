<<<<<<< HEAD
import React, { useCallback, useEffect, useLayoutEffect, useRef, useState } from "react";
=======
import React, { useEffect, useState } from "react";
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
import { Link, NavLink, useLocation, useNavigate } from "react-router-dom";
import {
  ArrowRight,
  Bell,
  BellRing,
  CreditCard,
  LayoutGrid,
  LogOut,
  Menu,
  PlusCircle,
  ReceiptIndianRupee,
  Settings,
  User,
  X,
} from "lucide-react";
import { api } from "../api/apiClient";
import { formatDateDisplay, formatINR } from "../utils/formatters";
import BrandLogo from "./BrandLogo";

const NAV_ITEMS = [
<<<<<<< HEAD
  { to: "/", label: "Overview", mobileLabel: "Overview", icon: LayoutGrid, iconKey: "overview", end: true },
  { to: "/autopays", label: "My Autopays", mobileLabel: "Autopays", icon: CreditCard, iconKey: "autopays", end: true },
  { to: "/autopays/new", label: "New Mandate", mobileLabel: "New", icon: PlusCircle, iconKey: "mandate" },
  { to: "/transactions", label: "Transactions", mobileLabel: "Ledger", icon: ReceiptIndianRupee, iconKey: "transactions" },
  { to: "/reminders", label: "Reminders", mobileLabel: "Alerts", icon: BellRing, iconKey: "reminders" },
];

export default function AppLayout({ user, onLogout, children }) {
  const location = useLocation();
=======
  { to: "/", label: "Overview", icon: LayoutGrid, end: true },
  { to: "/autopays", label: "My Autopays", icon: CreditCard, end: true },
  { to: "/autopays/new", label: "New Mandate", icon: PlusCircle },
  { to: "/transactions", label: "Transactions", icon: ReceiptIndianRupee },
  { to: "/reminders", label: "Reminders", icon: BellRing },
  { to: "/profile", label: "Profile", icon: User },
];

export default function AppLayout({ user, onLogout, children }) {
  const [loggingOut, setLoggingOut] = useState(false);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
  const navigate = useNavigate();
  const location = useLocation();

<<<<<<< HEAD
  const [loggingOut, setLoggingOut] = useState(false);
  const [scrolled, setScrolled] = useState(false);
  const [profileOpen, setProfileOpen] = useState(false);
  const [notifOpen, setNotifOpen] = useState(false);
  const [pendingReminders, setPendingReminders] = useState([]);
=======
  // Close mobile drawer automatically on route changes
  useEffect(() => {
    setMobileMenuOpen(false);
  }, [location.pathname]);

  // Allow Escape key to close the mobile navigation drawer
  useEffect(() => {
    if (!mobileMenuOpen) return;
    const onKeyDown = (e) => {
      if (e.key === "Escape") setMobileMenuOpen(false);
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [mobileMenuOpen]);
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806

  // Sliding active pill state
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

  // Refs for click-outside closing
  const profileAnchorRef = useRef(null);
  const notifAnchorRef = useRef(null);

  const initials = (user?.fullName || "User")
    .trim()
    .split(/\s+/)
    .map((part) => part[0])
    .join("")
    .slice(0, 2)
    .toUpperCase();

  // Track active nav index based on current pathname
  const activeNavIndex = NAV_ITEMS.findIndex((item) => {
    if (item.end) {
      return location.pathname === item.to;
    }
    return location.pathname === item.to || location.pathname.startsWith(`${item.to}/`);
  });

  // Measure and animate the sliding purple pill indicator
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

  // Subtle elevated header on scroll
  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 12);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);

  // Load live pending reminders for the notification bell
  const refreshPendingReminders = useCallback(async () => {
    try {
      const data = await api.getReminders();
      const pending = Array.isArray(data)
        ? data.filter((item) => item.reminderStatus === "PENDING")
        : [];
      setPendingReminders(pending);
    } catch {
      // Silently ignore so header never interrupts navigation or tests
    }
  }, []);

  useEffect(() => {
    refreshPendingReminders();
  }, [refreshPendingReminders, location.pathname]);

  // Close popovers on route change
  useEffect(() => {
    setProfileOpen(false);
    setNotifOpen(false);
  }, [location.pathname]);

  // Close popovers on outside click or Escape key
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
      if (next) refreshPendingReminders();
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

  return (
    <div className="app-shell">
<<<<<<< HEAD
      <div className="app-frame">
        {/* Sticky Floating Horizontal Top Navigation */}
        <header className="top-nav-wrap">
          <div className={`top-nav-shell ${scrolled ? "is-scrolled" : ""}`}>
            {/* Left: Official AutoPay Manager Logo */}
            <Link to="/" className="nav-brand-link" aria-label="Autopay Manager home">
              <BrandLogo variant="full" responsive size={40} />
            </Link>

            {/* Center: Horizontal Navigation with Sliding Pill Indicator */}
            <div className="nav-center">
              <nav
                ref={navTrackRef}
                className="nav-track"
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
                  return (
                    <NavLink
                      key={item.to}
                      to={item.to}
                      end={item.end}
                      ref={(el) => {
                        linkRefs.current[idx] = el;
                      }}
                      className={({ isActive }) =>
                        `nav-link ${isActive ? "nav-link-active" : ""}`
                      }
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

            {/* Right: Notification Bell + Circular Profile Avatar Dropdown */}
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
                >
                  <Bell
                    size={18}
                    strokeWidth={2}
                    className={pendingCount > 0 ? "nav-bell-ring" : ""}
                    aria-hidden="true"
                  />
                  {pendingCount > 0 && (
                    <span className="nav-notif-badge num" aria-hidden="true">
                      {pendingCount > 9 ? "9+" : pendingCount}
                    </span>
                  )}
                </button>

                {notifOpen && (
                  <div className="nav-dropdown nav-dropdown-wide" role="menu" aria-label="Pending reminders">
                    <div className="dropdown-header">
                      <div className="dropdown-header-row">
                        <span className="dropdown-user-name">Pending Reminders</span>
                        <span className="badge badge-info num">{pendingCount} upcoming</span>
                      </div>
                      <div className="dropdown-user-email">
                        Dispatched daily at 9:00 AM IST
                      </div>
                    </div>

                    {pendingCount === 0 ? (
                      <div className="notif-empty">
                        No pending payment reminders right now.
                      </div>
                    ) : (
                      <div className="notif-list">
                        {pendingReminders.slice(0, 5).map((rem) => (
                          <Link
                            key={rem.id}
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
                              {formatINR(rem.amount)}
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
                  <div className="nav-dropdown" role="menu" aria-label="Profile menu">
                    <div className="dropdown-header">
                      <div className="dropdown-user-name">{user?.fullName || "User"}</div>
                      <div className="dropdown-user-email">{user?.email || ""}</div>
                    </div>
                    <div className="dropdown-menu">
                      <Link
                        to="/profile"
                        className="dropdown-item"
                        role="menuitem"
                        onClick={() => setProfileOpen(false)}
                      >
                        <User size={16} aria-hidden="true" />
                        <span>Profile</span>
                      </Link>
                      <Link
                        to="/profile"
                        className="dropdown-item"
                        role="menuitem"
                        onClick={() => setProfileOpen(false)}
                      >
                        <Settings size={16} aria-hidden="true" />
                        <span>Account Settings</span>
                      </Link>
                      <div className="dropdown-divider" role="separator" />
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

        {/* Active Page Content with Smooth Entrance Transition */}
        <main className="main-workspace">
          <div key={location.pathname} className="page-transition">
            {children}
          </div>
        </main>
      </div>

      {/* Responsive Mobile Bottom Navigation */}
      <nav className="mobile-bottom-nav" aria-label="Mobile navigation">
        <div className="mobile-nav-track">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.end}
                className={({ isActive }) =>
                  `mobile-nav-link ${isActive ? "is-active" : ""}`
                }
              >
                <Icon size={18} strokeWidth={2.1} aria-hidden="true" />
                <span>{item.mobileLabel}</span>
              </NavLink>
            );
          })}
        </div>
      </nav>
=======
      {/* Mobile Drawer Backdrop */}
      {mobileMenuOpen && (
        <div
          className="sidebar-backdrop"
          onClick={() => setMobileMenuOpen(false)}
          aria-hidden="true"
        />
      )}

      {/* Left Fintech Sidebar Navigation */}
      <aside
        className={`app-sidebar ${mobileMenuOpen ? "app-sidebar-open" : ""}`}
        aria-label="Workspace sidebar"
      >
        <div className="sidebar-brand-row">
          <Link to="/" className="sidebar-brand-link">
            <BrandLogo size={36} />
            <div className="sidebar-brand-text">
              <span className="sidebar-brand-name">Autopay Manager</span>
              <span className="sidebar-brand-tag">Recurring Finance</span>
            </div>
          </Link>
          <button
            type="button"
            className="icon-btn sidebar-close-btn"
            onClick={() => setMobileMenuOpen(false)}
            aria-label="Close navigation menu"
          >
            <X size={18} />
          </button>
        </div>

        <div className="sidebar-section-label">Workspace</div>
        <nav className="sidebar-nav" aria-label="Primary navigation">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.end}
                className={({ isActive }) =>
                  `sidebar-link ${isActive ? "sidebar-link-active" : ""}`
                }
              >
                <Icon size={17} strokeWidth={2} />
                <span>{item.label}</span>
              </NavLink>
            );
          })}
        </nav>

        <div className="sidebar-footer">
          <div className="sidebar-user-card">
            <div className="sidebar-avatar">{initials || "U"}</div>
            <div className="sidebar-user-meta">
              <div className="sidebar-user-name">{user?.fullName || "User"}</div>
              <div className="sidebar-user-email">{user?.email || ""}</div>
            </div>
          </div>

          <button
            type="button"
            className="sidebar-signout-btn"
            onClick={handleLogoutClick}
            disabled={loggingOut}
            title="Sign Out"
          >
            <LogOut size={15} />
            <span>{loggingOut ? "Signing out..." : "Sign Out"}</span>
          </button>
        </div>
      </aside>

      {/* Main Content Area */}
      <div className="app-content-column">
        <header className="top-header">
          <div className="top-header-left">
            <button
              type="button"
              className="icon-btn mobile-menu-btn"
              onClick={() => setMobileMenuOpen(true)}
              aria-label="Open navigation menu"
            >
              <Menu size={18} />
            </button>

            <div>
              <h1 className="top-greeting">Welcome back, {firstName}</h1>
              <div className="top-substatus">INR Ledger • Daily reminders at 9:00 AM IST</div>
            </div>
          </div>

          <div className="top-actions">
            <Link to="/transactions" className="btn btn-secondary">
              <ReceiptIndianRupee size={15} />
              <span>Record Payment</span>
            </Link>
            <Link to="/autopays/new" className="btn btn-primary">
              <PlusCircle size={15} />
              <span>New Mandate</span>
            </Link>
          </div>
        </header>

        <main className="main-workspace">{children}</main>
      </div>
>>>>>>> 32c9b694860aa3acaa5af55e240ea7cdcc8fe806
    </div>
  );
}
