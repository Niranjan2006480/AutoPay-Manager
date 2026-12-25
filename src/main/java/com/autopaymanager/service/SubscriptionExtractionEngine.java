package com.autopaymanager.service;

import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.entity.DetectionType;
import com.autopaymanager.service.GmailApiService.GmailMessageSummary;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * Deterministic rule-based + merchant-template subscription email extraction engine.
 * Never fabricates missing amounts, dates, or billing cycles; returns null when absent.
 */
@Service
public class SubscriptionExtractionEngine {

    public record ExtractedSubscription(
            String merchantName,
            BigDecimal amount,
            String currency,
            LocalDate paymentDate,
            BillingCycle billingCycle,
            LocalDate nextPaymentDate,
            LocalDate trialExpiryDate,
            BigDecimal previousAmount,
            String paymentIndicator,
            DetectionType detectionType,
            BigDecimal confidenceScore,
            String extractionStatus,
            String evidenceType,
            String matchedRule,
            String evidenceSnippet
    ) {
    }

    private record MerchantTemplate(String displayName, String domainOrKeyword, BillingCycle defaultCycle) {
    }

    private static final List<MerchantTemplate> MERCHANT_TEMPLATES = List.of(
            new MerchantTemplate("Netflix", "netflix", BillingCycle.MONTHLY),
            new MerchantTemplate("Spotify", "spotify", BillingCycle.MONTHLY),
            new MerchantTemplate("Amazon Prime", "amazon prime", BillingCycle.YEARLY),
            new MerchantTemplate("Prime Video", "primevideo", BillingCycle.MONTHLY),
            new MerchantTemplate("YouTube Premium", "youtube", BillingCycle.MONTHLY),
            new MerchantTemplate("Google One", "google one", BillingCycle.MONTHLY),
            new MerchantTemplate("Apple", "apple.com", BillingCycle.MONTHLY),
            new MerchantTemplate("iCloud+", "icloud", BillingCycle.MONTHLY),
            new MerchantTemplate("Disney+ Hotstar", "hotstar", BillingCycle.YEARLY),
            new MerchantTemplate("Adobe Creative Cloud", "adobe", BillingCycle.MONTHLY),
            new MerchantTemplate("Microsoft 365", "microsoft", BillingCycle.MONTHLY),
            new MerchantTemplate("Notion", "notion", BillingCycle.MONTHLY),
            new MerchantTemplate("ChatGPT / OpenAI", "openai", BillingCycle.MONTHLY),
            new MerchantTemplate("GitHub", "github", BillingCycle.MONTHLY),
            new MerchantTemplate("Figma", "figma", BillingCycle.MONTHLY),
            new MerchantTemplate("Slack", "slack", BillingCycle.MONTHLY),
            new MerchantTemplate("Dropbox", "dropbox", BillingCycle.MONTHLY),
            new MerchantTemplate("AWS", "amazonaws", BillingCycle.MONTHLY),
            new MerchantTemplate("JioFiber", "jiofiber", BillingCycle.MONTHLY),
            new MerchantTemplate("Airtel", "airtel", BillingCycle.MONTHLY),
            new MerchantTemplate("Swiggy One", "swiggy", BillingCycle.QUARTERLY),
            new MerchantTemplate("Zomato Gold", "zomato", BillingCycle.QUARTERLY),
            new MerchantTemplate("CultFit", "cult.fit", BillingCycle.MONTHLY),
            new MerchantTemplate("Canva", "canva", BillingCycle.MONTHLY),
            new MerchantTemplate("Zoom", "zoom.us", BillingCycle.MONTHLY),
            new MerchantTemplate("LinkedIn Premium", "linkedin", BillingCycle.MONTHLY),
            new MerchantTemplate("Medium", "medium.com", BillingCycle.MONTHLY)
    );

    private static final Pattern AMOUNT_PATTERN = Pattern.compile(
            "(?i)(?:₹|INR|Rs\\.?|USD|\\$|EUR|€|GBP|£)\\s*([0-9]{1,3}(?:,[0-9]{2,3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)");

    private static final Pattern CURRENCY_AMOUNT_AFTER_PATTERN = Pattern.compile(
            "(?i)([0-9]{1,3}(?:,[0-9]{2,3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)\\s*(INR|USD|EUR|GBP)");

    private static final Pattern DATE_ISO_PATTERN = Pattern.compile("(\\d{4}-\\d{2}-\\d{2})");
    private static final Pattern DATE_DMY_SLASH_PATTERN = Pattern.compile("(\\d{1,2}[/-]\\d{1,2}[/-]\\d{4})");
    private static final Pattern DATE_MONTH_NAME_PATTERN = Pattern.compile(
            "(?i)(\\d{1,2}\\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\s+\\d{4}"
                    + "|(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\s+\\d{1,2},?\\s+\\d{4})");

