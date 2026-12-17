package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val wireValue: String, val labelEn: String, val labelHi: String) {
    STUDENT("student", "Student", "छात्र"),
    TEACHER("teacher", "Teacher", "शिक्षक"),
    SUPER_ADMIN("super_admin", "Super Admin", "सुपर एडमिन");

    companion object {
        fun fromWire(raw: String?): UserRole =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: STUDENT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String? = null,
    val role: String = "student",
    val targetExam: String = "JEE",
    val preferredLanguage: String = "en",
    val photoUrl: String? = null,
    val totalPoints: Long = 0L,
    val streakDays: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromWire(role)
}

@Keep
@IgnoreExtraProperties
data class TeacherRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val subject: String = "",
    val qualification: String = "",
    val experienceYears: Long = 0L,
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Course(
    @DocumentId val id: String = "",
    val title: String = "",
    val titleHi: String = "",
    val subtitle: String = "",
    val category: String = "JEE",
    val batchName: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val priceInr: Long = 0L,
    val originalPriceInr: Long = 0L,
    val freeCourse: Boolean = false,
    val published: Boolean = true,
    val language: String = "EN+HI",
    val durationLabel: String = "6 Months",
    val rating: Double = 4.8,
    val enrolledCount: Long = 0L,
    val thumbnailType: String = "hero",
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CourseLesson(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val teacherId: String = "",
    val chapterNumber: Long = 1L,
    val chapterTitle: String = "",
    val title: String = "",
    val lessonType: String = "video", // "video", "pdf_note", "dpp"
    val videoUrl: String = "",
    val pdfUrl: String = "",
    val durationMinutes: Long = 0L,
    val freePreview: Boolean = false,
    val published: Boolean = true,
    val videoProvider: String = "direct", // "direct", "mux", "cloudflare_stream"
    val providerPlaybackId: String = "",
    val processingStatus: String = "ready", // "ready", "processing", "awaiting_upload"
    val storagePath: String = "",
    val fileSizeBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveClass(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val title: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val scheduledAtLabel: String = "",
    val streamUrl: String = "",
    val status: String = "live", // "live", "upcoming", "ended"
    val provider: String = "hls", // "hls", "agora", "zoom"
    val channelName: String = "",
    val recordingUrl: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OnlineTest(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val title: String = "",
    val category: String = "JEE",
    val testType: String = "mock_series", // "mcq_practice", "mock_series", "dpp_quiz"
    val teacherId: String = "",
    val durationMinutes: Long = 30L,
    val totalMarks: Long = 40L,
    val questionCount: Long = 0L,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestQuestion(
    @DocumentId val id: String = "",
    val testId: String = "",
    val teacherId: String = "",
    val questionNumber: Long = 1L,
    val prompt: String = "",
    val optionA: String = "",
    val optionB: String = "",
    val optionC: String = "",
    val optionD: String = "",
    val correctIndex: Long = 0L,
    val marks: Long = 4L,
    val negativeMarks: Double = 1.0,
    val explanation: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val options: List<String> get() = listOf(optionA, optionB, optionC, optionD)
}

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val batchName: String = "",
    val priceInr: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WishlistItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val batchName: String = "",
    val priceInr: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseId: String = "",
    val lessonId: String = "",
    val positionSeconds: Long = 0L,
    val durationSeconds: Long = 0L,
    val completed: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FcmTokenRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val token: String = "",
    val platform: String = "android",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Enrollment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val batchName: String = "",
    val paymentStatus: String = "FREE",
    val orderId: String = "",
    val amountPaidInr: Long = 0L,
    val completedLessonIds: List<String> = emptyList(),
    val progressPercent: Long = 0L,
    val certificateIssued: Boolean = false,
    val certificateCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PurchaseOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseIds: List<String> = emptyList(),
    val courseTitles: List<String> = emptyList(),
    val amountInr: Long = 0L,
    val couponCode: String = "",
    val discountInr: Long = 0L,
    val environment: String = "test",
    val razorpayOrderId: String = "",
    val razorpayPaymentId: String = "",
    val status: String = "CREATED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CourseBundle(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val courseIds: List<String> = emptyList(),
    val courseTitles: List<String> = emptyList(),
    val priceInr: Long = 0L,
    val originalPriceInr: Long = 0L,
    val teacherId: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CouponCode(
    @DocumentId val id: String = "",
    val code: String = "",
    val discountPercent: Long = 10L,
    val maxDiscountInr: Long = 500L,
    val minOrderInr: Long = 0L,
    val active: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Assignment(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val title: String = "",
    val instructions: String = "",
    val attachmentUrl: String = "",
    val dueDateLabel: String = "",
    val maxMarks: Long = 50L,
    val teacherId: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AssignmentSubmission(
    @DocumentId val id: String = "",
    val assignmentId: String = "",
    val userId: String = "",
    val studentName: String = "",
    val fileUrl: String = "",
    val notes: String = "",
    val status: String = "submitted", // "submitted", "graded"
    val score: Long = 0L,
    val feedback: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveAttendance(
    @DocumentId val id: String = "",
    val userId: String = "",
    val liveClassId: String = "",
    val studentName: String = "",
    val role: String = "audience",
    @ServerTimestamp val joinedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RefundRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderId: String = "",
    val razorpayOrderId: String = "",
    val amountInr: Long = 0L,
    val reason: String = "",
    val status: String = "REQUESTED", // "REQUESTED", "APPROVED", "PROCESSED", "REJECTED"
    val refundReferenceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IntegrationConfig(
    @DocumentId val id: String = "",
    val providerId: String = "",
    val enabled: Boolean = false,
    val providerName: String = "",
    val environmentMode: String = "test", // "test", "live"
    val notes: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorRole: String = "student",
    val action: String = "",
    val targetPath: String = "",
    val summary: String = "",
    val status: String = "success",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ErrorLog(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val source: String = "",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val testId: String = "",
    val testTitle: String = "",
    val score: Double = 0.0,
    val totalMarks: Long = 0L,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val unansweredCount: Long = 0L,
    val accuracyPercent: Long = 0L,
    val timeTakenSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudentRanking(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val targetExam: String = "JEE",
    val totalPoints: Long = 0L,
    val testsCompleted: Long = 0L,
    val bestAccuracy: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DoubtTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val subject: String = "",
    val question: String = "",
    val replyText: String = "",
    val repliedByName: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val audience: String = "all",
    val priority: String = "normal",
    val authorId: String = "",
    val authorName: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

fun serverTimestampMapOf(vararg pairs: Pair<String, Any?>): Map<String, Any> =
    pairs.mapNotNull { (k, v) -> if (v != null) k to v else null }.toMap() +
        mapOf("updatedAt" to FieldValue.serverTimestamp())

