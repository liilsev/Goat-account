"use strict";

/**
 * Escapes untrusted strings before interpolating into HTML email templates.
 * Prevents HTML/script injection inside email clients.
 */
function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

/**
 * Ensures generated Firebase action links are strictly HTTPS URLs.
 */
function assertSafeHttpsUrl(rawUrl) {
  let parsed;
  try {
    parsed = new URL(String(rawUrl));
  } catch {
    throw new Error("Generated action link is not a valid URL.");
  }
  if (parsed.protocol !== "https:") {
    throw new Error("Generated action link must use HTTPS.");
  }
  return parsed.toString();
}

function buildBrandedLayout({
  preheader,
  badgeText,
  heading,
  greeting,
  bodyHtml,
  buttonLabel,
  buttonUrl,
  buttonAccentHex,
  securityNote,
  recipientEmail,
}) {
  const safePreheader = escapeHtml(preheader);
  const safeBadge = escapeHtml(badgeText);
  const safeHeading = escapeHtml(heading);
  const safeGreeting = escapeHtml(greeting);
  const safeButtonLabel = escapeHtml(buttonLabel);
  const safeButtonUrl = escapeHtml(assertSafeHttpsUrl(buttonUrl));
  const safeSecurityNote = escapeHtml(securityNote);
  const safeRecipient = escapeHtml(recipientEmail);
  const year = new Date().getFullYear();

  return `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <meta name="color-scheme" content="dark light" />
  <meta name="supported-color-schemes" content="dark light" />
  <title>${safeHeading} — Goat Account</title>
</head>
<body style="margin:0;padding:0;background-color:#0B1220;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;-webkit-font-smoothing:antialiased;">
  <div style="display:none;max-height:0;overflow:hidden;opacity:0;color:transparent;">
    ${safePreheader}
  </div>
  <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0" style="background-color:#0B1220;padding:32px 16px;">
    <tr>
      <td align="center">
        <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0" style="max-width:520px;background-color:#111C30;border:1px solid rgba(255,255,255,0.16);border-radius:22px;overflow:hidden;">
          <!-- Header -->
          <tr>
            <td style="padding:28px 32px 20px 32px;background:linear-gradient(135deg,#0D2A2E 0%,#111C30 55%,#1A2342 100%);border-bottom:1px solid rgba(255,255,255,0.10);">
              <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0">
                <tr>
                  <td align="left" style="vertical-align:middle;">
                    <span style="display:inline-block;padding:7px 12px;border-radius:10px;background-color:${buttonAccentHex};color:#06231B;font-size:13px;font-weight:800;letter-spacing:0.6px;">
                      G
                    </span>
                    <span style="display:inline-block;margin-left:10px;color:#FFFFFF;font-size:19px;font-weight:700;letter-spacing:-0.2px;vertical-align:middle;">
                      Goat Account
                    </span>
                  </td>
                  <td align="right" style="vertical-align:middle;">
                    <span style="display:inline-block;padding:4px 10px;border-radius:999px;background-color:rgba(255,255,255,0.10);border:1px solid rgba(255,255,255,0.18);color:#D0DEF0;font-size:11px;font-weight:600;letter-spacing:0.4px;text-transform:uppercase;">
                      ${safeBadge}
                    </span>
                  </td>
                </tr>
              </table>
            </td>
          </tr>

          <!-- Content -->
          <tr>
            <td style="padding:30px 32px 24px 32px;">
              <h1 style="margin:0 0 14px 0;font-size:24px;line-height:1.25;font-weight:700;color:#FFFFFF;letter-spacing:-0.3px;">
                ${safeHeading}
              </h1>
              <p style="margin:0 0 14px 0;font-size:15px;line-height:1.55;color:#D0DEF0;">
                ${safeGreeting}
              </p>
              <p style="margin:0 0 26px 0;font-size:15px;line-height:1.6;color:#C2D4EC;">
                ${bodyHtml}
              </p>

              <!-- Primary Action Button -->
              <table role="presentation" cellspacing="0" cellpadding="0" border="0" style="margin:0 0 26px 0;">
                <tr>
                  <td align="center" bgcolor="${buttonAccentHex}" style="border-radius:14px;">
                    <a href="${safeButtonUrl}" target="_blank" rel="noopener noreferrer"
                      style="display:inline-block;padding:15px 30px;font-size:15px;font-weight:700;color:#062119;text-decoration:none;border-radius:14px;letter-spacing:0.1px;">
                      ${safeButtonLabel}
                    </a>
                  </td>
                </tr>
              </table>

              <!-- Security note box -->
              <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0" style="background-color:rgba(255,255,255,0.06);border:1px solid rgba(255,255,255,0.12);border-radius:14px;">
                <tr>
                  <td style="padding:14px 16px;font-size:13px;line-height:1.5;color:#9EB3CF;">
                    ${safeSecurityNote}
                  </td>
                </tr>
              </table>

              <!-- Fallback link -->
              <p style="margin:22px 0 6px 0;font-size:12px;line-height:1.5;color:#8298B8;">
                Button not working? Copy and paste this link into your browser:
              </p>
              <p style="margin:0;font-size:12px;line-height:1.45;word-break:break-all;">
                <a href="${safeButtonUrl}" target="_blank" rel="noopener noreferrer" style="color:#5EEAD4;text-decoration:underline;">
                  ${safeButtonUrl}
                </a>
              </p>
            </td>
          </tr>

          <!-- Footer -->
          <tr>
            <td style="padding:18px 32px 24px 32px;border-top:1px solid rgba(255,255,255,0.08);background-color:rgba(0,0,0,0.18);">
              <p style="margin:0 0 6px 0;font-size:12px;line-height:1.5;color:#8298B8;">
                This security email was sent to <strong style="color:#C2D4EC;">${safeRecipient}</strong> by Goat Account.
              </p>
              <p style="margin:0;font-size:11px;color:#64748B;">
                &copy; ${year} Goat Account. Never share this email or link with anyone.
              </p>
            </td>
          </tr>
        </table>
      </td>
    </tr>
  </table>
</body>
</html>`;
}

