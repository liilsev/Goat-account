# Goat Account — Branded Email Cloud Functions

These Firebase Cloud Functions generate **real Firebase Auth verification and password-reset links** and send branded **Goat Account** HTML emails with styled action buttons (**Verify Email Address** and **Reset Password**) via [Resend](https://resend.com).

## 1. Prerequisites
1. Ensure your Firebase project (`gen-lang-client-0860726810`) is on the **Blaze (pay-as-you-go)** plan (required for outbound HTTPS calls in Cloud Functions; generous free tier covers thousands of invocations).
2. Create a free account at [resend.com](https://resend.com), **verify your own domain** (keeps emails out of Spam!), and create an API key.

## 2. Install Dependencies
```bash
cd functions
npm install
cd ..
```

## 3. Store Secrets Securely (Never Hardcode)
```bash
firebase login
firebase use gen-lang-client-0860726810

firebase functions:secrets:set RESEND_API_KEY
# Paste your Resend API key when prompted

firebase functions:secrets:set EMAIL_FROM
# Example: Goat Account <no-reply@yourdomain.com>
```

## 4. Deploy Functions
```bash
firebase deploy --only functions
```

This deploys two callable functions in `us-central1`:
- `sendGoatVerificationEmail` — requires a signed-in user; sends the branded **Verify Email Address** button email strictly to the user's own email.
- `sendGoatPasswordResetEmail` — validates the email address, enforces a 60s cooldown, sends the branded **Reset Password** button email, and returns a neutral response to prevent account enumeration.

## 5. Recommended Firebase Console Branding (Bonus)
Even for fallback links, set your project's public name to **Goat Account**:
- Firebase Console → **Project Settings → General** → **Public-facing name**: `Goat Account`
- Firebase Console → **Authentication → Templates** → **Sender name**: `Goat Account`