    private static final Pattern PRICE_CHANGE_PATTERN = Pattern.compile(
            "(?i)from\\s+(?:₹|INR|Rs\\.?|USD|\\$|EUR|€|GBP|£)?\\s*([0-9]+(?:\\.[0-9]{1,2})?)\\s+to\\s+(?:₹|INR|Rs\\.?|USD|\\$|EUR|€|GBP|£)?\\s*([0-9]+(?:\\.[0-9]{1,2})?)");

    private static final Pattern RELEVANT_KEYWORD_PATTERN = Pattern.compile(
            "(?i)(subscription|receipt|invoice|renewal|renew|autopay|auto-pay|recurring|membership|"
                    + "free trial|trial ends|trial expiring|price increase|price change|new price|"
                    + "payment confirmation|payment received|payment successful|payment failed|charged|debited|billing|"
                    + "cancelled|canceled|unsubscribed)");

    public Optional<ExtractedSubscription> extract(GmailMessageSummary message) {
        if (message == null) {
            return Optional.empty();
        }
        String subject = safe(message.subject());
        String from = safe(message.from());
        String body = safe(message.plainTextBody());
        String snippet = safe(message.snippet());
        String combined = (subject + "\n" + snippet + "\n" + body).trim();
        String lowerCombined = combined.toLowerCase(Locale.ROOT);
        String lowerHeader = (from + " " + subject).toLowerCase(Locale.ROOT);

        // Must match a relevant subscription/payment keyword
        if (!RELEVANT_KEYWORD_PATTERN.matcher(combined).find()) {
            return Optional.empty();
        }

        // 1. Merchant detection (template first, then sender fallback)
        MerchantTemplate template = findMerchantTemplate(lowerHeader, lowerCombined);
        String merchantName = template != null ? template.displayName() : extractMerchantFromSender(from);
        if (merchantName == null || merchantName.isBlank()) {
            return Optional.empty();
        }

        String evidenceType = template != null ? "MERCHANT_TEMPLATE" : "KEYWORD_REGEX";
        String matchedRule = template != null ? "template:" + template.displayName().toLowerCase(Locale.ROOT) : "generic-keyword";

        // 2. Detection type & payment indicator
        DetectionType detectionType = classifyType(lowerCombined);
        String paymentIndicator = classifyPaymentIndicator(detectionType, lowerCombined);

        // 3. Amount & currency extraction (never invent missing values)
        BigDecimal previousAmount = null;
        BigDecimal amount = null;
        String currency = null;

        if (detectionType == DetectionType.PRICE_CHANGE) {
            Matcher pc = PRICE_CHANGE_PATTERN.matcher(combined);
            if (pc.find()) {
                previousAmount = parseDecimal(pc.group(1));
                amount = parseDecimal(pc.group(2));
                currency = detectCurrency(pc.group(0));
                matchedRule += "+price_change_from_to";
            }
        }
        if (amount == null) {
            Matcher am = AMOUNT_PATTERN.matcher(combined);
            if (am.find()) {
                amount = parseDecimal(am.group(1));
                currency = detectCurrency(am.group(0));
            } else {
                Matcher after = CURRENCY_AMOUNT_AFTER_PATTERN.matcher(combined);
                if (after.find()) {
                    amount = parseDecimal(after.group(1));
                    currency = after.group(2).toUpperCase(Locale.ROOT);
                }
            }
        }

        // 4. Billing cycle (explicit text first; only use template hint when receipt/renewal clearly matches)
        BillingCycle cycle = detectBillingCycle(lowerCombined);
        if (cycle == null && template != null
                && (detectionType == DetectionType.SUBSCRIPTION_RECEIPT
                || detectionType == DetectionType.RENEWAL_REMINDER
                || detectionType == DetectionType.PAYMENT_CONFIRMATION)) {
            cycle = template.defaultCycle();
        }

        // 5. Dates extraction (only when explicitly found in message)
        LocalDate receivedDate = message.receivedDate();
        LocalDate paymentDate = null;
        LocalDate nextPaymentDate = null;
        LocalDate trialExpiryDate = null;

        LocalDate contextDate = extractContextualDate(combined, "(?i)(next billing|renews on|renewal date|due on|charged on|billing date)");
        LocalDate trialDate = extractContextualDate(combined, "(?i)(trial ends|trial expires|free trial until|ends on|expires on)");
        if (detectionType == DetectionType.FREE_TRIAL && trialDate != null) {
            trialExpiryDate = trialDate;
        }
        if (detectionType == DetectionType.RENEWAL_REMINDER && contextDate != null) {
            nextPaymentDate = contextDate;
        } else if ((detectionType == DetectionType.SUBSCRIPTION_RECEIPT || detectionType == DetectionType.PAYMENT_CONFIRMATION)
                && receivedDate != null) {
            paymentDate = receivedDate;
            if (contextDate != null && !contextDate.isBefore(receivedDate)) {
                nextPaymentDate = contextDate;
            }
        }

        // 6. Confidence score calculation
        double score = 0.25;
        if (template != null) score += 0.25;
        if (amount != null) score += 0.25;
        if (cycle != null) score += 0.10;
        if (nextPaymentDate != null || trialExpiryDate != null || paymentDate != null) score += 0.10;
        if (detectionType == DetectionType.SUBSCRIPTION_RECEIPT || detectionType == DetectionType.RENEWAL_REMINDER
                || detectionType == DetectionType.FREE_TRIAL || detectionType == DetectionType.PRICE_CHANGE) {
            score += 0.05;
        }
        BigDecimal confidence = BigDecimal.valueOf(Math.min(0.99, score)).setScale(2, RoundingMode.HALF_UP);

        String extractionStatus;
        if (amount != null && cycle != null) {
            extractionStatus = "EXTRACTED";
        } else if (amount != null || nextPaymentDate != null || trialExpiryDate != null
                || detectionType == DetectionType.CANCELLATION) {
            extractionStatus = "PARTIAL";
        } else {
            extractionStatus = "LOW_CONFIDENCE";
        }

        // Filter out ultra-noisy generic messages with no merchant template and no amount
        if (template == null && amount == null && detectionType != DetectionType.CANCELLATION
                && detectionType != DetectionType.FREE_TRIAL) {
            return Optional.empty();
        }

        String evidenceSnippet = snippet.isBlank() ? body : snippet;
        if (evidenceSnippet.length() > 400) {
            evidenceSnippet = evidenceSnippet.substring(0, 400) + "...";
        }

        return Optional.of(new ExtractedSubscription(
                merchantName,
                amount,
                currency,
                paymentDate,
                cycle,
                nextPaymentDate,
                trialExpiryDate,
                previousAmount,
                paymentIndicator,
                detectionType,
                confidence,
                extractionStatus,
                evidenceType,
                matchedRule,
                evidenceSnippet
        ));
    }

