import { initializeApp, applicationDefault, getApps } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getAppCheck } from "firebase-admin/app-check";
import { getFirestore, FieldValue } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { env } from "./env";

const app =
  getApps().length > 0
    ? getApps()[0]
    : initializeApp({
        credential: applicationDefault(),
        projectId: env.firebaseProjectId,
        storageBucket: env.firebaseStorageBucket || undefined,
      });

export const adminAuth = getAuth(app);
export const adminAppCheck = getAppCheck(app);
export const adminDb = getFirestore(app, env.firebaseDatabaseId);
export const adminMessaging = getMessaging(app);
export { FieldValue };
