import crypto from "node:crypto";
import { env } from "../config/env";

export interface PaymentOrderCreateInput {
  amountPaise: number;
  currency: string;
  receipt: string;
  notes: Record<string, string>;
}

export interface PaymentOrderResult {
  providerOrderId: string;
  amountPaise: number;
  currency: string;
  status: string;
}

export interface PaymentRefundResult {
  refundId: string;
  paymentId: string;
  amountPaise: number;
  status: string;
}

export interface PaymentProviderAdapter {
  readonly providerName: string;
  isConfigured(): { ready: boolean; missingKeys: string[] };
  createOrder(input: PaymentOrderCreateInput): Promise<PaymentOrderResult>;
  verifyPaymentSignature(orderId: string, paymentId: string, signature: string): boolean;
  verifyWebhookSignature(rawBody: Buffer, signatureHeader: string): boolean;
  refundPayment(paymentId: string, amountPaise: number, reason: string): Promise<PaymentRefundResult>;
}

export class RazorpayAdapter implements PaymentProviderAdapter {
  readonly providerName = "razorpay";

  isConfigured(): { ready: boolean; missingKeys: string[] } {
    const missing: string[] = [];
    if (!env.razorpayKeyId) missing.push("RAZORPAY_KEY_ID");
    if (!env.razorpayKeySecret) missing.push("RAZORPAY_KEY_SECRET");
    return { ready: missing.length === 0, missingKeys: missing };
  }

  private authHeader(): string {
    return "Basic " + Buffer.from(`${env.razorpayKeyId}:${env.razorpayKeySecret}`).toString("base64");
  }

  async createOrder(input: PaymentOrderCreateInput): Promise<PaymentOrderResult> {
    const status = this.isConfigured();
    if (!status.ready) {
      throw new Error(`Razorpay not configured. Missing: ${status.missingKeys.join(", ")}`);
    }

    const res = await fetch("https://api.razorpay.com/v1/orders", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: this.authHeader(),
      },
      body: JSON.stringify({
        amount: input.amountPaise,
        currency: input.currency,
        receipt: input.receipt,
        notes: input.notes,
      }),
    });

    if (!res.ok) {
      const errText = await res.text();
      throw new Error(`Razorpay create order failed (${res.status}): ${errText}`);
    }

    const data = (await res.json()) as {
      id: string;
      amount: number;
      currency: string;
      status: string;
    };

    return {
      providerOrderId: data.id,
      amountPaise: data.amount,
      currency: data.currency,
      status: data.status,
    };
  }

  verifyPaymentSignature(orderId: string, paymentId: string, signature: string): boolean {
    if (!env.razorpayKeySecret || !orderId || !paymentId || !signature) return false;
    const expected = crypto
      .createHmac("sha256", env.razorpayKeySecret)
      .update(`${orderId}|${paymentId}`)
      .digest("hex");
    const expectedBuf = Buffer.from(expected, "utf8");
    const actualBuf = Buffer.from(signature, "utf8");
    if (expectedBuf.length !== actualBuf.length) return false;
    return crypto.timingSafeEqual(expectedBuf, actualBuf);
  }

  verifyWebhookSignature(rawBody: Buffer, signatureHeader: string): boolean {
    if (!env.razorpayWebhookSecret || !signatureHeader) return false;
    const expected = crypto
      .createHmac("sha256", env.razorpayWebhookSecret)
      .update(rawBody)
      .digest("hex");
    const expectedBuf = Buffer.from(expected, "utf8");
    const actualBuf = Buffer.from(signatureHeader, "utf8");
    if (expectedBuf.length !== actualBuf.length) return false;
    return crypto.timingSafeEqual(expectedBuf, actualBuf);
  }

  async refundPayment(paymentId: string, amountPaise: number, reason: string): Promise<PaymentRefundResult> {
    const status = this.isConfigured();
    if (!status.ready) {
      throw new Error(`Razorpay not configured. Missing: ${status.missingKeys.join(", ")}`);
    }

    const res = await fetch(`https://api.razorpay.com/v1/payments/${encodeURIComponent(paymentId)}/refund`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: this.authHeader(),
      },
      body: JSON.stringify({
        amount: amountPaise,
        speed: "normal",
        notes: { reason },
      }),
    });

    if (!res.ok) {
      const errText = await res.text();
      throw new Error(`Razorpay refund failed (${res.status}): ${errText}`);
    }

    const data = (await res.json()) as {
      id: string;
      payment_id: string;
      amount: number;
      status: string;
    };

    return {
      refundId: data.id,
      paymentId: data.payment_id,
      amountPaise: data.amount,
      status: data.status,
    };
  }
}
