import { Request, Response, NextFunction } from "express";
import { adminAppCheck, adminAuth, adminDb, FieldValue } from "../config/firebase";
import { env } from "../config/env";

export type UserRole = "student" | "teacher" | "super_admin";

export interface AuthenticatedRequest extends Request {
  authUser?: {
    uid: string;
    email: string;
    emailVerified: boolean;
    role: UserRole;
  };
}

const SUPER_ADMIN_BOOTSTRAP_EMAIL = "niteshkushwah0912@gmail.com";

export async function resolveUserRole(uid: string, email: string, emailVerified: boolean): Promise<UserRole> {
  if (emailVerified && email.toLowerCase() === SUPER_ADMIN_BOOTSTRAP_EMAIL) {
    return "super_admin";
  }
  const [adminDoc, teacherDoc] = await Promise.all([
    adminDb.collection("admins").doc(uid).get(),
    adminDb.collection("teachers").doc(uid).get(),
  ]);
  if (adminDoc.exists) return "super_admin";
  if (teacherDoc.exists) return "teacher";
  return "student";
}

export async function requireAuth(req: AuthenticatedRequest, res: Response, next: NextFunction) {
  try {
    const authHeader = req.headers.authorization || "";
    if (!authHeader.startsWith("Bearer ")) {
      return res.status(401).json({ error: "UNAUTHORIZED", message: "Missing Bearer Firebase ID token." });
    }
    const idToken = authHeader.slice(7).trim();
    const decoded = await adminAuth.verifyIdToken(idToken, true);
    const email = decoded.email || "";
    const emailVerified = Boolean(decoded.email_verified);
    const role = await resolveUserRole(decoded.uid, email, emailVerified);

    req.authUser = {
      uid: decoded.uid,
      email,
      emailVerified,
      role,
    };
    return next();
  } catch (err) {
    return res.status(401).json({
      error: "INVALID_TOKEN",
      message: err instanceof Error ? err.message : "Invalid Firebase authentication token.",
    });
  }
}

export async function verifyAppCheckIfEnabled(req: Request, res: Response, next: NextFunction) {
  if (!env.enforceAppCheck) return next();
  const appCheckToken = req.header("X-Firebase-AppCheck");
  if (!appCheckToken) {
    return res.status(401).json({ error: "APP_CHECK_MISSING", message: "Missing App Check token." });
  }
  try {
    await adminAppCheck.verifyToken(appCheckToken);
    return next();
  } catch {
    return res.status(401).json({ error: "APP_CHECK_INVALID", message: "Invalid App Check token." });
  }
}

export function requireRole(...allowed: UserRole[]) {
  return (req: AuthenticatedRequest, res: Response, next: NextFunction) => {
    if (!req.authUser) {
      return res.status(401).json({ error: "UNAUTHORIZED", message: "Authentication required." });
    }
    if (!allowed.includes(req.authUser.role)) {
      return res.status(403).json({
        error: "FORBIDDEN",
        message: `Requires one of roles: ${allowed.join(", ")}`,
      });
    }
    return next();
  };
}

// Sliding window rate limiter
const rateBuckets = new Map<string, number[]>();

export function rateLimit(maxRequests: number, windowMs: number) {
  return (req: AuthenticatedRequest, res: Response, next: NextFunction) => {
    const key = req.authUser?.uid || req.ip || "anon";
    const now = Date.now();
    const history = (rateBuckets.get(key) || []).filter((t) => now - t < windowMs);
    if (history.length >= maxRequests) {
      return res.status(429).json({
        error: "RATE_LIMITED",
        message: "Too many requests. Please wait before retrying.",
      });
    }
    history.push(now);
    rateBuckets.set(key, history);
    return next();
  };
}

export async function writeAuditLog(params: {
  actorId: string;
  actorRole: string;
  action: string;
  targetPath: string;
  summary: string;
  status: "success" | "failure";
}) {
  try {
    await adminDb.collection("audit_logs").add({
      actorId: params.actorId.slice(0, 128),
      actorRole: params.actorRole.slice(0, 32),
      action: params.action.slice(0, 80),
      targetPath: params.targetPath.slice(0, 200),
      summary: params.summary.slice(0, 400),
      status: params.status,
      createdAt: FieldValue.serverTimestamp(),
    });
  } catch {
    // Non-blocking audit log sink
  }
}
