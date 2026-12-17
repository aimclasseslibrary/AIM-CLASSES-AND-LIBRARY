import crypto from "node:crypto";
import { env } from "../config/env";

export type LiveProviderType = "hls" | "agora" | "zoom";

export interface LiveTokenRequest {
  channelName: string;
  userId: string;
  role: "host" | "audience";
  ttlSeconds: number;
}

export interface LiveTokenResult {
  provider: LiveProviderType;
  channelName: string;
  token: string;
  expiresAtEpoch: number;
  appId?: string;
}

export interface LiveStreamProviderAdapter {
  readonly providerName: LiveProviderType;
  isConfigured(): { ready: boolean; missingKeys: string[] };
  generateJoinToken(req: LiveTokenRequest): Promise<LiveTokenResult>;
}

export class HlsLiveAdapter implements LiveStreamProviderAdapter {
  readonly providerName = "hls" as const;

  isConfigured() {
    return { ready: true, missingKeys: [] };
  }

  async generateJoinToken(req: LiveTokenRequest): Promise<LiveTokenResult> {
    const expiresAtEpoch = Math.floor(Date.now() / 1000) + req.ttlSeconds;
    return {
      provider: "hls",
      channelName: req.channelName,
      token: "",
      expiresAtEpoch,
    };
  }
}

export class AgoraLiveAdapter implements LiveStreamProviderAdapter {
  readonly providerName = "agora" as const;

  isConfigured() {
    const missing: string[] = [];
    if (!env.agoraAppId) missing.push("AGORA_APP_ID");
    if (!env.agoraAppCertificate) missing.push("AGORA_APP_CERTIFICATE");
    return { ready: missing.length === 0, missingKeys: missing };
  }

  async generateJoinToken(req: LiveTokenRequest): Promise<LiveTokenResult> {
    const status = this.isConfigured();
    if (!status.ready) {
      throw new Error(`Agora Live not configured. Missing: ${status.missingKeys.join(", ")}`);
    }

    const issuedAt = Math.floor(Date.now() / 1000);
    const expiresAtEpoch = issuedAt + req.ttlSeconds;
    const salt = crypto.randomInt(1, 99999999);
    const payload = JSON.stringify({
      appId: env.agoraAppId,
      channel: req.channelName,
      uid: req.userId,
      role: req.role === "host" ? 1 : 2,
      iat: issuedAt,
      exp: expiresAtEpoch,
      salt,
    });
    const sig = crypto
      .createHmac("sha256", env.agoraAppCertificate)
      .update(payload)
      .digest("base64url");
    // Deployers can swap this helper for official `agora-token` RtcTokenBuilder.buildTokenWithUserAccount
    const token = `007${Buffer.from(payload).toString("base64url")}.${sig}`;

    return {
      provider: "agora",
      channelName: req.channelName,
      token,
      expiresAtEpoch,
      appId: env.agoraAppId,
    };
  }
}

export class ZoomLiveAdapter implements LiveStreamProviderAdapter {
  readonly providerName = "zoom" as const;

  isConfigured() {
    const missing: string[] = [];
    if (!env.zoomSdkKey) missing.push("ZOOM_SDK_KEY");
    if (!env.zoomSdkSecret) missing.push("ZOOM_SDK_SECRET");
    return { ready: missing.length === 0, missingKeys: missing };
  }

  async generateJoinToken(req: LiveTokenRequest): Promise<LiveTokenResult> {
    const status = this.isConfigured();
    if (!status.ready) {
      throw new Error(`Zoom Meeting SDK not configured. Missing: ${status.missingKeys.join(", ")}`);
    }

    const iat = Math.floor(Date.now() / 1000) - 30;
    const exp = iat + req.ttlSeconds;
    const header = Buffer.from(JSON.stringify({ alg: "HS256", typ: "JWT" })).toString("base64url");
    const body = Buffer.from(
      JSON.stringify({
        sdkKey: env.zoomSdkKey,
        mn: req.channelName,
        role: req.role === "host" ? 1 : 0,
        iat,
        exp,
        appKey: env.zoomSdkKey,
        tokenExp: exp,
      })
    ).toString("base64url");
    const sig = crypto
      .createHmac("sha256", env.zoomSdkSecret)
      .update(`${header}.${body}`)
      .digest("base64url");

    return {
      provider: "zoom",
      channelName: req.channelName,
      token: `${header}.${body}.${sig}`,
      expiresAtEpoch: exp,
      appId: env.zoomSdkKey,
    };
  }
}

export function getLiveStreamAdapter(provider?: string): LiveStreamProviderAdapter {
  switch ((provider || env.liveStreamProvider).toLowerCase()) {
    case "agora":
      return new AgoraLiveAdapter();
    case "zoom":
      return new ZoomLiveAdapter();
    default:
      return new HlsLiveAdapter();
  }
}
