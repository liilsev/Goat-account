"use strict";

const crypto = require("crypto");
const admin = require("firebase-admin");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const {
  buildVerificationEmail,
  buildPasswordResetEmail,
} = require("./emailTemplates");

admin.initializeApp();

// Configure securely via Firebase CLI (never hardcode keys):
//   firebase functions:secrets:set RESEND_API_KEY
//   firebase functions:secrets:set EMAIL_FROM
const RESEND_API_KEY = defineSecret("RESEND_API_KEY");
const EMAIL_FROM = defineSecret("EMAIL_FROM");

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const COOLDOWN_MS = 60_000;
const recentSends = new Map();

function hashKey(prefix, value) {
  return `${prefix}:${crypto.createHash("sha256").update(String(value).toLowerCase()).digest("hex")}`;
}

function enforceCooldown(key) {
  const now = Date.now();
  const last = recentSends.get(key) || 0;
  if (now - last < COOLDOWN_MS) {
    const remainingSec = Math.ceil((COOLDOWN_MS - (now - last)) / 1000);
    throw new HttpsError(
      "resource-exhausted",
      `Please wait ${remainingSec} seconds before requesting another email.`,
    );
  }
  recentSends.set(key, now);
  if (recentSends.size > 2000) {
    for (const [entryKey, ts] of recentSends.entries()) {
      if (now - ts > COOLDOWN_MS * 5) {
        recentSends.delete(entryKey);
      }
    }
  }
}

async function sendViaResend({ apiKey, from, to, subject, html, text }) {
  const response = await fetch("https://api.resend.com/emails", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${apiKey}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      from,
      to: [to],
      subject,
      html,
      text,
    }),
  });

  if (!response.ok) {
    const bodyText = await response.text().catch(() => "");
    console.error("Resend email delivery failed", response.status, bodyText.slice(0, 300));
    throw new HttpsError("internal", "Failed to send email. Please try again shortly.");
  }
}

/**
 * Callable Function: Sends a branded Goat Account HTML Email Verification message
 * with a styled "Verify Email Address" button to the signed-in user's own email.
 */
exports.sendGoatVerificationEmail = onCall(
  {
    region: "us-central1",
    secrets: [RESEND_API_KEY, EMAIL_FROM],
  },
  async (request) => {
    if (!request.auth || !request.auth.uid) {
      throw new HttpsError("unauthenticated", "Please sign in first.");
    }

    const userRecord = await admin.auth().getUser(request.auth.uid);
    if (!userRecord.email) {
      throw new HttpsError("failed-precondition", "Your account has no email address.");
    }
    if (userRecord.emailVerified) {
      return { ok: true, alreadyVerified: true };
    }

    enforceCooldown(hashKey("verify", request.auth.uid));

    const actionUrl = await admin.auth().generateEmailVerificationLink(userRecord.email);
    const { subject, html, text } = buildVerificationEmail({
      displayName: userRecord.displayName || "Goat Member",
      email: userRecord.email,
      actionUrl,
    });

    await sendViaResend({
      apiKey: RESEND_API_KEY.value(),
      from: EMAIL_FROM.value(),
      to: userRecord.email,
      subject,
      html,
      text,
    });

    return { ok: true, alreadyVerified: false };
  },
);

/**
 * Callable Function: Sends a branded Goat Account HTML Password Reset message
 * with a styled "Reset Password" button.
 * Always returns a neutral success response to prevent account enumeration.
 */
exports.sendGoatPasswordResetEmail = onCall(
  {
    region: "us-central1",
    secrets: [RESEND_API_KEY, EMAIL_FROM],
  },
  async (request) => {
    const rawEmail = typeof request.data?.email === "string" ? request.data.email.trim().toLowerCase() : "";
    if (!rawEmail || rawEmail.length > 120 || !EMAIL_PATTERN.test(rawEmail)) {
      throw new HttpsError("invalid-argument", "Please enter a valid email address.");
    }

    enforceCooldown(hashKey("reset", rawEmail));

    const neutralResponse = {
      ok: true,
      message: `If an account exists for ${rawEmail}, a password reset email has been sent.`,
    };

    let userRecord;
    try {
      userRecord = await admin.auth().getUserByEmail(rawEmail);
    } catch (error) {
      if (error?.code === "auth/user-not-found") {
        return neutralResponse;
      }
      console.error("Failed looking up user for password reset", error?.code);
      throw new HttpsError("internal", "Could not process password reset right now.");
    }

    const actionUrl = await admin.auth().generatePasswordResetLink(rawEmail);
    const { subject, html, text } = buildPasswordResetEmail({
      displayName: userRecord.displayName || "Goat Member",
      email: rawEmail,
      actionUrl,
    });

    await sendViaResend({
      apiKey: RESEND_API_KEY.value(),
      from: EMAIL_FROM.value(),
      to: rawEmail,
      subject,
      html,
      text,
    });

    return neutralResponse;
  },
);

const SSO_WINDOW_MS = 60_000;
const SSO_MAX_PER_WINDOW = 20;
const GOAT_PACKAGE_PATTERN = /^com\.goated?\.[a-zA-Z0-9_.]{1,100}$/;
const recentTokenMints = new Map();

function enforceSsoRateLimit(uidKey) {
  const now = Date.now();
  const timestamps = (recentTokenMints.get(uidKey) || []).filter((ts) => now - ts < SSO_WINDOW_MS);
  if (timestamps.length >= SSO_MAX_PER_WINDOW) {
    throw new HttpsError(
      "resource-exhausted",
      "Too many sign-in handoff requests. Please try again in a moment.",
    );
  }
  timestamps.push(now);
  recentTokenMints.set(uidKey, timestamps);
  if (recentTokenMints.size > 2000) {
    for (const [entryKey, list] of recentTokenMints.entries()) {
      if (list.every((ts) => now - ts >= SSO_WINDOW_MS)) {
        recentTokenMints.delete(entryKey);
      }
    }
  }
}

/**
 * Callable Function: Mints a short-lived Firebase custom token for the signed-in
 * user so sibling Goat apps signed with the same release key can connect silently
 * without asking for a password or account picker.
 */
exports.mintGoatAppCustomToken = onCall(
  {
    region: "us-central1",
  },
  async (request) => {
    if (!request.auth || !request.auth.uid) {
      throw new HttpsError("unauthenticated", "Please sign in to Goat Account first.");
    }

    const rawPkg = typeof request.data?.packageName === "string"
      ? request.data.packageName.trim()
      : "";
    if (!GOAT_PACKAGE_PATTERN.test(rawPkg)) {
      throw new HttpsError("invalid-argument", "Invalid Goat app package name.");
    }

    enforceSsoRateLimit(hashKey("sso", request.auth.uid));

    try {
      const customToken = await admin.auth().createCustomToken(request.auth.uid, {
        goatSso: true,
        goatApp: rawPkg,
      });
      return {
        ok: true,
        uid: request.auth.uid,
        customToken,
      };
    } catch (error) {
      console.error("Failed to mint custom token for Goat SSO", error?.code || error?.message);
      throw new HttpsError("internal", "Could not create a sign-in token right now.");
    }
  },
);

