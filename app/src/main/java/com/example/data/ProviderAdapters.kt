package com.example.data

import android.content.Context
import com.example.BuildConfig
import com.example.R
import com.example.model.CourseLesson
import com.example.model.LiveClass
import com.google.firebase.Firebase
import com.google.firebase.storage.storage

data class ProviderStatusInfo(
    val providerId: String,
    val displayName: String,
    val category: String = "External Service",
    val clientConfigured: Boolean,
    val statusDetail: String = "",
    val missingClientKeys: List<String>,
    val requiredBackendEnvKeys: List<String>
)

sealed interface LiveSessionResolution {
    data class StreamReady(
        val streamUrl: String,
        val provider: String,
        val token: String?,
        val channelName: String
    ) : LiveSessionResolution

    data class NeedsProviderSetup(
        val providerName: String,
        val message: String
    ) : LiveSessionResolution
}

sealed interface VideoPlaybackResolution {
    data class Ready(
        val playbackUrl: String,
        val provider: String,
        val isSigned: Boolean
    ) : VideoPlaybackResolution

    data class NeedsProviderSetup(
        val providerName: String,
        val message: String
    ) : VideoPlaybackResolution
}

object ProviderAdapterRegistry {

    fun inspectClientStatuses(context: Context? = null): List<ProviderStatusInfo> {
        val rzpKeyOk = BuildConfig.RAZORPAY_KEY_ID.isNotBlank() &&
            !BuildConfig.RAZORPAY_KEY_ID.contains("REPLACE_WITH", ignoreCase = true)
        val backendOk = BuildConfig.PAYMENT_BACKEND_BASE_URL.startsWith("https://") &&
            !BuildConfig.PAYMENT_BACKEND_BASE_URL.contains("your-backend.example.com", ignoreCase = true)
        val agoraOk = BuildConfig.AGORA_APP_ID.isNotBlank() &&
            !BuildConfig.AGORA_APP_ID.contains("REPLACE_WITH", ignoreCase = true)
        val zoomOk = BuildConfig.ZOOM_SDK_KEY.isNotBlank() &&
            !BuildConfig.ZOOM_SDK_KEY.contains("REPLACE_WITH", ignoreCase = true)

        val webClientIdOk = if (context != null) {
            try {
                context.getString(R.string.default_web_client_id).isNotBlank()
            } catch (_: Exception) {
                false
            }
        } else true

        val firestoreDbId = if (context != null) {
            try {
                context.getString(R.string.firestore_database_id)
            } catch (_: Exception) {
                ""
            }
        } else "ai-studio-android-aimclass-5a406eee-fe74-490a-ac8e-69f782ccc664"

        val storageBucket = try {
            Firebase.storage.reference.bucket
        } catch (_: Exception) {
            ""
        }

        val appCheckMode = if (BuildConfig.DEBUG) {
            "Safe Dev Mode (DebugAppCheckProviderFactory)"
        } else {
            "Production Mode (PlayIntegrityAppCheckProviderFactory)"
        }

        return listOf(
            ProviderStatusInfo(
                providerId = "firebase_auth",
                displayName = "Firebase Auth & Google Sign-In",
                category = "Firebase Core",
                clientConfigured = webClientIdOk,
                statusDetail = if (webClientIdOk) "Credential Manager + Password Reset active" else "Missing default_web_client_id in google-services.json",
                missingClientKeys = if (webClientIdOk) emptyList() else listOf("google-services.json -> default_web_client_id"),
                requiredBackendEnvKeys = listOf("Firebase Console -> Enable Google & Email/Password Providers")
            ),
            ProviderStatusInfo(
                providerId = "firestore",
                displayName = "Cloud Firestore Database",
                category = "Firebase Core",
                clientConfigured = firestoreDbId.isNotBlank(),
                statusDetail = "DB ID: ${firestoreDbId.ifBlank { "MISSING" }}",
                missingClientKeys = if (firestoreDbId.isNotBlank()) emptyList() else listOf("firestore_database_id"),
                requiredBackendEnvKeys = listOf("FIREBASE_PROJECT_ID", "FIREBASE_DATABASE_ID")
            ),
            ProviderStatusInfo(
                providerId = "firebase_storage",
                displayName = "Firebase Cloud Storage",
                category = "Firebase Core",
                clientConfigured = storageBucket.isNotBlank(),
                statusDetail = if (storageBucket.isNotBlank()) "Bucket: $storageBucket (Deploy storage.rules)" else "Storage bucket not initialized",
                missingClientKeys = if (storageBucket.isNotBlank()) emptyList() else listOf("Enable Storage in Firebase Console"),
                requiredBackendEnvKeys = listOf("FIREBASE_STORAGE_BUCKET", "Deploy storage.rules")
            ),
            ProviderStatusInfo(
                providerId = "app_check",
                displayName = "Firebase App Check",
                category = "Security",
                clientConfigured = true,
                statusDetail = appCheckMode,
                missingClientKeys = emptyList(),
                requiredBackendEnvKeys = listOf("ENFORCE_APP_CHECK (false in dev, true in prod)", "Play Integrity SHA-256 in Console")
            ),
            ProviderStatusInfo(
                providerId = "fcm",
                displayName = "Firebase Cloud Messaging (FCM)",
                category = "Notifications",
                clientConfigured = true,
                statusDetail = "Channels & topic subscriptions ready (aim_all, aim_live)",
                missingClientKeys = emptyList(),
                requiredBackendEnvKeys = listOf("FIREBASE_PROJECT_ID", "PAYMENT_BACKEND_BASE_URL")
            ),
            ProviderStatusInfo(
                providerId = "backend_api",
                displayName = "Secure Node/TypeScript Backend",
                category = "Backend Server",
                clientConfigured = backendOk,
                statusDetail = if (backendOk) BuildConfig.PAYMENT_BACKEND_BASE_URL else "Placeholder URL active — deploy /backend & set secret",
                missingClientKeys = if (backendOk) emptyList() else listOf("PAYMENT_BACKEND_BASE_URL"),
                requiredBackendEnvKeys = listOf("PORT", "APP_MODE", "ALLOWED_ORIGINS")
            ),
            ProviderStatusInfo(
                providerId = "razorpay",
                displayName = "Razorpay Checkout (${BuildConfig.APP_ENVIRONMENT.uppercase()})",
                category = "Payments",
                clientConfigured = rzpKeyOk && backendOk,
                statusDetail = if (rzpKeyOk && backendOk) "Client Key ID & Backend URL configured" else "Required for paid course checkout & refunds",
                missingClientKeys = buildList {
                    if (!rzpKeyOk) add("RAZORPAY_KEY_ID")
                    if (!backendOk) add("PAYMENT_BACKEND_BASE_URL")
                },
                requiredBackendEnvKeys = listOf("RAZORPAY_KEY_ID", "RAZORPAY_KEY_SECRET", "RAZORPAY_WEBHOOK_SECRET")
            ),
            ProviderStatusInfo(
                providerId = "agora",
                displayName = "Agora Interactive Live",
                category = "Live Streaming",
                clientConfigured = agoraOk && backendOk,
                statusDetail = if (agoraOk && backendOk) "Ready for backend RTC tokens (HLS works without keys)" else "Missing Agora keys (HLS fallback available)",
                missingClientKeys = buildList {
                    if (!agoraOk) add("AGORA_APP_ID")
                    if (!backendOk) add("PAYMENT_BACKEND_BASE_URL")
                },
                requiredBackendEnvKeys = listOf("AGORA_APP_ID", "AGORA_APP_CERTIFICATE")
            ),
            ProviderStatusInfo(
                providerId = "zoom",
                displayName = "Zoom Video SDK",
                category = "Live Streaming",
                clientConfigured = zoomOk && backendOk,
                statusDetail = if (zoomOk && backendOk) "Ready for backend Meeting SDK JWTs" else "Missing Zoom keys (HLS fallback available)",
                missingClientKeys = buildList {
                    if (!zoomOk) add("ZOOM_SDK_KEY")
                    if (!backendOk) add("PAYMENT_BACKEND_BASE_URL")
                },
                requiredBackendEnvKeys = listOf("ZOOM_SDK_KEY", "ZOOM_SDK_SECRET")
            ),
            ProviderStatusInfo(
                providerId = "mux",
                displayName = "Mux Signed Video Hosting",
                category = "Video Hosting",
                clientConfigured = backendOk,
                statusDetail = if (backendOk) "Client reaches backend; verify Mux keys via Health Check" else "Requires deployed backend URL",
                missingClientKeys = if (backendOk) emptyList() else listOf("PAYMENT_BACKEND_BASE_URL"),
                requiredBackendEnvKeys = listOf("MUX_TOKEN_ID", "MUX_TOKEN_SECRET", "MUX_SIGNING_KEY_ID", "MUX_SIGNING_PRIVATE_KEY", "VIDEO_WEBHOOK_SECRET")
            ),
            ProviderStatusInfo(
                providerId = "cloudflare_stream",
                displayName = "Cloudflare Stream",
                category = "Video Hosting",
                clientConfigured = backendOk,
                statusDetail = if (backendOk) "Client reaches backend; verify Cloudflare keys via Health Check" else "Requires deployed backend URL",
                missingClientKeys = if (backendOk) emptyList() else listOf("PAYMENT_BACKEND_BASE_URL"),
                requiredBackendEnvKeys = listOf(
                    "CLOUDFLARE_ACCOUNT_ID",
                    "CLOUDFLARE_API_TOKEN",
                    "CLOUDFLARE_SIGNING_KEY_ID",
                    "CLOUDFLARE_SIGNING_PRIVATE_KEY",
                    "CLOUDFLARE_CUSTOMER_SUBDOMAIN",
                    "VIDEO_WEBHOOK_SECRET"
                )
            )
        )
    }

