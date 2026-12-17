import { Router, Response } from "express";
import { adminAuth } from "../config/firebase";
import {
  AuthenticatedRequest,
  rateLimit,
  requireAuth,
  resolveUserRole,
  verifyAppCheckIfEnabled,
  writeAuditLog,
} from "../middleware/security";

const router = Router();

router.post(
  "/sync-claims",
  verifyAppCheckIfEnabled,
  requireAuth,
  rateLimit(15, 60_000),
  async (req: AuthenticatedRequest, res: Response) => {
    try {
      const uid = req.authUser!.uid;
      const role = await resolveUserRole(uid, req.authUser!.email, req.authUser!.emailVerified);
      await adminAuth.setCustomUserClaims(uid, { role });
      return res.json({ synced: true, role });
    } catch (err) {
      return res.status(500).json({
        error: "CLAIMS_SYNC_FAILED",
        message: err instanceof Error ? err.message : "Could not sync role claims.",
      });
    }
  }
);

router.post(
  "/send-verification",
  verifyAppCheckIfEnabled,
  requireAuth,
  rateLimit(5, 60_000),
  async (req: AuthenticatedRequest, res: Response) => {
    try {
      const email = req.authUser!.email;
      if (!email) {
        return res.status(400).json({ error: "NO_EMAIL", message: "Account has no email address." });
      }
      const link = await adminAuth.generateEmailVerificationLink(email);
      await writeAuditLog({
        actorId: req.authUser!.uid,
        actorRole: req.authUser!.role,
        action: "EMAIL_VERIFICATION_LINK_GENERATED",
        targetPath: `users/${req.authUser!.uid}`,
        summary: `Verification link generated for ${email}`,
        status: "success",
      });
      return res.json({
        sent: true,
        message: "Verification link generated via Firebase Admin Auth.",
        verificationLinkPreview: process.env.NODE_ENV === "development" ? link : undefined,
      });
    } catch (err) {
      return res.status(500).json({
        error: "VERIFICATION_FAILED",
        message: err instanceof Error ? err.message : "Could not generate verification link.",
      });
    }
  }
);

router.post(
  "/password-reset",
  verifyAppCheckIfEnabled,
  rateLimit(5, 60_000),
  async (req: AuthenticatedRequest, res: Response) => {
    try {
      const { email } = req.body as { email?: string };
      const cleanEmail = (email || "").trim().toLowerCase();
      if (!cleanEmail || !cleanEmail.includes("@")) {
        return res.status(400).json({ error: "INVALID_EMAIL", message: "Provide a valid email address." });
      }
      await adminAuth.generatePasswordResetLink(cleanEmail);
      return res.json({
        sent: true,
        message: "If an Email/Password account exists for this email, a reset link has been generated.",
      });
    } catch {
      return res.json({
        sent: true,
        message: "If an Email/Password account exists for this email, a reset link has been generated.",
      });
    }
  }
);

export default router;
