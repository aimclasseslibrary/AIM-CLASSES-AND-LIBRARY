# AIM CLASSES AND LIBRARY — Backend & Third-Party Service Setup Guide

This directory contains the production Node.js/TypeScript backend service for **AIM CLASSES AND LIBRARY**, designed for deployment on **Google Cloud Run**, **Firebase App Hosting / Cloud Functions**, **Render**, or **Railway**.

## 1. Required External Credentials & Where They Go

### A. Android App Public Config (AI Studio Secrets Panel -> `.env.example`)
Only **public** client identifiers belong in the Android APK (`BuildConfig`):
- `RAZORPAY_KEY_ID` — Public Razorpay Key ID (`rzp_test_...` or `rzp_live_...`)
- `PAYMENT_BACKEND_BASE_URL` — HTTPS URL of this deployed backend (e.g. `https://api.aimclasses.in`)
- `AGORA_APP_ID` — Public Agora App ID (if using Agora live classrooms)
- `ZOOM_SDK_KEY` — Public Zoom Meeting SDK Key (if using Zoom live classrooms)
- `APP_ENVIRONMENT` — `test` or `live`

> **NEVER** place `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`, `AGORA_APP_CERTIFICATE`, `ZOOM_SDK_SECRET`, `MUX_TOKEN_SECRET`, or `CLOUDFLARE_API_TOKEN` in the Android app.

### B. Backend Server Secrets (`/backend/.env`)
- **Razorpay**: `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`
  - Webhook URL to register in Razorpay Dashboard: `https://<your-backend-domain>/api/v1/payments/razorpay/webhook`
  - Events: `payment.captured`, `payment.failed`, `refund.processed`
- **Live Streaming**:
  - Agora: `AGORA_APP_ID`, `AGORA_APP_CERTIFICATE` (`LIVE_STREAM_PROVIDER=agora`)
  - Zoom: `ZOOM_SDK_KEY`, `ZOOM_SDK_SECRET` (`LIVE_STREAM_PROVIDER=zoom`)
  - HLS (default, works immediately with any `.m3u8` stream): `LIVE_STREAM_PROVIDER=hls`
- **Recorded Video Hosting**:
  - Mux: `MUX_TOKEN_ID`, `MUX_TOKEN_SECRET`, `MUX_SIGNING_KEY_ID`, `MUX_SIGNING_PRIVATE_KEY` (`VIDEO_HOSTING_PROVIDER=mux`)
  - Cloudflare Stream: `CLOUDFLARE_ACCOUNT_ID`, `CLOUDFLARE_API_TOKEN`, `CLOUDFLARE_SIGNING_KEY_ID`, `CLOUDFLARE_SIGNING_PRIVATE_KEY`, optional `CLOUDFLARE_CUSTOMER_SUBDOMAIN` (`VIDEO_HOSTING_PROVIDER=cloudflare_stream`)
  - Video Processing Webhook: `VIDEO_WEBHOOK_SECRET` (sent in `X-Webhook-Secret` header to `POST /api/v1/videos/webhook`)
- **Firebase Console Manual Activations**:
  1. **Firebase Storage**: Firebase Console -> Storage -> Get Started (enable bucket `gen-lang-client-0131897587.firebasestorage.app` and deploy `storage.rules`). Teachers sync custom claims automatically via `POST /api/v1/auth/sync-claims`.
  2. **Firebase Cloud Messaging (FCM)**: Enabled automatically via `google-services.json`; verify Cloud Messaging API in Google Cloud Console.
  3. **Email/Password Auth (Optional alongside Google Sign-In)**: Firebase Console -> Authentication -> Sign-in method -> Enable Email/Password.
  4. **Firebase App Check**: Firebase Console -> App Check -> Register Android app with Play Integrity (release SHA-256) and Debug token (local dev); keep `ENFORCE_APP_CHECK=false` until production App Check is verified.

## 2. Running Locally or Deploying
```bash
cd backend
cp .env.example .env
npm install
npm run build
npm start
```