    suspend fun resolveLiveSession(
        liveClass: LiveClass,
        backendRepository: BackendRepository,
        firebaseIdToken: String
    ): LiveSessionResolution {
        val provider = liveClass.provider.lowercase().ifBlank { "hls" }
        if (provider == "hls") {
            return LiveSessionResolution.StreamReady(
                streamUrl = liveClass.streamUrl,
                provider = "hls",
                token = null,
                channelName = liveClass.channelName.ifBlank { liveClass.id }
            )
        }
        val tokenResp = backendRepository.fetchLiveToken(
            firebaseIdToken = firebaseIdToken,
            liveClassId = liveClass.id,
            provider = provider
        )
        return tokenResp.fold(
            onSuccess = { resp ->
                LiveSessionResolution.StreamReady(
                    streamUrl = resp.streamUrl ?: liveClass.streamUrl,
                    provider = resp.provider,
                    token = resp.token,
                    channelName = resp.channelName
                )
            },
            onFailure = { err ->
                LiveSessionResolution.NeedsProviderSetup(
                    providerName = provider.uppercase(),
                    message = err.localizedMessage ?: "Live provider credentials are not configured on backend."
                )
            }
        )
    }

    suspend fun resolveLessonVideo(
        lesson: CourseLesson,
        backendRepository: BackendRepository,
        firebaseIdToken: String
    ): VideoPlaybackResolution {
        val provider = lesson.videoProvider.lowercase().ifBlank { "direct" }
        if (provider == "direct" || lesson.providerPlaybackId.isBlank()) {
            return VideoPlaybackResolution.Ready(
                playbackUrl = lesson.videoUrl,
                provider = "direct",
                isSigned = false
            )
        }
        val signedResp = backendRepository.getSignedPlaybackUrl(
            firebaseIdToken = firebaseIdToken,
            courseId = lesson.courseId,
            lessonId = lesson.id
        )
        return signedResp.fold(
            onSuccess = { resp ->
                VideoPlaybackResolution.Ready(
                    playbackUrl = resp.playbackUrl,
                    provider = resp.provider,
                    isSigned = true
                )
            },
            onFailure = { err ->
                VideoPlaybackResolution.NeedsProviderSetup(
                    providerName = provider.uppercase(),
                    message = err.localizedMessage ?: "Signed playback requires backend credentials."
                )
            }
        )
    }
}