function buildVerificationEmail({ displayName, email, actionUrl }) {
  const safeName = escapeHtml(displayName?.trim() || "there");
  const safeUrl = assertSafeHttpsUrl(actionUrl);

  const subject = "Verify your email for Goat Account";
  const html = buildBrandedLayout({
    preheader: "Confirm your email address to activate your Goat Account.",
    badgeText: "Verify Email",
    heading: "Confirm your email address",
    greeting: `Hi ${displayName?.trim() || "there"},`,
    bodyHtml:
      `Welcome to <strong style="color:#FFFFFF;">Goat Account</strong>. ` +
      `Tap the button below to verify your email address and unlock your permanent numeric Goat ID and connected apps.`,
    buttonLabel: "Verify Email Address",
    buttonUrl: safeUrl,
    buttonAccentHex: "#2EE6B6",
    securityNote:
      "If you didn't create a Goat Account, you can safely ignore this email—no account will be activated without verification.",
    recipientEmail: email,
  });

  const text = [
    `Hi ${displayName?.trim() || "there"},`,
    "",
    "Welcome to Goat Account!",
    "Verify your email address by opening this link:",
    safeUrl,
    "",
    "If you didn't create a Goat Account, you can safely ignore this email.",
    "",
    "— Goat Account Team",
  ].join("\n");

  // Retain safeName usage check cleanly
  void safeName;
  return { subject, html, text };
}

function buildPasswordResetEmail({ displayName, email, actionUrl }) {
  const safeUrl = assertSafeHttpsUrl(actionUrl);

  const subject = "Reset your Goat Account password";
  const html = buildBrandedLayout({
    preheader: "Use this button to securely reset your Goat Account password.",
    badgeText: "Password Reset",
    heading: "Reset your password",
    greeting: `Hi ${displayName?.trim() || "there"},`,
    bodyHtml:
      `We received a request to reset the password for your <strong style="color:#FFFFFF;">Goat Account</strong>. ` +
      `Tap the button below to choose a new password. This link expires shortly for your security.`,
    buttonLabel: "Reset Password",
    buttonUrl: safeUrl,
    buttonAccentHex: "#FBBF24",
    securityNote:
      "Didn't request a password reset? Ignore this email—your Goat Account password will stay unchanged and nobody has access to your account.",
    recipientEmail: email,
  });

  const text = [
    `Hi ${displayName?.trim() || "there"},`,
    "",
    "We received a request to reset your Goat Account password.",
    "Reset your password by opening this link:",
    safeUrl,
    "",
    "If you didn't request this, you can safely ignore this email.",
    "",
    "— Goat Account Team",
  ].join("\n");

  return { subject, html, text };
}

module.exports = {
  buildVerificationEmail,
  buildPasswordResetEmail,
  escapeHtml,
  assertSafeHttpsUrl,
};
