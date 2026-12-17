package com.example.data

import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class RazorpayCreateOrderRequest(
    val userId: String,
    val courseIds: List<String>,
    val amountPaise: Long,
    val currency: String = "INR",
    val couponCode: String? = null,
    val receipt: String
)

@JsonClass(generateAdapter = true)
data class RazorpayCreateOrderResponse(
    val orderId: String,
    val razorpayOrderId: String,
    val amountPaise: Long,
    val currency: String,
    val discountInr: Long = 0L,
    val checkoutUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class RazorpayVerifyRequest(
    val userId: String,
    val internalOrderId: String,
    val razorpayOrderId: String,
    val razorpayPaymentId: String,
    val razorpaySignature: String,
    val courseIds: List<String>
)

@JsonClass(generateAdapter = true)
data class RazorpayVerifyResponse(
    val verified: Boolean,
    val message: String,
    val enrollmentIds: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class RazorpayRefundApiRequest(
    val refundRequestId: String? = null,
    val orderId: String,
    val reason: String
)

@JsonClass(generateAdapter = true)
data class RazorpayRefundApiResponse(
    val refunded: Boolean,
    val refundId: String = "",
    val status: String = ""
)

@JsonClass(generateAdapter = true)
data class LiveTokenApiRequest(
    val liveClassId: String,
    val provider: String? = null
)

@JsonClass(generateAdapter = true)
data class LiveTokenApiResponse(
    val provider: String,
    val channelName: String,
    val token: String? = null,
    val appId: String? = null,
    val streamUrl: String? = null,
    val expiresAtEpoch: Long = 0L
)

@JsonClass(generateAdapter = true)
data class VideoUploadUrlRequest(
    val title: String,
    val provider: String
)

@JsonClass(generateAdapter = true)
data class VideoUploadUrlResponse(
    val provider: String,
    val uploadId: String,
    val uploadUrl: String,
    val playbackId: String? = null
)

@JsonClass(generateAdapter = true)
data class SignedPlaybackRequest(
    val courseId: String,
    val lessonId: String
)

@JsonClass(generateAdapter = true)
data class SignedPlaybackResponse(
    val provider: String,
    val playbackUrl: String,
    val expiresAtEpoch: Long = 0L
)

@JsonClass(generateAdapter = true)
data class SimpleMessageResponse(
    val sent: Boolean = false,
    val message: String = "",
    val messageId: String? = null
)

@JsonClass(generateAdapter = true)
data class PasswordResetApiRequest(
    val email: String
)

@JsonClass(generateAdapter = true)
data class PushNotificationApiRequest(
    val topic: String = "aim_all",
    val title: String,
    val body: String,
    val category: String = "announcement"
)

@JsonClass(generateAdapter = true)
data class ProviderHealthEntry(
    val ready: Boolean = false,
    val missingKeys: List<String> = emptyList(),
    val webhookSecretConfigured: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class AdminProvidersMap(
    val razorpay: ProviderHealthEntry = ProviderHealthEntry(),
    val agora: ProviderHealthEntry = ProviderHealthEntry(),
    val zoom: ProviderHealthEntry = ProviderHealthEntry(),
    val mux: ProviderHealthEntry = ProviderHealthEntry(),
    val cloudflare_stream: ProviderHealthEntry = ProviderHealthEntry()
)

@JsonClass(generateAdapter = true)
data class ClaimsSyncResponse(
    val synced: Boolean = false,
    val role: String = "student"
)

@JsonClass(generateAdapter = true)
data class AdminBackendHealthResponse(
    val environment: String = "test",
    val firebaseProjectId: String = "",
    val firebaseDatabaseId: String = "",
    val authReady: Boolean = false,
    val firestoreReady: Boolean = false,
    val appCheckEnforced: Boolean = false,
    val storageBucketConfigured: Boolean = false,
    val fcmReady: Boolean = false,
    val hlsReady: Boolean = true,
    val corsOriginsConfigured: Boolean = false,
    val liveStreamProvider: String = "hls",
    val videoHostingProvider: String = "mux",
    val videoWebhookSecretConfigured: Boolean = false,
    val providers: AdminProvidersMap = AdminProvidersMap()
)

interface BackendApiService {
    @POST("api/payments/razorpay/create-order")
    suspend fun createOrder(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String?,
        @Body request: RazorpayCreateOrderRequest
    ): RazorpayCreateOrderResponse

    @POST("api/payments/razorpay/verify")
    suspend fun verifyPayment(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String?,
        @Body request: RazorpayVerifyRequest
    ): RazorpayVerifyResponse

    @POST("api/payments/razorpay/refund")
    suspend fun executeRefund(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String?,
        @Body request: RazorpayRefundApiRequest
    ): RazorpayRefundApiResponse

    @POST("api/v1/live/token")
    suspend fun fetchLiveToken(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String?,
        @Body request: LiveTokenApiRequest
    ): LiveTokenApiResponse

    @POST("api/v1/videos/upload-url")
    suspend fun createVideoUploadUrl(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String?,
        @Body request: VideoUploadUrlRequest
    ): VideoUploadUrlResponse

    @POST("api/v1/videos/signed-playback")
    suspend fun getSignedPlaybackUrl(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String?,
        @Body request: SignedPlaybackRequest
    ): SignedPlaybackResponse

    @POST("api/v1/auth/send-verification")
    suspend fun sendVerificationLink(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String?
    ): SimpleMessageResponse

    @POST("api/v1/auth/password-reset")
    suspend fun requestPasswordReset(
        @Header("X-Firebase-AppCheck") appCheckToken: String?,
        @Body request: PasswordResetApiRequest
    ): SimpleMessageResponse

    @POST("api/v1/notifications/send")
    suspend fun sendPushNotification(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String?,
        @Body request: PushNotificationApiRequest
    ): SimpleMessageResponse

    @POST("api/v1/auth/sync-claims")
    suspend fun syncClaims(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String?
    ): ClaimsSyncResponse

    @GET("api/v1/admin/health")
    suspend fun getAdminHealth(
        @Header("Authorization") bearerToken: String,
        @Header("X-Firebase-AppCheck") appCheckToken: String?
    ): AdminBackendHealthResponse
}

sealed interface RazorpayInitResult {
    data class BackendNotConfigured(
        val keyIdConfigured: Boolean,
        val backendUrlConfigured: Boolean
    ) : RazorpayInitResult

    data class OrderCreated(
        val orderResponse: RazorpayCreateOrderResponse,
        val keyId: String
    ) : RazorpayInitResult

    data class Failure(val message: String) : RazorpayInitResult
}

open class BackendRepository {
    val razorpayKeyId: String get() = BuildConfig.RAZORPAY_KEY_ID
    val backendBaseUrl: String get() = BuildConfig.PAYMENT_BACKEND_BASE_URL

    fun isKeyIdConfigured(): Boolean =
        razorpayKeyId.isNotBlank() && !razorpayKeyId.contains("REPLACE_WITH", ignoreCase = true)

    fun isBackendConfigured(): Boolean =
        backendBaseUrl.startsWith("https://") &&
            !backendBaseUrl.contains("your-backend.example.com", ignoreCase = true)

    fun isRazorpayClientReady(): Boolean = isKeyIdConfigured() && isBackendConfigured()

    protected suspend fun optionalAppCheckToken(): String? = try {
        Firebase.appCheck.getAppCheckToken(false).await().token
    } catch (_: Exception) {
        null
    }

    protected fun buildApiService(): BackendApiService {
        val normalizedUrl = if (backendBaseUrl.endsWith("/")) backendBaseUrl else "$backendBaseUrl/"
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        return Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(BackendApiService::class.java)
    }

    suspend fun fetchLiveToken(
        firebaseIdToken: String,
        liveClassId: String,
        provider: String?
    ): Result<LiveTokenApiResponse> {
        if (!isBackendConfigured()) {
            return Result.failure(
                IllegalStateException("PAYMENT_BACKEND_BASE_URL is not configured for ${provider?.uppercase() ?: "live"} token generation.")
            )
        }
        return try {
            val resp = buildApiService().fetchLiveToken(
                bearerToken = "Bearer $firebaseIdToken",
                appCheckToken = optionalAppCheckToken(),
                request = LiveTokenApiRequest(liveClassId = liveClassId, provider = provider)
            )
            Result.success(resp)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createVideoUploadUrl(
        firebaseIdToken: String,
        title: String,
        provider: String
    ): Result<VideoUploadUrlResponse> {
        if (!isBackendConfigured()) {
            return Result.failure(
                IllegalStateException("Backend server (PAYMENT_BACKEND_BASE_URL) is not configured for ${provider.uppercase()} direct upload.")
            )
        }
        return try {
            val resp = buildApiService().createVideoUploadUrl(
                bearerToken = "Bearer $firebaseIdToken",
                appCheckToken = optionalAppCheckToken(),
                request = VideoUploadUrlRequest(title = title, provider = provider)
            )
            Result.success(resp)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getSignedPlaybackUrl(
        firebaseIdToken: String,
        courseId: String,
        lessonId: String
    ): Result<SignedPlaybackResponse> {
        if (!isBackendConfigured()) {
            return Result.failure(
                IllegalStateException("Backend server (PAYMENT_BACKEND_BASE_URL) is required for signed Mux/Cloudflare video playback.")
            )
        }
        return try {
            val resp = buildApiService().getSignedPlaybackUrl(
                bearerToken = "Bearer $firebaseIdToken",
                appCheckToken = optionalAppCheckToken(),
                request = SignedPlaybackRequest(courseId = courseId, lessonId = lessonId)
            )
            Result.success(resp)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun executeRefund(
        firebaseIdToken: String,
        refundRequestId: String?,
        orderId: String,
        reason: String
    ): Result<RazorpayRefundApiResponse> {
        if (!isBackendConfigured()) {
            return Result.failure(IllegalStateException("Backend server (PAYMENT_BACKEND_BASE_URL) is not configured for Razorpay refunds."))
        }
        return try {
            val resp = buildApiService().executeRefund(
                bearerToken = "Bearer $firebaseIdToken",
                appCheckToken = optionalAppCheckToken(),
                request = RazorpayRefundApiRequest(
                    refundRequestId = refundRequestId,
                    orderId = orderId,
                    reason = reason
                )
            )
            Result.success(resp)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendPushNotification(
        firebaseIdToken: String,
        topic: String,
        title: String,
        body: String,
        category: String = "announcement"
    ): Result<SimpleMessageResponse> {
        if (!isBackendConfigured()) {
            return Result.failure(IllegalStateException("Backend server (PAYMENT_BACKEND_BASE_URL) is not configured for FCM push dispatch."))
        }
        return try {
            val resp = buildApiService().sendPushNotification(
                bearerToken = "Bearer $firebaseIdToken",
                appCheckToken = optionalAppCheckToken(),
                request = PushNotificationApiRequest(topic, title, body, category)
            )
            Result.success(resp)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncRoleClaims(firebaseIdToken: String): Result<ClaimsSyncResponse> {
        if (!isBackendConfigured()) {
            return Result.failure(IllegalStateException("Backend server (PAYMENT_BACKEND_BASE_URL) is not configured."))
        }
        return try {
            val resp = buildApiService().syncClaims("Bearer $firebaseIdToken", optionalAppCheckToken())
            Result.success(resp)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getAdminBackendHealth(firebaseIdToken: String): Result<AdminBackendHealthResponse> {
        if (!isBackendConfigured()) {
            return Result.failure(IllegalStateException("PAYMENT_BACKEND_BASE_URL not configured in AI Studio Secrets."))
        }
        return try {
            val resp = buildApiService().getAdminHealth("Bearer $firebaseIdToken", optionalAppCheckToken())
            Result.success(resp)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

class PaymentRepository : BackendRepository() {

    fun isFullyConfigured(): Boolean = isRazorpayClientReady()

    suspend fun initiateOrder(
        firebaseIdToken: String,
        userId: String,
        courseIds: List<String>,
        amountInr: Long,
        couponCode: String? = null,
        receipt: String
    ): RazorpayInitResult {
        if (!isFullyConfigured()) {
            return RazorpayInitResult.BackendNotConfigured(
                keyIdConfigured = isKeyIdConfigured(),
                backendUrlConfigured = isBackendConfigured()
            )
        }
        return try {
            val api = buildApiService()
            val response = api.createOrder(
                bearerToken = "Bearer $firebaseIdToken",
                appCheckToken = optionalAppCheckToken(),
                request = RazorpayCreateOrderRequest(
                    userId = userId,
                    courseIds = courseIds,
                    amountPaise = amountInr * 100L,
                    couponCode = couponCode?.trim()?.uppercase()?.takeIf { it.isNotBlank() },
                    receipt = receipt
                )
            )
            RazorpayInitResult.OrderCreated(orderResponse = response, keyId = razorpayKeyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RazorpayInitResult.Failure(
                e.localizedMessage ?: "Failed to create verified Razorpay order from payment backend"
            )
        }
    }

    suspend fun verifyOrderPayment(
        firebaseIdToken: String,
        request: RazorpayVerifyRequest
    ): Result<RazorpayVerifyResponse> {
        if (!isFullyConfigured()) {
            return Result.failure(IllegalStateException("Payment backend is not configured."))
        }
        return try {
            val api = buildApiService()
            val response = api.verifyPayment(
                bearerToken = "Bearer $firebaseIdToken",
                appCheckToken = optionalAppCheckToken(),
                request = request
            )
            if (response.verified) Result.success(response)
            else Result.failure(IllegalStateException(response.message))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
