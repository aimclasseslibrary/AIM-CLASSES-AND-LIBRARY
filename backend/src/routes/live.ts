import { Router, Response } from "express";
import { adminDb, FieldValue } from "../config/firebase";
import { AuthenticatedRequest, rateLimit, requireAuth, verifyAppCheckIfEnabled, writeAuditLog } from "../middleware/security";
import { getLiveStreamAdapter } from "../adapters/LiveStreamProviderAdapter";

const router = Router();

router.post(
  "/token",
  verifyAppCheckIfEnabled,
  requireAuth,
  rateLimit(40, 60_000),
  async (req: AuthenticatedRequest, res: Response) => {
    try {
      const uid = req.authUser!.uid;
      const userRole = req.authUser!.role;
      const { liveClassId, provider } = req.body as { liveClassId?: string; provider?: string };
      if (!liveClassId) {
        return res.status(400).json({ error: "MISSING_LIVE_CLASS_ID", message: "liveClassId is required." });
      }

      const liveSnap = await adminDb.collection("live_classes").doc(liveClassId).get();
      if (!liveSnap.exists) {
        return res.status(404).json({ error: "NOT_FOUND", message: "Live class not found." });
      }

      const courseId = String(liveSnap.get("courseId") || "");
      const isStaff = userRole === "teacher" || userRole === "super_admin";

      // Check enrollment if linked to a paid course
      if (!isStaff && courseId && courseId !== "general") {
        const courseSnap = await adminDb.collection("courses").doc(courseId).get();
        const priceInr = Number(courseSnap.get("priceInr") || 0);
        if (priceInr > 0) {
          const enrollSnap = await adminDb
            .collection("users")
            .doc(uid)
            .collection("enrollments")
            .doc(courseId)
            .get();
          if (!enrollSnap.exists) {
            return res.status(403).json({
              error: "ENROLLMENT_REQUIRED",
              message: "Please enroll in this batch to join the live session.",
            });
          }
        }
      }

      const activeProvider = String(provider || liveSnap.get("provider") || "hls");
      const adapter = getLiveStreamAdapter(activeProvider);
      const status = adapter.isConfigured();
      if (!status.ready) {
        return res.status(503).json({
          error: "PROVIDER_NOT_CONFIGURED",
          message: `${adapter.providerName} credentials missing: ${status.missingKeys.join(", ")}`,
          missingKeys: status.missingKeys,
        });
      }

      const channelName = String(liveSnap.get("channelName") || liveClassId);
      const sessionRole = isStaff ? "host" : "audience";
      const tokenResult = await adapter.generateJoinToken({
        channelName,
        userId: uid,
        role: sessionRole,
        ttlSeconds: 7200,
      });

      // Record attendance matching Firestore live_attendance schema
      const studentName = (req.authUser!.email.split("@")[0] || "Learner").slice(0, 80);
      await adminDb
        .collection("live_classes")
        .doc(liveClassId)
        .collection("attendance")
        .doc(uid)
        .set(
          {
            userId: uid,
            liveClassId,
            studentName,
            role: sessionRole,
            joinedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );

      await writeAuditLog({
        actorId: uid,
        actorRole: userRole,
        action: "LIVE_TOKEN_ISSUED",
        targetPath: liveSnap.ref.path,
        summary: `Issued ${tokenResult.provider} ${sessionRole} token for ${channelName}`,
        status: "success",
      });

      return res.json(tokenResult);
    } catch (err) {
      return res.status(500).json({
        error: "LIVE_TOKEN_FAILED",
        message: err instanceof Error ? err.message : "Unable to issue live token.",
      });
    }
  }
);

export default router;