    private MerchantTemplate findMerchantTemplate(String lowerHeader, String lowerCombined) {
        for (MerchantTemplate t : MERCHANT_TEMPLATES) {
            if (lowerHeader.contains(t.domainOrKeyword())) {
                return t;
            }
        }
        for (MerchantTemplate t : MERCHANT_TEMPLATES) {
            if (lowerCombined.contains(t.domainOrKeyword())) {
                return t;
            }
        }
        return null;
    }

    private String extractMerchantFromSender(String from) {
        if (from == null || from.isBlank()) {
            return null;
        }
        // Prefer display name before '<email@domain>'
        int angleIdx = from.indexOf('<');
        if (angleIdx > 0) {
            String display = from.substring(0, angleIdx).replace("\"", "").trim();
            display = display.replaceAll("(?i)\\b(billing|receipts?|no-?reply|support|payments?|notifications?|team)\\b", "").trim();
            if (!display.isBlank() && display.length() <= 60) {
                return display;
            }
        }
        // Fallback to domain name
        int atIdx = from.indexOf('@');
        if (atIdx >= 0) {
            String domain = from.substring(atIdx + 1).replace(">", "").trim().toLowerCase(Locale.ROOT);
            String[] parts = domain.split("\\.");
            if (parts.length >= 2) {
                String root = parts[parts.length - 2];
                if (!root.isBlank() && !"gmail".equals(root) && !"yahoo".equals(root) && !"outlook".equals(root)) {
                    return Character.toUpperCase(root.charAt(0)) + root.substring(1);
                }
            }
        }
        return null;
    }

    private DetectionType classifyType(String lower) {
        if (lower.contains("price increase") || lower.contains("price change") || lower.contains("new price")
                || lower.contains("increasing the price")) {
            return DetectionType.PRICE_CHANGE;
        }
        if (lower.contains("free trial") || lower.contains("trial ends") || lower.contains("trial expires")) {
            return DetectionType.FREE_TRIAL;
        }
        if (lower.contains("has been cancelled") || lower.contains("has been canceled")
                || lower.contains("subscription cancelled") || lower.contains("subscription canceled")
                || lower.contains("membership cancelled") || lower.contains("membership canceled")) {
            return DetectionType.CANCELLATION;
        }
        if (lower.contains("payment failed") || lower.contains("unable to process") || lower.contains("declined")) {
            return DetectionType.PAYMENT_FAILED;
        }
        if (lower.contains("will renew") || lower.contains("renewal reminder") || lower.contains("upcoming payment")
                || lower.contains("auto-renew") || lower.contains("renewing on")) {
            return DetectionType.RENEWAL_REMINDER;
        }
        if (lower.contains("payment confirmation") || lower.contains("payment received")
                || lower.contains("payment successful") || lower.contains("thank you for your payment")) {
            return DetectionType.PAYMENT_CONFIRMATION;
        }
        return DetectionType.SUBSCRIPTION_RECEIPT;
    }

