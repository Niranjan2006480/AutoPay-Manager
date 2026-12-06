import React from "react";
import { CreditCard, Landmark, Smartphone, Wallet } from "lucide-react";

export default function PaymentMethodBadge({ method }) {
  const lower = (method || "").toLowerCase();

  let Icon = Wallet;
  let pillClass = "method-pill method-other";

  if (lower.includes("upi")) {
    Icon = Smartphone;
    pillClass = "method-pill method-upi";
  } else if (lower.includes("credit")) {
    Icon = CreditCard;
    pillClass = "method-pill method-credit";
  } else if (lower.includes("debit")) {
    Icon = CreditCard;
    pillClass = "method-pill method-debit";
  } else if (lower.includes("bank")) {
    Icon = Landmark;
    pillClass = "method-pill method-bank";
  }

  return (
    <span className={pillClass}>
      <Icon size={13} strokeWidth={2} />
      <span>{method || "Other"}</span>
    </span>
  );
}
