package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AimRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String? = null): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // ---- USER PROFILE & ROLE MANAGEMENT ----

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .logFirestoreErrors(OperationType.GET, docRef.path, uid)
        )
    }

    suspend fun createOrUpdateStudentProfile(
        name: String,
        email: String,
        phone: String?,
        targetExam: String,
        preferredLanguage: String,
        isSuperAdminEmail: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val initialRole = if (isSuperAdminEmail) "super_admin" else "student"
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "name" to name.trim().take(80).ifBlank { "Learner" },
                    "email" to email.trim().take(120),
                    "role" to initialRole,
                    "targetExam" to targetExam.trim().take(40).ifBlank { "JEE" },
                    "preferredLanguage" to if (preferredLanguage == "hi") "hi" else "en",
                    "totalPoints" to 50L,
                    "streakDays" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                phone?.trim()?.take(20)?.takeIf { it.isNotBlank() }?.let { payload["phone"] = it }
                docRef.set(payload).await()

                // Also initialize PII-free ranking record
                db.collection("rankings").document(uid).set(
                    mapOf(
                        "userId" to uid,
                        "studentName" to name.trim().take(80).ifBlank { "Learner" },
                        "targetExam" to targetExam.trim().take(40).ifBlank { "JEE" },
                        "totalPoints" to 50L,
                        "testsCompleted" to 0L,
                        "bestAccuracy" to 0L,
                        "active" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "name" to name.trim().take(80).ifBlank { "Learner" },
                    "targetExam" to targetExam.trim().take(40).ifBlank { "JEE" },
                    "preferredLanguage" to if (preferredLanguage == "hi") "hi" else "en",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val cleanPhone = phone?.trim()?.take(20)
                if (!cleanPhone.isNullOrBlank()) {
                    updateMap["phone"] = cleanPhone
                }
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLanguage(languageCode: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val docRef = db.collection("users").document(uid)
            if (docRef.get().await().exists()) {
                docRef.update(
                    mapOf(
                        "preferredLanguage" to if (languageCode == "hi") "hi" else "en",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    // ---- TEACHER REQUESTS & ADMIN ROLE CONTROLS ----

    fun observeMyTeacherRequest(userId: String): Flow<TeacherRequest?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("teacher_requests").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(TeacherRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .logFirestoreErrors(OperationType.GET, docRef.path, uid)
        )
    }

    suspend fun submitTeacherRequest(
        name: String,
        email: String,
        subject: String,
        qualification: String,
        experienceYears: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "teacher_requests/$uid"
        return try {
            db.collection("teacher_requests").document(uid).set(
                mapOf(
                    "userId" to uid,
                    "name" to name.trim().take(80),
                    "email" to email.trim().take(120),
                    "subject" to subject.trim().take(80),
                    "qualification" to qualification.trim().take(120),
                    "experienceYears" to experienceYears.coerceIn(0L, 60L),
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAllTeacherRequests(): Flow<List<TeacherRequest>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("teacher_requests")
                .snapshots()
                .map { it.toObjects(TeacherRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "teacher_requests", uid)
        )
    }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { it.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "users", uid)
        )
    }

    suspend fun approveTeacherRequest(req: TeacherRequest): Result<Unit> {
        val adminUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        return try {
            val batch = db.batch()
            batch.set(
                db.collection("teachers").document(req.userId),
                mapOf(
                    "userId" to req.userId,
                    "email" to req.email,
                    "grantedBy" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("teacher_requests").document(req.id.ifBlank { req.userId }),
                mapOf(
                    "status" to "approved",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val userDoc = db.collection("users").document(req.userId).get().await()
            if (userDoc.exists()) {
                batch.update(
                    db.collection("users").document(req.userId),
                    mapOf("role" to "teacher", "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "teacher_requests/${req.userId}")
            Result.failure(e)
        }
    }

    suspend fun rejectTeacherRequest(req: TeacherRequest): Result<Unit> {
        return try {
            requireUserId()
            db.collection("teacher_requests").document(req.id.ifBlank { req.userId }).update(
                mapOf("status" to "rejected", "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "teacher_requests/${req.userId}")
            Result.failure(e)
        }
    }

    suspend fun grantRoleToUser(targetUser: UserProfile, newRole: UserRole): Result<Unit> {
        val adminUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("users").document(targetUser.userId),
                mapOf("role" to newRole.wireValue, "updatedAt" to FieldValue.serverTimestamp())
            )
            when (newRole) {
                UserRole.TEACHER -> {
                    batch.set(
                        db.collection("teachers").document(targetUser.userId),
                        mapOf(
                            "userId" to targetUser.userId,
                            "email" to targetUser.email,
                            "grantedBy" to adminUid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.delete(db.collection("admins").document(targetUser.userId))
                }
                UserRole.SUPER_ADMIN -> {
                    batch.set(
                        db.collection("admins").document(targetUser.userId),
                        mapOf(
                            "userId" to targetUser.userId,
                            "email" to targetUser.email,
                            "grantedBy" to adminUid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                UserRole.STUDENT -> {
                    batch.delete(db.collection("teachers").document(targetUser.userId))
                    batch.delete(db.collection("admins").document(targetUser.userId))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${targetUser.userId}")
            Result.failure(e)
        }
    }

    // ---- COURSES & LESSONS ----

    fun observePublishedCourses(): Flow<List<Course>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("courses")
                .whereEqualTo("published", true)
                .snapshots()
                .map { it.toObjects(Course::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "courses", uid)
        )
    }

    fun observeCourseLessons(courseId: String): Flow<List<CourseLesson>> = flow {
        val uid = requireUserId()
        val path = "courses/$courseId/lessons"
        emitAll(
            db.collection("courses").document(courseId).collection("lessons")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CourseLesson::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.chapterNumber }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun createCourse(
        title: String,
        titleHi: String,
        subtitle: String,
        category: String,
        batchName: String,
        teacherName: String,
        priceInr: Long,
        originalPriceInr: Long,
        language: String,
        durationLabel: String,
        description: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("courses").document()
        return try {
            val isFree = priceInr <= 0L
            val safeTitle = title.trim().ifBlank { "Untitled Course" }.take(120)
            val safeSubtitle = subtitle.trim().ifBlank { safeTitle }.take(200)
            val safeTeacher = teacherName.trim().let { if (it.length < 2) "AIM Faculty" else it }.take(80)
            docRef.set(
                mapOf(
                    "title" to safeTitle,
                    "titleHi" to titleHi.trim().ifBlank { safeTitle }.take(120),
                    "subtitle" to safeSubtitle,
                    "category" to category.trim().ifBlank { "JEE" }.take(40),
                    "batchName" to batchName.trim().ifBlank { "AIM Batch" }.take(80),
                    "teacherId" to uid,
                    "teacherName" to safeTeacher,
                    "priceInr" to priceInr.coerceAtLeast(0L),
                    "originalPriceInr" to originalPriceInr.coerceAtLeast(priceInr),
                    "freeCourse" to isFree,
                    "published" to true,
                    "language" to language.trim().ifBlank { "EN+HI" }.take(20),
                    "durationLabel" to durationLabel.trim().ifBlank { "6 Months" }.take(40),
                    "rating" to 4.9,
                    "enrolledCount" to 0L,
                    "thumbnailType" to if (isFree) "classroom" else "hero",
                    "description" to description.trim().ifBlank { safeSubtitle }.take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addLessonToCourse(
        courseId: String,
        chapterNumber: Long,
        chapterTitle: String,
        title: String,
        lessonType: String,
        videoUrl: String,
        pdfUrl: String,
        durationMinutes: Long,
        freePreview: Boolean,
        videoProvider: String = "direct",
        providerPlaybackId: String = "",
        processingStatus: String = "ready",
        storagePath: String = "",
        fileSizeBytes: Long = 0L
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("courses").document(courseId).collection("lessons").document()
        return try {
            docRef.set(
                mapOf(
                    "courseId" to courseId,
                    "teacherId" to uid,
                    "chapterNumber" to chapterNumber.coerceIn(1L, 200L),
                    "chapterTitle" to chapterTitle.trim().take(120),
                    "title" to title.trim().take(140),
                    "lessonType" to lessonType,
                    "videoUrl" to videoUrl.trim().take(500),
                    "pdfUrl" to pdfUrl.trim().take(500),
                    "durationMinutes" to durationMinutes.coerceIn(0L, 600L),
                    "freePreview" to freePreview,
                    "published" to true,
                    "videoProvider" to videoProvider.ifBlank { "direct" },
                    "providerPlaybackId" to providerPlaybackId.trim().take(200),
                    "processingStatus" to processingStatus.ifBlank { "ready" },
                    "storagePath" to storagePath.trim().take(300),
                    "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // ---- LIVE CLASSES ----

    fun observeLiveClasses(): Flow<List<LiveClass>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("live_classes")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveClass::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.status == "live" }
                }
                .logFirestoreErrors(OperationType.LIST, "live_classes", uid)
        )
    }

    suspend fun scheduleLiveClass(
        courseId: String,
        courseTitle: String,
        title: String,
        teacherName: String,
        scheduledAtLabel: String,
        streamUrl: String,
        status: String,
        provider: String = "hls",
        channelName: String = "",
        recordingUrl: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("live_classes").document()
        return try {
            val safeTeacher = teacherName.trim().let { if (it.length < 2) "AIM Faculty" else it }.take(80)
            docRef.set(
                mapOf(
                    "courseId" to courseId.ifBlank { "general" },
                    "courseTitle" to courseTitle.trim().ifBlank { "AIM Live Session" }.take(120),
                    "title" to title.trim().ifBlank { "Live Class" }.take(140),
                    "teacherId" to uid,
                    "teacherName" to safeTeacher,
                    "scheduledAtLabel" to scheduledAtLabel.trim().ifBlank { "Live Now" }.take(60),
                    "streamUrl" to streamUrl.trim().ifBlank { "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8" }.take(500),
                    "status" to status,
                    "provider" to provider.ifBlank { "hls" },
                    "channelName" to channelName.trim().ifBlank { "aim_${docRef.id.take(8)}" }.take(128),
                    "recordingUrl" to recordingUrl.trim().take(500),
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordLiveAttendance(
        liveClassId: String,
        studentName: String,
        sessionRole: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("live_classes").document(liveClassId)
            .collection("attendance").document(uid)
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "liveClassId" to liveClassId,
                    "studentName" to studentName.trim().ifBlank { "Learner" }.take(80),
                    "role" to if (sessionRole == "host") "host" else "audience",
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // ---- CART, FREE ENROLLMENTS, ORDERS, PROGRESS & CERTIFICATES ----

    fun observeCart(userId: String): Flow<List<CartItem>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/cart"
        emitAll(
            db.collection("users").document(userId).collection("cart")
                .snapshots()
                .map { it.toObjects(CartItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun addToCart(course: Course): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("users").document(uid).collection("cart").document(course.id)
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "courseId" to course.id,
                    "courseTitle" to course.title.take(120),
                    "batchName" to course.batchName.take(80),
                    "priceInr" to course.priceInr,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun removeFromCart(courseId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("users").document(uid).collection("cart").document(courseId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeEnrollments(userId: String): Flow<List<Enrollment>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/enrollments"
        emitAll(
            db.collection("users").document(userId).collection("enrollments")
                .snapshots()
                .map { it.toObjects(Enrollment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun enrollFreeCourse(course: Course): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        if (course.priceInr > 0L) {
            return Result.failure(IllegalStateException("Paid courses require Razorpay backend verification."))
        }
        val enrollRef = db.collection("users").document(uid).collection("enrollments").document(course.id)
        val orderRef = db.collection("orders").document()
        return try {
            val batch = db.batch()
            batch.set(
                enrollRef,
                mapOf(
                    "userId" to uid,
                    "courseId" to course.id,
                    "courseTitle" to course.title.take(120),
                    "batchName" to course.batchName.take(80),
                    "paymentStatus" to "FREE",
                    "orderId" to orderRef.id,
                    "amountPaidInr" to 0L,
                    "completedLessonIds" to emptyList<String>(),
                    "progressPercent" to 0L,
                    "certificateIssued" to false,
                    "certificateCode" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                orderRef,
                mapOf(
                    "userId" to uid,
                    "courseIds" to listOf(course.id),
                    "courseTitles" to listOf(course.title.take(120)),
                    "amountInr" to 0L,
                    "razorpayOrderId" to "FREE_${orderRef.id.take(12)}",
                    "razorpayPaymentId" to "",
                    "status" to "FREE_ENROLLED",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(db.collection("users").document(uid).collection("cart").document(course.id))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, enrollRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordPendingPaidOrder(
        cartItems: List<CartItem>,
        totalAmountInr: Long,
        razorpayOrderId: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val orderRef = db.collection("orders").document()
        return try {
            orderRef.set(
                mapOf(
                    "userId" to uid,
                    "courseIds" to cartItems.map { it.courseId },
                    "courseTitles" to cartItems.map { it.courseTitle },
                    "amountInr" to totalAmountInr,
                    "razorpayOrderId" to razorpayOrderId,
                    "razorpayPaymentId" to "",
                    "status" to "CREATED",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(orderRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, orderRef.path)
            Result.failure(e)
        }
    }

    suspend fun markLessonCompleted(
        courseId: String,
        lessonId: String,
        totalLessonsInCourse: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("users").document(uid).collection("enrollments").document(courseId)
        return try {
            val snap = docRef.get().await()
            val enrollment = snap.toObject(Enrollment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Enroll in this course first to save progress."))
            val updatedSet = (enrollment.completedLessonIds + lessonId).distinct().take(200)
            val denom = totalLessonsInCourse.coerceAtLeast(updatedSet.size).coerceAtLeast(1)
            val percent = ((updatedSet.size * 100L) / denom).coerceIn(0L, 100L)
            val shouldIssueCert = percent >= 100L
            val certCode = if (shouldIssueCert && enrollment.certificateCode.isBlank()) {
                "AIM-${courseId.take(4).uppercase()}-${UUID.randomUUID().toString().take(6).uppercase()}"
            } else {
                enrollment.certificateCode
            }
            docRef.update(
                mapOf(
                    "completedLessonIds" to updatedSet,
                    "progressPercent" to percent,
                    "certificateIssued" to (enrollment.certificateIssued || shouldIssueCert),
                    "certificateCode" to certCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeOrders(userId: String, isAdmin: Boolean): Flow<List<PurchaseOrder>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("orders")
        } else {
            db.collection("orders").whereEqualTo("userId", userId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(PurchaseOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "orders", uid)
        )
    }

    // ---- ONLINE MCQ TESTS, MOCK SERIES, RESULTS & RANKINGS ----

    fun observeTests(): Flow<List<OnlineTest>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("tests")
                .whereEqualTo("published", true)
                .snapshots()
                .map { it.toObjects(OnlineTest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "tests", uid)
        )
    }

    fun observeTestQuestions(testId: String): Flow<List<TestQuestion>> = flow {
        val uid = requireUserId()
        val path = "tests/$testId/questions"
        emitAll(
            db.collection("tests").document(testId).collection("questions")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TestQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.questionNumber }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun createTestWithQuestions(
        courseId: String,
        title: String,
        category: String,
        testType: String,
        durationMinutes: Long,
        questions: List<TestQuestion>
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val testRef = db.collection("tests").document()
        return try {
            val totalMarks = questions.sumOf { it.marks }.coerceAtLeast(1L)
            val batch = db.batch()
            batch.set(
                testRef,
                mapOf(
                    "courseId" to courseId,
                    "title" to title.trim().take(140),
                    "category" to category.trim().take(60),
                    "testType" to testType,
                    "teacherId" to uid,
                    "durationMinutes" to durationMinutes.coerceIn(1L, 360L),
                    "totalMarks" to totalMarks,
                    "questionCount" to questions.size.toLong(),
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            questions.forEachIndexed { index, q ->
                val qRef = testRef.collection("questions").document()
                batch.set(
                    qRef,
                    mapOf(
                        "testId" to testRef.id,
                        "teacherId" to uid,
                        "questionNumber" to (index + 1).toLong(),
                        "prompt" to q.prompt.trim().take(600),
                        "optionA" to q.optionA.trim().take(250),
                        "optionB" to q.optionB.trim().take(250),
                        "optionC" to q.optionC.trim().take(250),
                        "optionD" to q.optionD.trim().take(250),
                        "correctIndex" to q.correctIndex.coerceIn(0L, 3L),
                        "marks" to q.marks.coerceIn(1L, 20L),
                        "negativeMarks" to q.negativeMarks.coerceIn(0.0, 10.0),
                        "explanation" to q.explanation.trim().take(600),
                        "published" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(testRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, testRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitTestAttempt(
        studentName: String,
        targetExam: String,
        test: OnlineTest,
        questions: List<TestQuestion>,
        selectedAnswers: Map<String, Int>,
        timeTakenSeconds: Long
    ): Result<TestAttempt> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        var correct = 0L
        var wrong = 0L
        var unanswered = 0L
        var score = 0.0

        for (q in questions) {
            val chosen = selectedAnswers[q.id]
            if (chosen == null) {
                unanswered++
            } else if (chosen.toLong() == q.correctIndex) {
                correct++
                score += q.marks.toDouble()
            } else {
                wrong++
                score -= q.negativeMarks
            }
        }
        val attempted = correct + wrong
        val accuracy = if (attempted > 0L) ((correct * 100L) / attempted).coerceIn(0L, 100L) else 0L
        val attemptRef = db.collection("test_attempts").document()

        return try {
            attemptRef.set(
                mapOf(
                    "userId" to uid,
                    "studentName" to studentName.take(80),
                    "testId" to test.id,
                    "testTitle" to test.title.take(140),
                    "score" to score,
                    "totalMarks" to test.totalMarks.coerceAtLeast(1L),
                    "correctCount" to correct,
                    "wrongCount" to wrong,
                    "unansweredCount" to unanswered,
                    "accuracyPercent" to accuracy,
                    "timeTakenSeconds" to timeTakenSeconds.coerceIn(0L, 36000L),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Update leaderboard ranking & user points
            val rankRef = db.collection("rankings").document(uid)
            val currentRank = rankRef.get().await().toObject(StudentRanking::class.java)
            val earnedPoints = score.toLong().coerceAtLeast(5L)
            val newPoints = (currentRank?.totalPoints ?: 0L) + earnedPoints
            val newCompleted = (currentRank?.testsCompleted ?: 0L) + 1L
            val newBestAcc = maxOf(currentRank?.bestAccuracy ?: 0L, accuracy)
            rankRef.set(
                mapOf(
                    "userId" to uid,
                    "studentName" to studentName.take(80),
                    "targetExam" to targetExam.take(40),
                    "totalPoints" to newPoints,
                    "testsCompleted" to newCompleted,
                    "bestAccuracy" to newBestAcc,
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()

            val userRef = db.collection("users").document(uid)
            if (userRef.get().await().exists()) {
                userRef.update(
                    mapOf(
                        "totalPoints" to FieldValue.increment(earnedPoints),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(
                TestAttempt(
                    id = attemptRef.id,
                    userId = uid,
                    studentName = studentName,
                    testId = test.id,
                    testTitle = test.title,
                    score = score,
                    totalMarks = test.totalMarks,
                    correctCount = correct,
                    wrongCount = wrong,
                    unansweredCount = unanswered,
                    accuracyPercent = accuracy,
                    timeTakenSeconds = timeTakenSeconds
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, attemptRef.path)
            Result.failure(e)
        }
    }

    fun observeMyTestAttempts(userId: String): Flow<List<TestAttempt>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("test_attempts")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TestAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "test_attempts", uid)
        )
    }

    fun observeLeaderboard(): Flow<List<StudentRanking>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("rankings")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudentRanking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.totalPoints }
                }
                .logFirestoreErrors(OperationType.LIST, "rankings", uid)
        )
    }

    // ---- DOUBTS & ANNOUNCEMENTS ----

    fun observeDoubts(userId: String, isStaff: Boolean): Flow<List<DoubtTicket>> = flow {
        val uid = requireUserId()
        val query = if (isStaff) {
            db.collection("doubts")
        } else {
            db.collection("doubts").whereEqualTo("userId", userId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(DoubtTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "doubts", uid)
        )
    }

    suspend fun submitDoubt(
        studentName: String,
        courseId: String,
        courseTitle: String,
        subject: String,
        question: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("doubts").document()
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "studentName" to studentName.trim().take(80),
                    "courseId" to courseId.ifBlank { "general" },
                    "courseTitle" to courseTitle.ifBlank { "General Doubt" }.take(120),
                    "subject" to subject.trim().take(100),
                    "question" to question.trim().take(1000),
                    "replyText" to "",
                    "repliedByName" to "",
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun resolveDoubt(doubtId: String, replyText: String, educatorName: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("doubts").document(doubtId).update(
                mapOf(
                    "replyText" to replyText.trim().take(1500),
                    "repliedByName" to educatorName.trim().take(80),
                    "status" to "resolved",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "doubts/$doubtId")
            Result.failure(e)
        }
    }

    fun observeAnnouncements(): Flow<List<Announcement>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("announcements")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "announcements", uid)
        )
    }

    suspend fun publishAnnouncement(
        title: String,
        message: String,
        audience: String,
        priority: String,
        authorName: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("announcements").document()
        return try {
            docRef.set(
                mapOf(
                    "title" to title.trim().take(120),
                    "message" to message.trim().take(600),
                    "audience" to audience,
                    "priority" to priority,
                    "authorId" to uid,
                    "authorName" to authorName.trim().take(80),
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // ---- INITIAL ACADEMY CURRICULUM SEEDER (Admin / Teacher only) ----

    suspend fun seedStarterCurriculumIfEmpty(authorName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val safeAuthor = authorName.trim().let { if (it.length < 2) "AIM Academic Team" else it }.take(80)
        return try {
            val existingCourses = db.collection("courses").whereEqualTo("published", true).limit(1).get().await()
            if (!existingCourses.isEmpty) {
                return Result.success(Unit)
            }

            val sampleVideoHls = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8"
            val sampleVideoMp4 = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
            val samplePdf = "https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf"

            val courses = listOf(
                mapOf(
                    "id" to "aim_jee_aarambh_free",
                    "title" to "Aarambh JEE & Foundation Physics",
                    "titleHi" to "आरंभ JEE और फाउंडेशन भौतिकी",
                    "subtitle" to "Free NCERT + Rotational Mechanics Starter Batch",
                    "category" to "JEE",
                    "batchName" to "Aarambh 2027",
                    "priceInr" to 0L,
                    "originalPriceInr" to 1999L,
                    "freeCourse" to true,
                    "language" to "EN+HI",
                    "durationLabel" to "6 Months",
                    "rating" to 4.9,
                    "enrolledCount" to 14820L,
                    "thumbnailType" to "classroom",
                    "description" to "Master kinematics, laws of motion, and electrostatics with chapter-wise HD lectures, bilingual PDF notes, and Daily Practice Problems (DPP)."
                ),
                mapOf(
                    "id" to "aim_library_ssc_free",
                    "title" to "AIM Digital Library: GS & Reasoning",
                    "titleHi" to "AIM डिजिटल लाइब्रेरी: सामान्य अध्ययन व रीजनिंग",
                    "subtitle" to "Free SSC CGL, CHSL & State Exam E-Library",
                    "category" to "SSC",
                    "batchName" to "Brahmastra Free",
                    "priceInr" to 0L,
                    "originalPriceInr" to 999L,
                    "freeCourse" to true,
                    "language" to "HI+EN",
                    "durationLabel" to "4 Months",
                    "rating" to 4.8,
                    "enrolledCount" to 21340L,
                    "thumbnailType" to "library",
                    "description" to "Curated Indian Polity, Modern History, Static GK PDF compilations, and daily quantitative aptitude practice sheets."
                ),
                mapOf(
                    "id" to "aim_lakshya_jee_2027",
                    "title" to "Lakshya JEE Main & Advanced 2027",
                    "titleHi" to "लक्ष्य JEE मेन्स व एडवांस्ड 2027",
                    "subtitle" to "Complete PCM Live + Recorded + Test Series",
                    "category" to "JEE",
                    "batchName" to "Lakshya Pro",
                    "priceInr" to 2499L,
                    "originalPriceInr" to 5999L,
                    "freeCourse" to false,
                    "language" to "EN+HI",
                    "durationLabel" to "12 Months",
                    "rating" to 4.9,
                    "enrolledCount" to 8940L,
                    "thumbnailType" to "hero",
                    "description" to "Daily live classes, full chapter-wise video library, handwritten topper PDF notes, DPPs, and 25+ All-India Mock Tests."
                ),
                mapOf(
                    "id" to "aim_sankalp_neet_2027",
                    "title" to "Sankalp NEET UG Biology & Chemistry",
                    "titleHi" to "संकल्प NEET UG जीवविज्ञान व रसायन",
                    "subtitle" to "NCERT Line-by-Line Mastery + Mock Series",
                    "category" to "NEET",
                    "batchName" to "Sankalp 2027",
                    "priceInr" to 2999L,
                    "originalPriceInr" to 6499L,
                    "freeCourse" to false,
                    "language" to "EN+HI",
                    "durationLabel" to "12 Months",
                    "rating" to 4.9,
                    "enrolledCount" to 11200L,
                    "thumbnailType" to "hero",
                    "description" to "Complete NEET UG PCB preparation with diagram-based live lectures, NCERT booster DPPs, and dedicated faculty doubt resolution."
                )
            )

            val batch = db.batch()
            for (c in courses) {
                val cId = c["id"] as String
                val cRef = db.collection("courses").document(cId)
                batch.set(
                    cRef,
                    mapOf(
                        "title" to c["title"]!!,
                        "titleHi" to c["titleHi"]!!,
                        "subtitle" to c["subtitle"]!!,
                        "category" to c["category"]!!,
                        "batchName" to c["batchName"]!!,
                        "teacherId" to uid,
                        "teacherName" to safeAuthor,
                        "priceInr" to c["priceInr"]!!,
                        "originalPriceInr" to c["originalPriceInr"]!!,
                        "freeCourse" to c["freeCourse"]!!,
                        "published" to true,
                        "language" to c["language"]!!,
                        "durationLabel" to c["durationLabel"]!!,
                        "rating" to c["rating"]!!,
                        "enrolledCount" to c["enrolledCount"]!!,
                        "thumbnailType" to c["thumbnailType"]!!,
                        "description" to c["description"]!!,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                // Add chapter-wise Video, PDF Notes, and DPP for each course
                val lessons = listOf(
                    Triple(1L, "Chapter 1: Core Fundamentals", "video" to "Lecture 01: Concept Builder & Derivations"),
                    Triple(1L, "Chapter 1: Core Fundamentals", "pdf_note" to "Ch 01 Handwritten Class Notes (PDF)"),
                    Triple(2L, "Chapter 2: Problem Solving", "dpp" to "DPP 01: 25 High-Yield Practice Questions"),
                    Triple(2L, "Chapter 2: Problem Solving", "video" to "Lecture 02: Previous Year Questions (PYQs)")
                )
                lessons.forEachIndexed { idx, (chNum, chTitle, typeTitle) ->
                    val lRef = cRef.collection("lessons").document("lesson_${idx + 1}")
                    batch.set(
                        lRef,
                        mapOf(
                            "courseId" to cId,
                            "teacherId" to uid,
                            "chapterNumber" to chNum,
                            "chapterTitle" to chTitle,
                            "title" to typeTitle.second,
                            "lessonType" to typeTitle.first,
                            "videoUrl" to if (typeTitle.first == "video") sampleVideoMp4 else "",
                            "pdfUrl" to if (typeTitle.first != "video") samplePdf else "",
                            "durationMinutes" to if (typeTitle.first == "video") 42L else 15L,
                            "freePreview" to (idx < 2),
                            "published" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            // Live classes
            val live1 = db.collection("live_classes").document("live_phy_1")
            batch.set(
                live1,
                mapOf(
                    "courseId" to "aim_jee_aarambh_free",
                    "courseTitle" to "Aarambh JEE & Foundation Physics",
                    "title" to "Live Marathon: Laws of Motion & Friction PYQs",
                    "teacherId" to uid,
                    "teacherName" to safeAuthor,
                    "scheduledAtLabel" to "LIVE NOW • 6:00 PM IST",
                    "streamUrl" to sampleVideoHls,
                    "status" to "live",
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val live2 = db.collection("live_classes").document("live_gs_2")
            batch.set(
                live2,
                mapOf(
                    "courseId" to "aim_library_ssc_free",
                    "courseTitle" to "AIM Digital Library: GS & Reasoning",
                    "title" to "Indian Constitution & Fundamental Rights One-Shot",
                    "teacherId" to uid,
                    "teacherName" to safeAuthor,
                    "scheduledAtLabel" to "Today • 8:30 PM IST",
                    "streamUrl" to sampleVideoMp4,
                    "status" to "upcoming",
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Online MCQ Tests & Mock Test Series
            val test1 = db.collection("tests").document("test_jee_mock_1")
            batch.set(
                test1,
                mapOf(
                    "courseId" to "aim_jee_aarambh_free",
                    "title" to "All-India Physics Mechanics Mock Test #01",
                    "category" to "JEE",
                    "testType" to "mock_series",
                    "teacherId" to uid,
                    "durationMinutes" to 15L,
                    "totalMarks" to 16L,
                    "questionCount" to 4L,
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val questions = listOf(
                mapOf(
                    "num" to 1L,
                    "prompt" to "A body of mass 2 kg moves with an acceleration of 3 m/s². What is the net force acting on it?",
                    "a" to "2 N", "b" to "5 N", "c" to "6 N", "d" to "1.5 N",
                    "ans" to 2L,
                    "exp" to "By Newton's Second Law, F = m × a = 2 kg × 3 m/s² = 6 N."
                ),
                mapOf(
                    "num" to 2L,
                    "prompt" to "The SI unit of impulse is equivalent to the SI unit of:",
                    "a" to "Force", "b" to "Linear Momentum", "c" to "Energy", "d" to "Power",
                    "ans" to 1L,
                    "exp" to "Impulse = Force × time = change in linear momentum (kg·m/s)."
                ),
                mapOf(
                    "num" to 3L,
                    "prompt" to "At the highest point of a projectile trajectory, the angle between velocity and acceleration is:",
                    "a" to "0°", "b" to "45°", "c" to "90°", "d" to "180°",
                    "ans" to 2L,
                    "exp" to "Velocity is purely horizontal while gravitational acceleration g acts vertically downward (90°)."
                ),
                mapOf(
                    "num" to 4L,
                    "prompt" to "Which physical quantity remains conserved when no external torque acts on a rigid body?",
                    "a" to "Linear velocity", "b" to "Angular momentum", "c" to "Angular acceleration", "d" to "Force",
                    "ans" to 1L,
                    "exp" to "Net external torque τ = dL/dt; when τ = 0, angular momentum L is conserved."
                )
            )
            questions.forEachIndexed { i, q ->
                val qRef = test1.collection("questions").document("q_${i + 1}")
                batch.set(
                    qRef,
                    mapOf(
                        "testId" to test1.id,
                        "teacherId" to uid,
                        "questionNumber" to q["num"]!!,
                        "prompt" to q["prompt"]!!,
                        "optionA" to q["a"]!!,
                        "optionB" to q["b"]!!,
                        "optionC" to q["c"]!!,
                        "optionD" to q["d"]!!,
                        "correctIndex" to q["ans"]!!,
                        "marks" to 4L,
                        "negativeMarks" to 1.0,
                        "explanation" to q["exp"]!!,
                        "published" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Announcements
            batch.set(
                db.collection("announcements").document("ann_welcome_2027"),
                mapOf(
                    "title" to "Welcome to AIM CLASSES AND LIBRARY 2027!",
                    "message" to "All Free Foundation batches, NCERT PDF Notes, DPPs, and Weekly All-India Mock Tests are now live.",
                    "audience" to "all",
                    "priority" to "important",
                    "authorId" to uid,
                    "authorName" to safeAuthor,
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            // Sample Course Bundle
            batch.set(
                db.collection("bundles").document("bundle_jee_neet_combo"),
                mapOf(
                    "title" to "Toppers Combo: Lakshya JEE + Sankalp NEET",
                    "subtitle" to "Save ₹1,499 with complete live batches, PDFs & mock series",
                    "courseIds" to listOf("aim_lakshya_jee_2027", "aim_sankalp_neet_2027"),
                    "courseTitles" to listOf("Lakshya JEE Main & Advanced 2027", "Sankalp NEET UG Biology & Chemistry"),
                    "priceInr" to 3999L,
                    "originalPriceInr" to 12498L,
                    "teacherId" to uid,
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Sample Active Coupon
            batch.set(
                db.collection("coupons").document("AIM20"),
                mapOf(
                    "code" to "AIM20",
                    "discountPercent" to 20L,
                    "maxDiscountInr" to 600L,
                    "minOrderInr" to 999L,
                    "active" to true,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Sample Assignment
            batch.set(
                db.collection("assignments").document("asg_phy_mechanics_1"),
                mapOf(
                    "courseId" to "aim_jee_aarambh_free",
                    "courseTitle" to "Aarambh JEE & Foundation Physics",
                    "title" to "Assignment 01: Rotational Motion & Torque Proofs",
                    "instructions" to "Solve all 8 numericals neatly on paper and upload a clear PDF or photo scan.",
                    "attachmentUrl" to samplePdf,
                    "dueDateLabel" to "Every Sunday • 11:59 PM",
                    "maxMarks" to 40L,
                    "teacherId" to uid,
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Default Integration Config entries
            val defaultProviders = listOf(
                Triple("razorpay", "Razorpay Payment Gateway", "Configure RAZORPAY_KEY_ID & backend RAZORPAY_KEY_SECRET"),
                Triple("agora", "Agora Interactive Live", "Configure AGORA_APP_ID & backend AGORA_APP_CERTIFICATE"),
                Triple("zoom", "Zoom Video SDK", "Configure ZOOM_SDK_KEY & backend ZOOM_SDK_SECRET"),
                Triple("mux", "Mux Signed Video Hosting", "Configure backend MUX_TOKEN_ID, MUX_TOKEN_SECRET & signing key"),
                Triple("cloudflare_stream", "Cloudflare Stream", "Configure backend CLOUDFLARE_ACCOUNT_ID & API token")
            )
            defaultProviders.forEach { (pid, pname, notes) ->
                batch.set(
                    db.collection("integration_configs").document(pid),
                    mapOf(
                        "providerId" to pid,
                        "enabled" to false,
                        "providerName" to pname,
                        "environmentMode" to "test",
                        "notes" to notes,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "courses")
            Result.failure(e)
        }
    }

    // ---- WISHLIST & VIDEO RESUME PROGRESS ----

    fun observeWishlist(userId: String): Flow<List<WishlistItem>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/wishlist"
        emitAll(
            db.collection("users").document(userId).collection("wishlist")
                .snapshots()
                .map { it.toObjects(WishlistItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun toggleWishlist(course: Course, isCurrentlyWishlisted: Boolean): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("users").document(uid).collection("wishlist").document(course.id)
        return try {
            if (isCurrentlyWishlisted) {
                docRef.delete().await()
                Result.success(false)
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "courseId" to course.id,
                        "courseTitle" to course.title.take(120),
                        "batchName" to course.batchName.take(80),
                        "priceInr" to course.priceInr,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeVideoProgress(userId: String): Flow<List<VideoProgress>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/video_progress"
        emitAll(
            db.collection("users").document(userId).collection("video_progress")
                .snapshots()
                .map { it.toObjects(VideoProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun saveVideoProgress(
        courseId: String,
        lessonId: String,
        positionSeconds: Long,
        durationSeconds: Long,
        completed: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        if (lessonId.isBlank() || courseId.isBlank()) return Result.success(Unit)
        val docRef = db.collection("users").document(uid).collection("video_progress").document(lessonId)
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "courseId" to courseId,
                    "lessonId" to lessonId,
                    "positionSeconds" to positionSeconds.coerceIn(0L, 86400L),
                    "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // ---- BUNDLES & COUPONS ----

    fun observeBundles(): Flow<List<CourseBundle>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("bundles")
                .whereEqualTo("published", true)
                .snapshots()
                .map { it.toObjects(CourseBundle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "bundles", uid)
        )
    }

    suspend fun createBundle(
        title: String,
        subtitle: String,
        courses: List<Course>,
        priceInr: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        if (courses.isEmpty()) return Result.failure(IllegalArgumentException("Select at least one course for the bundle."))
        val docRef = db.collection("bundles").document()
        return try {
            val orig = courses.sumOf { it.originalPriceInr.coerceAtLeast(it.priceInr) }.coerceAtLeast(priceInr)
            docRef.set(
                mapOf(
                    "title" to title.trim().take(120),
                    "subtitle" to subtitle.trim().ifBlank { "Multi-batch value bundle" }.take(200),
                    "courseIds" to courses.map { it.id }.take(20),
                    "courseTitles" to courses.map { it.title.take(120) }.take(20),
                    "priceInr" to priceInr.coerceAtLeast(0L),
                    "originalPriceInr" to orig,
                    "teacherId" to uid,
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeCoupons(isAdmin: Boolean): Flow<List<CouponCode>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("coupons")
        } else {
            db.collection("coupons").whereEqualTo("active", true)
        }
        emitAll(
            query.snapshots()
                .map { it.toObjects(CouponCode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "coupons", uid)
        )
    }

    suspend fun upsertCoupon(
        code: String,
        discountPercent: Long,
        maxDiscountInr: Long,
        minOrderInr: Long,
        active: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val cleanCode = code.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "")
        if (cleanCode.length < 2) return Result.failure(IllegalArgumentException("Coupon code must be at least 2 alphanumeric chars."))
        val docRef = db.collection("coupons").document(cleanCode)
        return try {
            docRef.set(
                mapOf(
                    "code" to cleanCode.take(40),
                    "discountPercent" to discountPercent.coerceIn(1L, 90L),
                    "maxDiscountInr" to maxDiscountInr.coerceIn(0L, 100000L),
                    "minOrderInr" to minOrderInr.coerceIn(0L, 200000L),
                    "active" to active,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // ---- ASSIGNMENTS & SUBMISSIONS ----

    fun observeAssignments(): Flow<List<Assignment>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("assignments")
                .whereEqualTo("published", true)
                .snapshots()
                .map { it.toObjects(Assignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "assignments", uid)
        )
    }

    fun observeMySubmission(assignmentId: String, userId: String): Flow<AssignmentSubmission?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("assignments").document(assignmentId).collection("submissions").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(AssignmentSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .logFirestoreErrors(OperationType.GET, docRef.path, uid)
        )
    }

    fun observeSubmissionsForAssignment(assignmentId: String): Flow<List<AssignmentSubmission>> = flow {
        val uid = requireUserId()
        val path = "assignments/$assignmentId/submissions"
        emitAll(
            db.collection("assignments").document(assignmentId).collection("submissions")
                .snapshots()
                .map { it.toObjects(AssignmentSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun createAssignment(
        courseId: String,
        courseTitle: String,
        title: String,
        instructions: String,
        attachmentUrl: String,
        dueDateLabel: String,
        maxMarks: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("assignments").document()
        return try {
            docRef.set(
                mapOf(
                    "courseId" to courseId.ifBlank { "general" },
                    "courseTitle" to courseTitle.trim().ifBlank { "AIM Batch" }.take(120),
                    "title" to title.trim().take(140),
                    "instructions" to instructions.trim().take(1000),
                    "attachmentUrl" to attachmentUrl.trim().take(500),
                    "dueDateLabel" to dueDateLabel.trim().ifBlank { "This Week" }.take(60),
                    "maxMarks" to maxMarks.coerceIn(1L, 1000L),
                    "teacherId" to uid,
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitAssignment(
        assignmentId: String,
        studentName: String,
        fileUrl: String,
        notes: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("assignments").document(assignmentId).collection("submissions").document(uid)
        return try {
            docRef.set(
                mapOf(
                    "assignmentId" to assignmentId,
                    "userId" to uid,
                    "studentName" to studentName.trim().ifBlank { "Student" }.take(80),
                    "fileUrl" to fileUrl.trim().take(500),
                    "notes" to notes.trim().take(600),
                    "status" to "submitted",
                    "score" to 0L,
                    "feedback" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun gradeSubmission(
        assignmentId: String,
        studentUid: String,
        score: Long,
        feedback: String
    ): Result<Unit> {
        return try {
            requireUserId()
            db.collection("assignments").document(assignmentId)
                .collection("submissions").document(studentUid)
                .update(
                    mapOf(
                        "status" to "graded",
                        "score" to score.coerceIn(0L, 1000L),
                        "feedback" to feedback.trim().take(600),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "assignments/$assignmentId/submissions/$studentUid")
            Result.failure(e)
        }
    }

    // ---- REFUNDS, INTEGRATIONS, AUDIT & ERROR LOGS ----

    fun observeRefundRequests(userId: String, isAdmin: Boolean): Flow<List<RefundRequest>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("refund_requests")
        } else {
            db.collection("refund_requests").whereEqualTo("userId", userId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(RefundRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "refund_requests", uid)
        )
    }

    suspend fun submitRefundRequest(order: PurchaseOrder, reason: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("refund_requests").document()
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "orderId" to order.id,
                    "razorpayOrderId" to order.razorpayOrderId.take(100),
                    "amountInr" to order.amountInr.coerceAtLeast(1L),
                    "reason" to reason.trim().take(400),
                    "status" to "REQUESTED",
                    "refundReferenceId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateRefundStatus(refundId: String, status: String, refundRefId: String = ""): Result<Unit> {
        return try {
            requireUserId()
            db.collection("refund_requests").document(refundId).update(
                mapOf(
                    "status" to status,
                    "refundReferenceId" to refundRefId.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "refund_requests/$refundId")
            Result.failure(e)
        }
    }

    fun observeIntegrationConfigs(): Flow<List<IntegrationConfig>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("integration_configs")
                .snapshots()
                .map { it.toObjects(IntegrationConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "integration_configs", uid)
        )
    }

    suspend fun updateIntegrationConfig(
        providerId: String,
        providerName: String,
        enabled: Boolean,
        environmentMode: String,
        notes: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("integration_configs").document(providerId)
        return try {
            docRef.set(
                mapOf(
                    "providerId" to providerId,
                    "providerName" to providerName.take(60),
                    "enabled" to enabled,
                    "environmentMode" to if (environmentMode == "live") "live" else "test",
                    "notes" to notes.take(300),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeAuditLogsForAdmin(): Flow<List<AuditLog>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("audit_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "audit_logs", uid)
        )
    }

    fun observeErrorLogsForAdmin(): Flow<List<ErrorLog>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("error_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ErrorLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "error_logs", uid)
        )
    }

    suspend fun appendAuditLog(
        actorRole: String,
        action: String,
        targetPath: String,
        summary: String,
        status: String = "success"
    ) {
        val uid = auth.currentUser?.uid ?: return
        try {
            db.collection("audit_logs").document().set(
                mapOf(
                    "actorId" to uid,
                    "actorRole" to actorRole.take(32),
                    "action" to action.take(80),
                    "targetPath" to targetPath.take(200),
                    "summary" to summary.take(400),
                    "status" to if (status == "failure") "failure" else "success",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
        }
    }

    suspend fun appendErrorLog(source: String, message: String) {
        val uid = auth.currentUser?.uid ?: return
        try {
            db.collection("error_logs").document().set(
                mapOf(
                    "actorId" to uid,
                    "source" to source.take(80),
                    "message" to message.take(600),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
        }
    }
}

