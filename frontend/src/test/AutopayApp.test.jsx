import React from "react";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";

vi.mock("../api/apiClient", () => {
  const mockApi = {
    getCsrf: vi.fn(),
    register: vi.fn(),
    login: vi.fn(),
    logout: vi.fn(),
    getCurrentUser: vi.fn(),
    updateProfile: vi.fn(),
    getDashboardSummary: vi.fn(),
    getAutopays: vi.fn(),
    getAutopayById: vi.fn(),
    createAutopay: vi.fn(),
    updateAutopay: vi.fn(),
    pauseAutopay: vi.fn(),
    resumeAutopay: vi.fn(),
    cancelAutopay: vi.fn(),
    getAllTransactions: vi.fn(),
    getTransactionsByAutopay: vi.fn(),
    createTransaction: vi.fn(),
    getReminders: vi.fn(),
    getRemindersByAutopay: vi.fn(),
    markReminderSent: vi.fn(),
    cancelReminder: vi.fn(),
  };
  return {
    api: mockApi,
    clearCsrfToken: vi.fn(),
    setCsrfToken: vi.fn(),
    fetchCsrfToken: mockApi.getCsrf,
  };
});

import App from "../App";
import { api } from "../api/apiClient";

const SAMPLE_USER = {
  id: 10,
  fullName: "Ananya Sharma",
  email: "ananya@example.com",
  createdAt: "2026-11-01T10:00:00",
};

const SAMPLE_AUTOPAYS = [
  {
    id: 1,
    merchantName: "Netflix India",
    amount: 649.0,
    billingCycle: "MONTHLY",
    nextPaymentDate: "2026-12-20",
    lastPaymentDate: "2026-11-20",
    paymentMethod: "UPI",
    status: "ACTIVE",
    createdAt: "2026-11-01T10:15:00",
    userId: 10,
  },
  {
    id: 2,
    merchantName: "CultFit Pass",
    amount: 3000.0,
    billingCycle: "QUARTERLY",
    nextPaymentDate: "2026-12-28",
    lastPaymentDate: null,
    paymentMethod: "Credit Card",
    status: "PAUSED",
    createdAt: "2026-11-02T10:15:00",
    userId: 10,
  },
];

const SAMPLE_REMINDERS = [
  {
    id: 101,
    autopayId: 1,
    merchantName: "Netflix India",
    amount: 649.0,
    reminderDate: "2026-12-13",
    daysBefore: 7,
    reminderStatus: "PENDING",
    createdAt: "2026-12-01T09:00:00",
  },
  {
    id: 102,
    autopayId: 1,
    merchantName: "Netflix India",
    amount: 649.0,
    reminderDate: "2026-12-05",
    daysBefore: 1,
    reminderStatus: "SENT",
    createdAt: "2026-12-01T09:00:00",
  },
];

const SAMPLE_TRANSACTIONS = [
  {
    id: 501,
    autopayId: 1,
    merchantName: "Netflix India",
    amount: 649.0,
    transactionDate: "2026-11-20",
    transactionStatus: "SUCCESSFUL",
    transactionReference: "TXN-20261120-8811",
  },
];

const SAMPLE_SUMMARY = {
  activeAutopaysCount: 1,
  totalAutopaysCount: 2,
  monthlyRecurringTotal: 649.0,
  upcomingPaymentsCount: 1,
  pendingRemindersCount: 1,
  upcomingPayments: [SAMPLE_AUTOPAYS[0]],
  recentReminders: [SAMPLE_REMINDERS[0]],
};

function renderAtRoute(route = "/") {
  return render(
    <MemoryRouter initialEntries={[route]}>
      <App />
    </MemoryRouter>
  );
}

