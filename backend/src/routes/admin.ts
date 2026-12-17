import { Router, Response } from "express";
import { env } from "../config/env";
import {
  AuthenticatedRequest,
  requireAuth,
  requireRole,
  verifyAppCheckIfEnabled,
} from "../middleware/security";
import { RazorpayAdapter } from "../adapters/PaymentProviderAdapter";
import { AgoraLiveAdapter, HlsLiveAdapter, ZoomLiveAdapter } from "../adapters/LiveStreamProviderAdapter";
import { CloudflareStreamAdapter, MuxVideoAdapter } from "../adapters/VideoHostingAdapter";

const router = Router();

router.get(
  "/health",
  verifyAppCheckIfEnabled,
  requireAuth,
  requireRole("super_admin"),
  (_req: AuthenticatedRequest, res: Response) => {
    const razorpay = new RazorpayAdapter().isConfigured();
    const hls = new HlsLiveAdapter().isConfigured();
    const agora = new AgoraLiveAdapter().isConfigured();
    const zoom = new ZoomLiveAdapter().isConfigured();
    const mux = new MuxVideoAdapter().isConfigured();
    const cloudflare = new CloudflareStreamAdapter().isConfigured();

    return res.json({
      environment: env.appMode,
      firebaseProjectId: env.firebaseProjectId,
      firebaseDatabaseId: env.firebaseDatabaseId,
      authReady: Boolean(env.firebaseProjectId),
      firestoreReady: Boolean(env.firebaseProjectId && env.firebaseDatabaseId),
      appCheckEnforced: env.enforceAppCheck,
      storageBucketConfigured: Boolean(env.firebaseStorageBucket),
      fcmReady: Boolean(env.firebaseProjectId),
      hlsReady: hls.ready,
      corsOriginsConfigured: env.allowedOrigins.length > 0,
      liveStreamProvider: env.liveStreamProvider,
      videoHostingProvider: env.videoHostingProvider,
      videoWebhookSecretConfigured: Boolean(env.videoWebhookSecret),
      providers: {
        razorpay: { ...razorpay, webhookSecretConfigured: Boolean(env.razorpayWebhookSecret) },
        agora,
        zoom,
        mux,
        cloudflare_stream: cloudflare,
      },
    });
  }
);

export default router;