    private String classifyPaymentIndicator(DetectionType type, String lower) {
        return switch (type) {
            case PAYMENT_FAILED -> "FAILED";
            case CANCELLATION -> "CANCELLED";
            case FREE_TRIAL -> "TRIAL";
            case PRICE_CHANGE -> "PRICE_CHANGE";
            case PAYMENT_CONFIRMATION, SUBSCRIPTION_RECEIPT ->
                    (lower.contains("paid") || lower.contains("received") || lower.contains("charged")
                            || lower.contains("debited") || lower.contains("successful"))
                            ? "SUCCESSFUL" : "INFO";
            default -> "UPCOMING";
        };
    }

    private BillingCycle detectBillingCycle(String lower) {
        if (lower.contains("annual") || lower.contains("yearly") || lower.contains("/year") || lower.contains("per year")) {
            return BillingCycle.YEARLY;
        }
        if (lower.contains("half-yearly") || lower.contains("semi-annual") || lower.contains("every 6 months")) {
            return BillingCycle.HALF_YEARLY;
        }
        if (lower.contains("quarterly") || lower.contains("every 3 months")) {
            return BillingCycle.QUARTERLY;
        }
        if (lower.contains("weekly") || lower.contains("/week") || lower.contains("per week")) {
            return BillingCycle.WEEKLY;
        }
        if (lower.contains("monthly") || lower.contains("/month") || lower.contains("per month")) {
            return BillingCycle.MONTHLY;
        }
        return null;
    }

    private String detectCurrency(String raw) {
        if (raw == null) return null;
        String upper = raw.toUpperCase(Locale.ROOT);
        if (raw.contains("₹") || upper.contains("INR") || upper.contains("RS")) return "INR";
        if (raw.contains("$") || upper.contains("USD")) return "USD";
        if (raw.contains("€") || upper.contains("EUR")) return "EUR";
        if (raw.contains("£") || upper.contains("GBP")) return "GBP";
        return null;
    }

    private BigDecimal parseDecimal(String raw) {
        if (raw == null) return null;
        try {
            BigDecimal val = new BigDecimal(raw.replace(",", "").trim());
            return val.compareTo(BigDecimal.ZERO) > 0 ? val.setScale(2, RoundingMode.HALF_UP) : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private LocalDate extractContextualDate(String text, String anchorRegex) {
        Matcher anchor = Pattern.compile(anchorRegex).matcher(text);
        if (!anchor.find()) {
            return null;
        }
        int start = anchor.start();
        int end = Math.min(text.length(), anchor.end() + 60);
        String window = text.substring(start, end);
        return parseFirstDate(window);
    }

    private LocalDate parseFirstDate(String text) {
        Matcher iso = DATE_ISO_PATTERN.matcher(text);
        if (iso.find()) {
            try {
                return LocalDate.parse(iso.group(1));
            } catch (DateTimeParseException ignored) {
            }
        }
        Matcher named = DATE_MONTH_NAME_PATTERN.matcher(text);
        if (named.find()) {
            String raw = named.group(1).replace(",", "").replaceAll("\\s+", " ").trim();
            for (String fmt : List.of("d MMM yyyy", "d MMMM yyyy", "MMM d yyyy", "MMMM d yyyy")) {
                try {
                    return LocalDate.parse(raw, DateTimeFormatter.ofPattern(fmt, Locale.ENGLISH));
                } catch (DateTimeParseException ignored) {
                }
            }
        }
        Matcher dmy = DATE_DMY_SLASH_PATTERN.matcher(text);
        if (dmy.find()) {
            String raw = dmy.group(1).replace('-', '/');
            for (String fmt : List.of("d/M/yyyy", "M/d/yyyy")) {
                try {
                    return LocalDate.parse(raw, DateTimeFormatter.ofPattern(fmt, Locale.ENGLISH));
                } catch (DateTimeParseException ignored) {
                }
            }
        }
        return null;
    }

    private String safe(String s) {
        return s != null ? s : "";
    }
}