describe("Autopay Manager React UI Flows", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    api.getCsrf.mockResolvedValue("csrf-123");
    api.getDashboardSummary.mockResolvedValue(SAMPLE_SUMMARY);
    api.getAutopays.mockResolvedValue(SAMPLE_AUTOPAYS);
    api.getAllTransactions.mockResolvedValue(SAMPLE_TRANSACTIONS);
    api.getTransactionsByAutopay.mockResolvedValue(SAMPLE_TRANSACTIONS);
    api.getReminders.mockResolvedValue(SAMPLE_REMINDERS);
  });

  it("shows public Home page for guests at /, navigates to Login with animated journey, and displays ₹ KPIs on Dashboard after sign in", async () => {
    api.getCurrentUser.mockRejectedValueOnce(new Error("Unauthorized"));
    api.login.mockResolvedValueOnce({
      message: "Login successful",
      user: SAMPLE_USER,
      csrfToken: "csrf-rotated",
    });

    const user = userEvent.setup();
    renderAtRoute("/");

    // Public Home page renders for guests
    expect(
      await screen.findByRole("heading", {
        name: /Every recurring payment, calmly under your control/i,
      })
    ).toBeInTheDocument();
    expect(screen.queryByText(/₹1,499\.00/)).not.toBeInTheDocument();

    // Navigate from Home page to Login page
    const signInLinks = screen.getAllByRole("link", { name: /^Sign In$/i });
    await user.click(signInLinks[0]);

    expect(await screen.findByRole("heading", { name: "Sign In" })).toBeInTheDocument();
    expect(screen.queryByText(/SAMPLE MANDATE FLOW/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/₹1,499\.00/)).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Create Mandate/i })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Manage Mandates/i })).toBeInTheDocument();

    await user.type(screen.getByLabelText("Email Address"), "ananya@example.com");
    await user.type(screen.getByLabelText("Password"), "Pass@123");
    await user.click(screen.getByRole("button", { name: /Sign In to Dashboard/i }));

    await waitFor(() => expect(api.login).toHaveBeenCalledTimes(1));
    expect(screen.getAllByAltText("Autopay Manager").length).toBeGreaterThan(0);
    expect(
      await screen.findByRole("heading", { name: /Welcome back, Ananya/i })
    ).toBeInTheDocument();
    expect(screen.getAllByText(/₹649\.00/).length).toBeGreaterThan(0);
  });

  it("supports Register form validation and account creation", async () => {
    api.getCurrentUser.mockRejectedValueOnce(new Error("Unauthorized"));
    api.register.mockResolvedValueOnce({
      message: "Registration successful",
      user: SAMPLE_USER,
      csrfToken: "csrf-reg",
    });

    const user = userEvent.setup();
    renderAtRoute("/register");

    expect(await screen.findByRole("heading", { name: "Create Account" })).toBeInTheDocument();

    await user.type(screen.getByLabelText("Full Name"), "Ananya Sharma");
    await user.type(screen.getByLabelText("Email Address"), "ananya@example.com");
    await user.type(screen.getByLabelText("Password"), "StrongPass@1");
    await user.type(screen.getByLabelText("Confirm Password"), "Mismatch@2");
    await user.click(screen.getByRole("button", { name: /Create Account/i }));

    expect(await screen.findByText("Passwords do not match")).toBeInTheDocument();
    expect(api.register).not.toHaveBeenCalled();

    const confirmInput = screen.getByLabelText("Confirm Password");
    await user.clear(confirmInput);
    await user.type(confirmInput, "StrongPass@1");
    await user.click(screen.getByRole("button", { name: /Create Account/i }));

    await waitFor(() =>
      expect(api.register).toHaveBeenCalledWith({
        fullName: "Ananya Sharma",
        email: "ananya@example.com",
        password: "StrongPass@1",
      })
    );
  });

  it("handles Autopay Pause, Resume, Edit, and Cancel actions cleanly", async () => {
    api.getCurrentUser.mockResolvedValue(SAMPLE_USER);
    api.pauseAutopay.mockResolvedValue({ ...SAMPLE_AUTOPAYS[0], status: "PAUSED" });
    api.resumeAutopay.mockResolvedValue({ ...SAMPLE_AUTOPAYS[1], status: "ACTIVE" });
    api.updateAutopay.mockResolvedValue({ ...SAMPLE_AUTOPAYS[0], merchantName: "Netflix 4K" });
    api.cancelAutopay.mockResolvedValue({ ...SAMPLE_AUTOPAYS[0], status: "CANCELLED" });

    const user = userEvent.setup();
    renderAtRoute("/autopays");

    expect(await screen.findByRole("heading", { name: "My Autopays" })).toBeInTheDocument();
    expect(screen.getByText("Netflix India")).toBeInTheDocument();
    expect(screen.getByText("CultFit Pass")).toBeInTheDocument();

    // Pause active Netflix mandate
    await user.click(screen.getByRole("button", { name: /^Pause$/i }));
    await waitFor(() => expect(api.pauseAutopay).toHaveBeenCalledWith(1));

    // Resume paused CultFit mandate
    await user.click(screen.getByRole("button", { name: /^Resume$/i }));
    await waitFor(() => expect(api.resumeAutopay).toHaveBeenCalledWith(2));

    // Edit first mandate
    const editButtons = screen.getAllByRole("button", { name: /^Edit$/i });
    await user.click(editButtons[0]);
    const dialog = await screen.findByRole("dialog");
    const merchantInput = within(dialog).getByDisplayValue("Netflix India");
    await user.clear(merchantInput);
    await user.type(merchantInput, "Netflix 4K");
    await user.click(within(dialog).getByRole("button", { name: /Save Changes/i }));
    await waitFor(() =>
      expect(api.updateAutopay).toHaveBeenCalledWith(
        1,
        expect.objectContaining({ merchantName: "Netflix 4K" })
      )
    );

    // Permanent cancel confirmation modal
    const cancelButtons = screen.getAllByRole("button", { name: /^Cancel$/i });
    await user.click(cancelButtons[0]);
    const confirmModal = await screen.findByRole("dialog");
    await user.click(within(confirmModal).getByRole("button", { name: /Yes, Cancel Permanently/i }));
    await waitFor(() => expect(api.cancelAutopay).toHaveBeenCalledWith(1));
  });

  it("renders Add Autopay live ₹ preview and submits createAutopay", async () => {
    api.getCurrentUser.mockResolvedValue(SAMPLE_USER);
    api.createAutopay.mockResolvedValue({ id: 99, status: "ACTIVE" });

    const user = userEvent.setup();
    renderAtRoute("/autopays/new");

    expect(await screen.findByRole("heading", { name: "Create New Autopay Mandate" })).toBeInTheDocument();

    await user.type(screen.getByLabelText(/Merchant \/ Provider Name/i), "JioFiber");
    await user.type(screen.getByLabelText(/Recurring Amount/i), "1200");
    await user.selectOptions(screen.getByLabelText("Billing Cycle"), "QUARTERLY");

    // Monthly equivalent preview should compute ₹400.00 / mo live!
    expect(await screen.findByText(/₹400\.00 \/ mo/)).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: /Save Autopay Mandate/i }));
    await waitFor(() =>
      expect(api.createAutopay).toHaveBeenCalledWith(
        expect.objectContaining({
          merchantName: "JioFiber",
          amount: 1200,
          billingCycle: "QUARTERLY",
          paymentMethod: "UPI",
        })
      )
    );
  });

  it("records a new ₹ payment transaction on Transactions page", async () => {
    api.getCurrentUser.mockResolvedValue(SAMPLE_USER);
    api.createTransaction.mockResolvedValue({
      id: 502,
      autopayId: 1,
      merchantName: "Netflix India",
      amount: 649.0,
      transactionDate: "2026-12-06",
      transactionStatus: "SUCCESSFUL",
      transactionReference: "TXN-TEST-502",
    });

    const user = userEvent.setup();
    renderAtRoute("/transactions");

    expect(await screen.findByRole("heading", { name: "Payment Transaction Ledger" })).toBeInTheDocument();
    expect(screen.getByText("TXN-20261120-8811")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: /Record Payment/i }));
    const dialog = await screen.findByRole("dialog");
    expect(within(dialog).getByText("nextPaymentDate")).toBeInTheDocument();
    expect(within(dialog).getByText(/stays unchanged/i)).toBeInTheDocument();

    const refInput = within(dialog).getByLabelText("Transaction Reference");
    await user.clear(refInput);
    await user.type(refInput, "TXN-TEST-502");
    await user.click(within(dialog).getByRole("button", { name: /Confirm & Record Payment/i }));

    await waitFor(() =>
      expect(api.createTransaction).toHaveBeenCalledWith(
        expect.objectContaining({
          autopayId: 1,
          amount: 649,
          transactionStatus: "SUCCESSFUL",
          transactionReference: "TXN-TEST-502",
        })
      )
    );
  });

  it("handles Reminder actions, Profile update, and Sign Out", async () => {
    api.getCurrentUser.mockResolvedValue(SAMPLE_USER);
    api.markReminderSent.mockResolvedValue({ ...SAMPLE_REMINDERS[0], reminderStatus: "SENT" });
    api.cancelReminder.mockResolvedValue({ ...SAMPLE_REMINDERS[0], reminderStatus: "CANCELLED" });
    api.updateProfile.mockResolvedValue({ ...SAMPLE_USER, fullName: "Ananya R Sharma" });
    api.logout.mockResolvedValue({ message: "Logged out successfully" });

    const user = userEvent.setup();
    renderAtRoute("/reminders");

    expect(await screen.findByRole("heading", { name: "Payment Reminders" })).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: /Mark Sent/i }));
    await waitFor(() => expect(api.markReminderSent).toHaveBeenCalledWith(101));

    // Open notification bell popover to verify live pending reminder preview
    await user.click(screen.getByRole("button", { name: /Notifications \(1 pending reminders\)/i }));
    expect(await screen.findByRole("menu", { name: /Pending reminders/i })).toBeInTheDocument();

    // Navigate via circular profile avatar dropdown to Profile
    await user.click(screen.getByRole("button", { name: /Open profile menu/i }));
    await user.click(await screen.findByRole("menuitem", { name: /^Profile$/i }));
    expect(await screen.findByRole("heading", { name: "Account Profile" })).toBeInTheDocument();

    const nameInput = screen.getByLabelText("Full Name");
    await user.clear(nameInput);
    await user.type(nameInput, "Ananya R Sharma");
    await user.click(screen.getByRole("button", { name: /Update Full Name/i }));
    await waitFor(() =>
      expect(api.updateProfile).toHaveBeenCalledWith({ fullName: "Ananya R Sharma" })
    );

    // Sign out via profile avatar dropdown redirects cleanly back to Login
    await user.click(screen.getByRole("button", { name: /Open profile menu/i }));
    await user.click(await screen.findByRole("menuitem", { name: /Sign Out/i }));
    await waitFor(() => expect(api.logout).toHaveBeenCalledTimes(1));
    expect(await screen.findByRole("heading", { name: "Sign In" })).toBeInTheDocument();
  });

  it("renders professional empty states with zero sample data when backend has no records", async () => {
    api.getCurrentUser.mockResolvedValue(SAMPLE_USER);
    api.getDashboardSummary.mockResolvedValue({
      activeAutopaysCount: 0,
      totalAutopaysCount: 0,
      monthlyRecurringTotal: 0,
      upcomingPaymentsCount: 0,
      pendingRemindersCount: 0,
      upcomingPayments: [],
      recentReminders: [],
    });
    api.getAutopays.mockResolvedValue([]);
    api.getAllTransactions.mockResolvedValue([]);
    api.getReminders.mockResolvedValue([]);

    renderAtRoute("/");

    expect(
      await screen.findByRole("heading", { name: /Add your first recurring autopay mandate/i })
    ).toBeInTheDocument();
    expect(screen.getByText("No active mandates to chart")).toBeInTheDocument();
    expect(screen.getByText("No payment history recorded")).toBeInTheDocument();
    expect(screen.getByText("No upcoming active payments")).toBeInTheDocument();
    expect(screen.getByText("No scheduled reminders")).toBeInTheDocument();
    expect(screen.queryByText("Netflix India")).not.toBeInTheDocument();
  });

  it("supports Dashboard chart view toggle, Login password toggle, and Reminder cancel confirmation", async () => {
    api.getCurrentUser.mockRejectedValueOnce(new Error("Unauthorized"));
    const user = userEvent.setup();
    renderAtRoute("/login");

    expect(await screen.findByRole("heading", { name: "Sign In" })).toBeInTheDocument();
    const pwdInput = screen.getByLabelText("Password");
    expect(pwdInput).toHaveAttribute("type", "password");
    await user.click(screen.getByRole("button", { name: "Show password" }));
    expect(pwdInput).toHaveAttribute("type", "text");

    // Now test authenticated dashboard chart toggle and reminder cancel modal
    api.getCurrentUser.mockResolvedValue(SAMPLE_USER);
    api.cancelReminder.mockResolvedValue({ ...SAMPLE_REMINDERS[0], reminderStatus: "CANCELLED" });

    renderAtRoute("/");
    expect(await screen.findByText("Recurring Spend Allocation")).toBeInTheDocument();
    const cycleTab = screen.getByRole("tab", { name: "Cycle" });
    await user.click(cycleTab);
    expect(cycleTab).toHaveAttribute("aria-selected", "true");

    await user.click(screen.getByRole("link", { name: /^Reminders$/i }));
    expect(await screen.findByRole("heading", { name: "Payment Reminders" })).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: /^Cancel$/i }));
    const confirmModal = await screen.findByRole("dialog");
    await user.click(within(confirmModal).getByRole("button", { name: /Yes, Cancel Reminder/i }));
    await waitFor(() => expect(api.cancelReminder).toHaveBeenCalledWith(101));
  });
});
