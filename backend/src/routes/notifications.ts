import { Router, Response } from "express";
import { adminMessaging } from "../config/firebase";
import {
  AuthenticatedRequest,
  rateLimit,
  requireAuth,
  requireRole,
  verifyAppCheckIfEnabled,
  writeAuditLog,
} from "../middleware/security";

const router = Router();

router.post(
  "/send",
  verifyAppCheckIfEnabled,
  requireAuth,
  requireRole("teacher", "super_admin"),
  rateLimit(20, 60_000),
  async (req: AuthenticatedRequest, res: Response) => {
    try {
      const { topic, title, body, category } = req.body as {
        topic?: string;
        title?: string;
        body?: string;
        category?: string;
      };
      if (!title || !body) {
        return res.status(400).json({ error: "MISSING_NOTIFICATION_CONTENT", message: "title and body are required." });
      }

      const safeTopic = (topic || "aim_all").replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 60);
      const messageId = await adminMessaging.send({
        topic: safeTopic,
        notification: {
          title: title.slice(0, 120),
          body: body.slice(0, 400),
        },
        data: {
          category: (category || "announcement").slice(0, 40),
        },
      });

      await writeAuditLog({
        actorId: req.authUser!.uid,
        actorRole: req.authUser!.role,
        action: "FCM_NOTIFICATION_SENT",
        targetPath: `topics/${safeTopic}`,
        summary: `Dispatched FCM "${title.slice(0, 60)}" (${messageId})`,
        status: "success",
      });

      return res.json({ sent: true, messageId, topic: safeTopic });
    } catch (err) {
      return res.status(500).json({
        error: "FCM_SEND_FAILED",
        message: err instanceof Error ? err.message : "Failed to dispatch FCM notification.",
      });
    }
  }
);

export default router;
