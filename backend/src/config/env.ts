import "dotenv/config";

export type AppEnvironmentMode = "test" | "live";

export const env = {
  port: Number(process.env.PORT || 8080),
  nodeEnv: process.env.NODE_ENV || "development",
  appMode: (process.env.APP_MODE === "live" ? "live" : "test") as AppEnvironmentMode,
  allowedOrigins: (process.env.ALLOWED_ORIGINS || "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean),

  firebaseProjectId: process.env.FIREBASE_PROJECT_ID || "gen-lang-client-0131897587",
  firebaseDatabaseId:
    process.env.FIREBASE_DATABASE_ID ||
    "ai-studio-android-aimclass-5a406eee-fe74-490a-ac8e-69f782ccc664",
  firebaseStorageBucket:
    process.env.FIREBASE_STORAGE_BUCKET || "gen-lang-client-0131897587.firebasestorage.app",
  enforceAppCheck: process.env.ENFORCE_APP_CHECK === "true",

  razorpayKeyId: process.env.RAZORPAY_KEY_ID || "",
  razorpayKeySecret: process.env.RAZORPAY_KEY_SECRET || "",
  razorpayWebhookSecret: process.env.RAZORPAY_WEBHOOK_SECRET || "",

  liveStreamProvider: (process.env.LIVE_STREAM_PROVIDER || "hls").toLowerCase(),
  agoraAppId: process.env.AGORA_APP_ID || "",
  agoraAppCertificate: process.env.AGORA_APP_CERTIFICATE || "",
  zoomSdkKey: process.env.ZOOM_SDK_KEY || "",
  zoomSdkSecret: process.env.ZOOM_SDK_SECRET || "",

  videoHostingProvider: (process.env.VIDEO_HOSTING_PROVIDER || "mux").toLowerCase(),
  muxTokenId: process.env.MUX_TOKEN_ID || "",
  muxTokenSecret: process.env.MUX_TOKEN_SECRET || "",
  muxSigningKeyId: process.env.MUX_SIGNING_KEY_ID || "",
  muxSigningPrivateKey: process.env.MUX_SIGNING_PRIVATE_KEY || "",
  cloudflareAccountId: process.env.CLOUDFLARE_ACCOUNT_ID || "",
  cloudflareApiToken: process.env.CLOUDFLARE_API_TOKEN || "",
  cloudflareSigningKeyId: process.env.CLOUDFLARE_SIGNING_KEY_ID || "",
  cloudflareSigningPrivateKey: process.env.CLOUDFLARE_SIGNING_PRIVATE_KEY || "",
  cloudflareCustomerSubdomain: process.env.CLOUDFLARE_CUSTOMER_SUBDOMAIN || "",
  videoWebhookSecret: process.env.VIDEO_WEBHOOK_SECRET || "",
};
