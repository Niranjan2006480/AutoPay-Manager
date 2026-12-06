import React, { useEffect, useState } from "react";
import { Link, NavLink, useLocation, useNavigate } from "react-router-dom";
import {
  BellRing,
  CreditCard,
  LayoutGrid,
  LogOut,
  Menu,
  PlusCircle,
  ReceiptIndianRupee,
  User,
  X,
} from "lucide-react";
import BrandLogo from "./BrandLogo";

const NAV_ITEMS = [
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
  const navigate = useNavigate();
  const location = useLocation();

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

  const handleLogoutClick = async () => {
    setLoggingOut(true);
    try {
      await onLogout();
      navigate("/login", { replace: true });
    } finally {
      setLoggingOut(false);
    }
  };

  const firstName = (user?.fullName || "there").trim().split(/\s+/)[0];

  const initials = (user?.fullName || "User")
    .trim()
    .split(/\s+/)
    .map((part) => part[0])
    .join("")
    .slice(0, 2)
    .toUpperCase();

  return (
    <div className="app-shell">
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
    </div>
  );
}
