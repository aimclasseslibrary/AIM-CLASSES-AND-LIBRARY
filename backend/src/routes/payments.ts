import { Router, Request, Response } from "express";
import { adminDb, adminMessaging, FieldValue } from "../config/firebase";
import { env } from "../config/env";
import {
  AuthenticatedRequest,
  rateLimit,
  requireAuth,
  requireRole,
  verifyAppCheckIfEnabled,
  writeAuditLog,
} from "../middleware/security";
import { RazorpayAdapter } from "../adapters/PaymentProviderAdapter";

const router = Router();
const razorpay = new RazorpayAdapter();

async function fulfillPaidOrder(params: {
  internalOrderId: string;
  userId: string;
  courseIds: string[];
  razorpayOrderId: string;
  razorpayPaymentId: string;
  amountInr: number;
}) {
  const enrollmentIds: string[] = [];

  await adminDb.runTransaction(async (tx) => {
    const orderRef = adminDb.collection("orders").doc(params.internalOrderId);
    const orderSnap = await tx.get(orderRef);
    if (!orderSnap.exists) {
      throw new Error("Order not found");
    }

    const currentStatus = orderSnap.get("status");
    if (currentStatus === "PAID") {
      enrollmentIds.push(...params.courseIds);
      return; // Idempotent
    }

    const courseDocs = await Promise.all(
      params.courseIds.map((cid) => tx.get(adminDb.collection("courses").doc(cid)))
    );

    tx.update(orderRef, {
      status: "PAID",
      razorpayPaymentId: params.razorpayPaymentId,
      updatedAt: FieldValue.serverTimestamp(),
    });

    for (const cDoc of courseDocs) {
      if (!cDoc.exists) continue;
      const cId = cDoc.id;
      enrollmentIds.push(cId);
      const enrollRef = adminDb
        .collection("users")
        .doc(params.userId)
        .collection("enrollments")
        .doc(cId);

      tx.set(enrollRef, {
        userId: params.userId,
        courseId: cId,
        courseTitle: String(cDoc.get("title") || "AIM Course").slice(0, 120),
        batchName: String(cDoc.get("batchName") || "AIM Batch").slice(0, 80),
        paymentStatus: "PAID",
        orderId: params.internalOrderId,
        amountPaidInr: Number(cDoc.get("priceInr") || params.amountInr),
        completedLessonIds: [],
        progressPercent: 0,
        certificateIssued: false,
        certificateCode: "",
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.update(adminDb.collection("courses").doc(cId), {
        enrolledCount: FieldValue.increment(1),
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.delete(
        adminDb.collection("users").doc(params.userId).collection("cart").doc(cId)
      );
    }
  });

  // Notify student via FCM if tokens exist
  try {
    const tokenSnaps = await adminDb
      .collection("users")
      .doc(params.userId)
      .collection("fcm_tokens")
      .get();
    const tokens = tokenSnaps.docs.map((d) => String(d.get("token") || "")).filter(Boolean);
    if (tokens.length > 0) {
      await adminMessaging.sendEachForMulticast({
        tokens,
        notification: {
          title: "Enrollment Confirmed!",
          body: "Your payment is verified and your AIM CLASSES AND LIBRARY courses are now unlocked.",
        },
        data: {
          type: "payment_success",
          orderId: params.internalOrderId,
        },
      });
    }
  } catch {
    // FCM notification failure must not fail fulfillment
  }

  return enrollmentIds;
}

router.post(
  "/create-order",
  verifyAppCheckIfEnabled,
  requireAuth,
  rateLimit(20, 60_000),
  async (req: AuthenticatedRequest, res: Response) => {
    try {
      const uid = req.authUser!.uid;
      const { courseIds, couponCode, receipt } = req.body as {
        courseIds?: unknown;
        couponCode?: string;
        receipt?: string;
      };

      if (!Array.isArray(courseIds) || courseIds.length === 0 || courseIds.length > 20) {
        return res.status(400).json({ error: "INVALID_COURSES", message: "Provide 1..20 valid course IDs." });
      }
      const cleanIds = courseIds.filter((x): x is string => typeof x === "string" && /^[a-zA-Z0-9_-]{1,128}$/.test(x));
      if (cleanIds.length !== courseIds.length) {
        return res.status(400).json({ error: "INVALID_COURSE_ID", message: "Malformed course ID." });
      }

      // Compute authoritative price server-side from Firestore
      const courseSnaps = await Promise.all(
        cleanIds.map((cid) => adminDb.collection("courses").doc(cid).get())
      );
      let subtotalInr = 0;
      const courseTitles: string[] = [];
      for (const snap of courseSnaps) {
        if (!snap.exists || snap.get("published") !== true) {
          return res.status(404).json({ error: "COURSE_NOT_FOUND", message: `Course ${snap.id} unavailable.` });
        }
        subtotalInr += Math.max(0, Number(snap.get("priceInr") || 0));
        courseTitles.push(String(snap.get("title") || "Course").slice(0, 120));
      }

      // Validate optional coupon server-side
      let discountInr = 0;
      const cleanCoupon = (couponCode || "").trim().toUpperCase();
      if (cleanCoupon) {
        const couponDoc = await adminDb.collection("coupons").doc(cleanCoupon).get();
        if (!couponDoc.exists || couponDoc.get("active") !== true) {
          return res.status(400).json({ error: "INVALID_COUPON", message: "Coupon is invalid or inactive." });
        }
        const minOrder = Number(couponDoc.get("minOrderInr") || 0);
        if (subtotalInr < minOrder) {
          return res.status(400).json({
            error: "COUPON_MIN_ORDER",
            message: `Minimum order of ₹${minOrder} required for coupon ${cleanCoupon}.`,
          });
        }
        const pct = Number(couponDoc.get("discountPercent") || 0);
        const maxDisc = Number(couponDoc.get("maxDiscountInr") || 0);
        discountInr = Math.min(Math.floor((subtotalInr * pct) / 100), maxDisc > 0 ? maxDisc : subtotalInr);
      }

      if (subtotalInr <= 0) {
        return res.status(400).json({
          error: "FREE_COURSE_USE_FREE_ENROLL",
          message: "Total course price is ₹0. Use free enrollment instead of Razorpay checkout.",
        });
      }
      const payableInr = Math.max(1, subtotalInr - discountInr);
      const amountPaise = payableInr * 100;

      const rzpStatus = razorpay.isConfigured();
      if (!rzpStatus.ready) {
        return res.status(503).json({
          error: "PROVIDER_NOT_CONFIGURED",
          message: `Razorpay credentials missing on backend: ${rzpStatus.missingKeys.join(", ")}`,
          missingKeys: rzpStatus.missingKeys,
        });
      }

      const internalOrderRef = adminDb.collection("orders").doc();
      const rzpOrder = await razorpay.createOrder({
        amountPaise,
        currency: "INR",
        receipt: (receipt || `aim_${internalOrderRef.id}`).slice(0, 40),
        notes: {
          internalOrderId: internalOrderRef.id,
          userId: uid,
          courseIds: cleanIds.join(","),
          couponCode: cleanCoupon || "NONE",
          environment: env.appMode,
        },
      });

      await internalOrderRef.set({
        userId: uid,
        courseIds: cleanIds,
        courseTitles,
        amountInr: payableInr,
        couponCode: cleanCoupon,
        discountInr,
        razorpayOrderId: rzpOrder.providerOrderId,
        razorpayPaymentId: "",
        status: "CREATED",
        environment: env.appMode,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });

      await writeAuditLog({
        actorId: uid,
        actorRole: req.authUser!.role,
        action: "PAYMENT_ORDER_CREATED",
        targetPath: internalOrderRef.path,
        summary: `Order ${rzpOrder.providerOrderId} for ₹${payableInr} (${env.appMode})`,
        status: "success",
      });

      return res.json({
        orderId: internalOrderRef.id,
        razorpayOrderId: rzpOrder.providerOrderId,
        amountPaise: rzpOrder.amountPaise,
        currency: rzpOrder.currency,
        discountInr,
        checkoutUrl: null,
      });
    } catch (err) {
      return res.status(500).json({
        error: "CREATE_ORDER_FAILED",
        message: err instanceof Error ? err.message : "Order creation error.",
      });
    }
  }
);

router.post(
  "/verify",
  verifyAppCheckIfEnabled,
  requireAuth,
  rateLimit(30, 60_000),
  async (req: AuthenticatedRequest, res: Response) => {
    try {
      const uid = req.authUser!.uid;
      const { internalOrderId, razorpayOrderId, razorpayPaymentId, razorpaySignature } = req.body as {
        internalOrderId?: string;
        razorpayOrderId?: string;
        razorpayPaymentId?: string;
        razorpaySignature?: string;
      };

      if (!internalOrderId || !razorpayOrderId || !razorpayPaymentId || !razorpaySignature) {
        return res.status(400).json({ error: "MISSING_FIELDS", message: "Incomplete Razorpay verification payload." });
      }

      const orderSnap = await adminDb.collection("orders").doc(internalOrderId).get();
      if (!orderSnap.exists || orderSnap.get("userId") !== uid) {
        return res.status(404).json({ error: "ORDER_NOT_FOUND", message: "Matching order not found." });
      }
      if (orderSnap.get("razorpayOrderId") !== razorpayOrderId) {
        return res.status(400).json({ error: "ORDER_MISMATCH", message: "Razorpay Order ID mismatch." });
      }

      const isValidSig = razorpay.verifyPaymentSignature(razorpayOrderId, razorpayPaymentId, razorpaySignature);
      if (!isValidSig) {
        await adminDb.collection("orders").doc(internalOrderId).update({
          status: "FAILED",
          updatedAt: FieldValue.serverTimestamp(),
        });
        await writeAuditLog({
          actorId: uid,
          actorRole: req.authUser!.role,
          action: "PAYMENT_SIGNATURE_FAILED",
          targetPath: `orders/${internalOrderId}`,
          summary: `Invalid Razorpay signature for ${razorpayOrderId}`,
          status: "failure",
        });
        return res.status(400).json({ verified: false, message: "Invalid Razorpay payment signature.", enrollmentIds: [] });
      }

      const courseIds = (orderSnap.get("courseIds") as string[]) || [];
      const amountInr = Number(orderSnap.get("amountInr") || 0);
      const enrollmentIds = await fulfillPaidOrder({
        internalOrderId,
        userId: uid,
        courseIds,
        razorpayOrderId,
        razorpayPaymentId,
        amountInr,
      });

      await writeAuditLog({
        actorId: uid,
        actorRole: req.authUser!.role,
        action: "PAYMENT_VERIFIED",
        targetPath: `orders/${internalOrderId}`,
        summary: `Verified ${razorpayPaymentId} -> unlocked ${enrollmentIds.join(", ")}`,
        status: "success",
      });

      return res.json({
        verified: true,
        message: "Payment verified and courses unlocked.",
        enrollmentIds,
      });
    } catch (err) {
      return res.status(500).json({
        verified: false,
        message: err instanceof Error ? err.message : "Payment verification failed.",
        enrollmentIds: [],
      });
    }
  }
);

router.post("/webhook", async (req: Request & { rawBody?: Buffer }, res: Response) => {
  try {
    const signature = req.header("X-Razorpay-Signature") || "";
    const rawBody = req.rawBody;
    if (!rawBody || !razorpay.verifyWebhookSignature(rawBody, signature)) {
      return res.status(400).json({ error: "INVALID_WEBHOOK_SIGNATURE" });
    }

    const event = req.body as {
      event: string;
      payload?: {
        payment?: {
          entity?: {
            id: string;
            order_id: string;
            amount: number;
            notes?: Record<string, string>;
          };
        };
        refund?: {
          entity?: {
            id: string;
            payment_id: string;
            amount: number;
            status: string;
          };
        };
      };
    };

    if (event.event === "refund.processed") {
      const refundEntity = event.payload?.refund?.entity;
      if (refundEntity?.payment_id) {
        const orderQuery = await adminDb
          .collection("orders")
          .where("razorpayPaymentId", "==", refundEntity.payment_id)
          .limit(1)
          .get();
        if (!orderQuery.empty) {
          const orderDoc = orderQuery.docs[0];
          const batch = adminDb.batch();
          batch.update(orderDoc.ref, {
            status: "REFUNDED",
            updatedAt: FieldValue.serverTimestamp(),
          });
          const orderOwnerUid = String(orderDoc.get("userId") || "");
          const courseIds = (orderDoc.get("courseIds") as string[]) || [];
          for (const cid of courseIds) {
            if (orderOwnerUid) {
              batch.delete(adminDb.collection("users").doc(orderOwnerUid).collection("enrollments").doc(cid));
            }
          }
          const refundReqSnap = await adminDb
            .collection("refund_requests")
            .where("orderId", "==", orderDoc.id)
            .limit(5)
            .get();
          for (const reqDoc of refundReqSnap.docs) {
            batch.update(reqDoc.ref, {
              status: "PROCESSED",
              refundReferenceId: refundEntity.id,
              updatedAt: FieldValue.serverTimestamp(),
            });
          }
          await batch.commit();
        }
      }
      return res.json({ received: true });
    }

    const paymentEntity = event.payload?.payment?.entity;
    if (!paymentEntity) {
      return res.json({ received: true });
    }

    const internalOrderId = paymentEntity.notes?.internalOrderId || "";
    if (!internalOrderId) {
      return res.json({ received: true });
    }

    const orderSnap = await adminDb.collection("orders").doc(internalOrderId).get();
    if (!orderSnap.exists) {
      return res.json({ received: true });
    }

    if (event.event === "payment.captured") {
      await fulfillPaidOrder({
        internalOrderId,
        userId: String(orderSnap.get("userId")),
        courseIds: (orderSnap.get("courseIds") as string[]) || [],
        razorpayOrderId: paymentEntity.order_id,
        razorpayPaymentId: paymentEntity.id,
        amountInr: Math.round(paymentEntity.amount / 100),
      });
    } else if (event.event === "payment.failed" && orderSnap.get("status") !== "PAID") {
      await adminDb.collection("orders").doc(internalOrderId).update({
        status: "FAILED",
        razorpayPaymentId: paymentEntity.id,
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    return res.json({ received: true });
  } catch (err) {
    return res.status(500).json({ error: err instanceof Error ? err.message : "Webhook error" });
  }
});

router.post(
  "/refund",
  verifyAppCheckIfEnabled,
  requireAuth,
  requireRole("super_admin"),
  async (req: AuthenticatedRequest, res: Response) => {
    try {
      const { refundRequestId, orderId, reason } = req.body as {
        refundRequestId?: string;
        orderId?: string;
        reason?: string;
      };
      if (!orderId) {
        return res.status(400).json({ error: "MISSING_ORDER_ID", message: "orderId is required." });
      }
      const orderSnap = await adminDb.collection("orders").doc(orderId).get();
      if (!orderSnap.exists || orderSnap.get("status") !== "PAID") {
        return res.status(400).json({ error: "INVALID_ORDER", message: "Only PAID orders can be refunded." });
      }
      const paymentId = String(orderSnap.get("razorpayPaymentId") || "");
      const amountInr = Number(orderSnap.get("amountInr") || 0);
      if (!paymentId || amountInr <= 0) {
        return res.status(400).json({ error: "NO_PAYMENT_ID", message: "Missing Razorpay payment ID." });
      }

      const refund = await razorpay.refundPayment(paymentId, amountInr * 100, reason || "Admin approved refund");

      const batch = adminDb.batch();
      batch.update(orderSnap.ref, {
        status: "REFUNDED",
        updatedAt: FieldValue.serverTimestamp(),
      });
      const courseIds = (orderSnap.get("courseIds") as string[]) || [];
      const orderOwnerUid = String(orderSnap.get("userId"));
      for (const cid of courseIds) {
        batch.delete(adminDb.collection("users").doc(orderOwnerUid).collection("enrollments").doc(cid));
      }
      if (refundRequestId) {
        batch.update(adminDb.collection("refund_requests").doc(refundRequestId), {
          status: "PROCESSED",
          refundReferenceId: refund.refundId,
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
      await batch.commit();

      await writeAuditLog({
        actorId: req.authUser!.uid,
        actorRole: "super_admin",
        action: "PAYMENT_REFUNDED",
        targetPath: orderSnap.ref.path,
        summary: `Refunded ₹${amountInr} via ${refund.refundId}`,
        status: "success",
      });

      return res.json({ refunded: true, refundId: refund.refundId, status: refund.status });
    } catch (err) {
      return res.status(500).json({ error: "REFUND_FAILED", message: err instanceof Error ? err.message : "Refund error" });
    }
  }
);

export default router;
