import React, { useState } from "react";
import { Link, NavLink, useNavigate } from "react-router-dom";
import {
  BellRing,
  CheckSquare,
  CreditCard,
  LayoutGrid,
  LogOut,
  PlusCircle,
  ReceiptIndianRupee,
  User,
} from "lucide-react";
import BrandLogo from "./BrandLogo";

export default function AppLayout({ user, onLogout, children }) {
  const [loggingOut, setLoggingOut] = useState(false);
  const navigate = useNavigate();

  const navItems = [
    { to: "/", label: "Overview", icon: LayoutGrid, end: true },
    { to: "/autopays", label: "My Autopays", icon: CreditCard, end: true },
    { to: "/autopays/new", label: "New Mandate", icon: CheckSquare },
    { to: "/transactions", label: "Transactions", icon: ReceiptIndianRupee },
    { to: "/reminders", label: "Reminders", icon: BellRing },
    { to: "/profile", label: "Profile", icon: User },
  ];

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
      <div className="app-frame">
        {/* Top Floating Pill Header (Brand Logo + Greeting + Primary Actions) */}
        <header className="top-pill-bar">
          <div className="top-brand-group">
            <Link to="/" className="top-brand-link">
              <BrandLogo size={36} />
              <div className="top-brand-text">
                <span className="top-brand-name">Autopay</span>
                <span className="top-brand-tag">Manager</span>
              </div>
            </Link>
            <h1 className="top-greeting">Welcome back, {firstName}</h1>
          </div>

          <div className="top-actions">
            <Link to="/transactions" className="btn btn-primary btn-pill">
              <ReceiptIndianRupee size={15} />
              <span>Record Payment</span>
            </Link>
            <Link to="/autopays/new" className="btn btn-primary btn-pill">
              <PlusCircle size={15} />
              <span>New Mandate</span>
            </Link>
          </div>
        </header>

        {/* Active Page Content */}
        <main className="main-workspace">{children}</main>
      </div>

      {/* Bottom Floating Navigation Dock */}
      <div className="bottom-dock-wrap">
        <div className="bottom-dock">
          <nav className="dock-nav" aria-label="Primary navigation">
            {navItems.map((item) => {
              const Icon = item.icon;
              return (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.end}
                  className={({ isActive }) =>
                    `dock-link ${isActive ? "dock-link-active" : ""}`
                  }
                >
                  <Icon size={16} strokeWidth={2} />
                  <span>{item.label}</span>
                </NavLink>
              );
            })}
          </nav>

          <div className="dock-user-area">
            <div className="dock-user-chip">
              <div className="dock-avatar">{initials || "U"}</div>
              <div className="dock-user-meta">
                <div className="dock-user-name">{user?.fullName || "User"}</div>
                <div className="dock-user-email">{user?.email || ""}</div>
              </div>
            </div>

            <button
              type="button"
              className="dock-signout-btn"
              onClick={handleLogoutClick}
              disabled={loggingOut}
              title="Sign Out"
            >
              <LogOut size={15} />
              <span>{loggingOut ? "..." : "Sign Out"}</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
