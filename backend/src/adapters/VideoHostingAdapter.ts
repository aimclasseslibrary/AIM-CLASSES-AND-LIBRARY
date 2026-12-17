import crypto from "node:crypto";
import { env } from "../config/env";

export type VideoProviderType = "mux" | "cloudflare_stream" | "direct";

export interface DirectUploadResult {
  provider: VideoProviderType;
  uploadId: string;
  uploadUrl: string;
  playbackId?: string;
}

export interface SignedPlaybackResult {
  provider: VideoProviderType;
  playbackUrl: string;
  expiresAtEpoch: number;
}

export interface VideoHostingAdapter {
  readonly providerName: VideoProviderType;
  isConfigured(): { ready: boolean; missingKeys: string[] };
  createDirectUpload(lessonTitle: string): Promise<DirectUploadResult>;
  createSignedPlaybackUrl(playbackId: string, ttlSeconds: number): Promise<SignedPlaybackResult>;
}

function decodePrivateKeyPem(raw: string): string {
  const trimmed = raw.trim().replace(/\\n/g, "\n");
  if (trimmed.includes("-----BEGIN ")) {
    return trimmed;
  }
  return Buffer.from(trimmed, "base64").toString("utf8");
}

export class MuxVideoAdapter implements VideoHostingAdapter {
  readonly providerName = "mux" as const;

  isConfigured() {
    const missing: string[] = [];
    if (!env.muxTokenId) missing.push("MUX_TOKEN_ID");
    if (!env.muxTokenSecret) missing.push("MUX_TOKEN_SECRET");
    if (!env.muxSigningKeyId) missing.push("MUX_SIGNING_KEY_ID");
    if (!env.muxSigningPrivateKey) missing.push("MUX_SIGNING_PRIVATE_KEY");
    return { ready: missing.length === 0, missingKeys: missing };
  }

  async createDirectUpload(lessonTitle: string): Promise<DirectUploadResult> {
    if (!env.muxTokenId || !env.muxTokenSecret) {
      throw new Error("Mux API credentials missing: MUX_TOKEN_ID, MUX_TOKEN_SECRET");
    }
    const auth = Buffer.from(`${env.muxTokenId}:${env.muxTokenSecret}`).toString("base64");
    const res = await fetch("https://api.mux.com/video/v1/uploads", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Basic ${auth}`,
      },
      body: JSON.stringify({
        cors_origin: "*",
        new_asset_settings: {
          playback_policy: ["signed"],
          passthrough: lessonTitle.slice(0, 120),
        },
      }),
    });
    if (!res.ok) {
      throw new Error(`Mux direct upload failed (${res.status}): ${await res.text()}`);
    }
    const json = (await res.json()) as { data: { id: string; url: string } };
    return {
      provider: "mux",
      uploadId: json.data.id,
      uploadUrl: json.data.url,
    };
  }

  async createSignedPlaybackUrl(playbackId: string, ttlSeconds: number): Promise<SignedPlaybackResult> {
    const status = this.isConfigured();
    if (!status.ready) {
      throw new Error(`Mux signing credentials missing: ${status.missingKeys.join(", ")}`);
    }
    const exp = Math.floor(Date.now() / 1000) + ttlSeconds;
    const header = Buffer.from(
      JSON.stringify({ alg: "RS256", typ: "JWT", kid: env.muxSigningKeyId })
    ).toString("base64url");
    const payload = Buffer.from(
      JSON.stringify({
        sub: playbackId,
        aud: "v",
        exp,
      })
    ).toString("base64url");
    const pem = decodePrivateKeyPem(env.muxSigningPrivateKey);
    const signer = crypto.createSign("RSA-SHA256");
    signer.update(`${header}.${payload}`);
    const signature = signer.sign(pem, "base64url");
    const token = `${header}.${payload}.${signature}`;

    return {
      provider: "mux",
      playbackUrl: `https://stream.mux.com/${encodeURIComponent(playbackId)}.m3u8?token=${token}`,
      expiresAtEpoch: exp,
    };
  }
}

export class CloudflareStreamAdapter implements VideoHostingAdapter {
  readonly providerName = "cloudflare_stream" as const;

  isConfigured() {
    const missing: string[] = [];
    if (!env.cloudflareAccountId) missing.push("CLOUDFLARE_ACCOUNT_ID");
    if (!env.cloudflareApiToken) missing.push("CLOUDFLARE_API_TOKEN");
    if (!env.cloudflareSigningKeyId) missing.push("CLOUDFLARE_SIGNING_KEY_ID");
    if (!env.cloudflareSigningPrivateKey) missing.push("CLOUDFLARE_SIGNING_PRIVATE_KEY");
    return { ready: missing.length === 0, missingKeys: missing };
  }

  async createDirectUpload(lessonTitle: string): Promise<DirectUploadResult> {
    if (!env.cloudflareAccountId || !env.cloudflareApiToken) {
      throw new Error("Cloudflare Stream credentials missing: CLOUDFLARE_ACCOUNT_ID, CLOUDFLARE_API_TOKEN");
    }
    const res = await fetch(
      `https://api.cloudflare.com/client/v4/accounts/${encodeURIComponent(env.cloudflareAccountId)}/stream/direct_upload`,
      {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${env.cloudflareApiToken}`,
        },
        body: JSON.stringify({
          maxDurationSeconds: 14400,
          requireSignedURLs: true,
          meta: { name: lessonTitle.slice(0, 120) },
        }),
      }
    );
    if (!res.ok) {
      throw new Error(`Cloudflare Stream direct upload failed (${res.status}): ${await res.text()}`);
    }
    const json = (await res.json()) as { result: { uid: string; uploadURL: string } };
    return {
      provider: "cloudflare_stream",
      uploadId: json.result.uid,
      uploadUrl: json.result.uploadURL,
      playbackId: json.result.uid,
    };
  }

  async createSignedPlaybackUrl(playbackId: string, ttlSeconds: number): Promise<SignedPlaybackResult> {
    const status = this.isConfigured();
    if (!status.ready) {
      throw new Error(`Cloudflare Stream signing keys missing: ${status.missingKeys.join(", ")}`);
    }
    const exp = Math.floor(Date.now() / 1000) + ttlSeconds;
    const header = Buffer.from(
      JSON.stringify({ alg: "RS256", kid: env.cloudflareSigningKeyId })
    ).toString("base64url");
    const payload = Buffer.from(
      JSON.stringify({
        sub: playbackId,
        kid: env.cloudflareSigningKeyId,
        exp,
      })
    ).toString("base64url");
    const pem = decodePrivateKeyPem(env.cloudflareSigningPrivateKey);
    const signer = crypto.createSign("RSA-SHA256");
    signer.update(`${header}.${payload}`);
    const signature = signer.sign(pem, "base64url");
    const token = `${header}.${payload}.${signature}`;
    const host = env.cloudflareCustomerSubdomain.trim() || "videodelivery.net";

    return {
      provider: "cloudflare_stream",
      playbackUrl: `https://${host}/${token}/manifest/video.m3u8`,
      expiresAtEpoch: exp,
    };
  }
}

export function getVideoHostingAdapter(provider?: string): VideoHostingAdapter {
  switch ((provider || env.videoHostingProvider).toLowerCase()) {
    case "cloudflare_stream":
      return new CloudflareStreamAdapter();
    default:
      return new MuxVideoAdapter();
  }
}
