import crypto from "node:crypto";
import { Router, Request, Response } from "express";
import { adminDb, FieldValue } from "../config/firebase";
import { env } from "../config/env";
import {
  AuthenticatedRequest,
  rateLimit,
  requireAuth,
  requireRole,
  verifyAppCheckIfEnabled,
} from "../middleware/security";
import { getVideoHostingAdapter } from "../adapters/VideoHostingAdapter";

const router = Router();

router.post(
  "/upload-url",
  verifyAppCheckIfEnabled,
  requireAuth,
  requireRole("teacher", "super_admin"),
  rateLimit(20, 60_000),
  async (req: AuthenticatedRequest, res: Response) => {
    try {
      const { title, provider } = req.body as { title?: string; provider?: string };
      const adapter = getVideoHostingAdapter(provider);
      const status = adapter.isConfigured();
      if (!status.ready) {
        return res.status(503).json({
          error: "PROVIDER_NOT_CONFIGURED",
          message: `${adapter.providerName} credentials missing: ${status.missingKeys.join(", ")}`,
          missingKeys: status.missingKeys,
        });
      }
      const upload = await adapter.createDirectUpload(title || "AIM Lecture");
      return res.json(upload);
    } catch (err) {
      return res.status(500).json({
        error: "VIDEO_UPLOAD_URL_FAILED",
        message: err instanceof Error ? err.message : "Failed to create video upload URL.",
      });
    }
  }
);

router.post(
  "/signed-playback",
  verifyAppCheckIfEnabled,
  requireAuth,
  rateLimit(60, 60_000),
  async (req: AuthenticatedRequest, res: Response) => {
    try {
      const uid = req.authUser!.uid;
      const role = req.authUser!.role;
      const { courseId, lessonId } = req.body as { courseId?: string; lessonId?: string };
      if (!courseId || !lessonId) {
        return res.status(400).json({ error: "MISSING_IDS", message: "courseId and lessonId are required." });
      }

      const lessonSnap = await adminDb
        .collection("courses")
        .doc(courseId)
        .collection("lessons")
        .doc(lessonId)
        .get();
      if (!lessonSnap.exists) {
        return res.status(404).json({ error: "LESSON_NOT_FOUND", message: "Lesson not found." });
      }

      const isStaff = role === "teacher" || role === "super_admin";
      const isFreePreview = lessonSnap.get("freePreview") === true;
      if (!isStaff && !isFreePreview) {
        const courseSnap = await adminDb.collection("courses").doc(courseId).get();
        if (Number(courseSnap.get("priceInr") || 0) > 0) {
          const enrollSnap = await adminDb
            .collection("users")
            .doc(uid)
            .collection("enrollments")
            .doc(courseId)
            .get();
          if (!enrollSnap.exists) {
            return res.status(403).json({
              error: "ENROLLMENT_REQUIRED",
              message: "Enroll in this paid course to stream locked lectures.",
            });
          }
        }
      }

      const provider = String(lessonSnap.get("videoProvider") || "direct");
      const playbackId = String(lessonSnap.get("providerPlaybackId") || "");
      const rawVideoUrl = String(lessonSnap.get("videoUrl") || "");

      if (provider === "direct" || !playbackId) {
        return res.json({
          provider: "direct",
          playbackUrl: rawVideoUrl,
          expiresAtEpoch: Math.floor(Date.now() / 1000) + 3600,
        });
      }

      const adapter = getVideoHostingAdapter(provider);
      const status = adapter.isConfigured();
      if (!status.ready) {
        return res.status(503).json({
          error: "PROVIDER_NOT_CONFIGURED",
          message: `${adapter.providerName} signing keys missing: ${status.missingKeys.join(", ")}`,
          missingKeys: status.missingKeys,
        });
      }

      const signed = await adapter.createSignedPlaybackUrl(playbackId, 3600);
      return res.json(signed);
    } catch (err) {
      return res.status(500).json({
        error: "SIGNED_PLAYBACK_FAILED",
        message: err instanceof Error ? err.message : "Failed to sign video playback URL.",
      });
    }
  }
);

router.post("/webhook", async (req: Request, res: Response) => {
  try {
    if (!env.videoWebhookSecret) {
      return res.status(503).json({
        error: "WEBHOOK_SECRET_NOT_CONFIGURED",
        message: "Configure VIDEO_WEBHOOK_SECRET on backend before accepting video processing webhooks.",
      });
    }
    const provided = req.header("X-Webhook-Secret") || "";
    const expectedBuf = Buffer.from(env.videoWebhookSecret, "utf8");
    const actualBuf = Buffer.from(provided, "utf8");
    if (expectedBuf.length !== actualBuf.length || !crypto.timingSafeEqual(expectedBuf, actualBuf)) {
      return res.status(401).json({ error: "INVALID_WEBHOOK_SECRET" });
    }

    const { courseId, lessonId, processingStatus, playbackId } = req.body as {
      courseId?: string;
      lessonId?: string;
      processingStatus?: string;
      playbackId?: string;
    };
    if (courseId && lessonId && processingStatus) {
      await adminDb
        .collection("courses")
        .doc(courseId)
        .collection("lessons")
        .doc(lessonId)
        .set(
          {
            processingStatus,
            ...(playbackId ? { providerPlaybackId: playbackId } : {}),
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
    }
    return res.json({ received: true });
  } catch (err) {
    return res.status(500).json({ error: err instanceof Error ? err.message : "Video webhook error" });
  }
});

export default router;
