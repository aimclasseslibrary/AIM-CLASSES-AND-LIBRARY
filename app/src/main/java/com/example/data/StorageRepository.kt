package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.firebase.Firebase
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

sealed interface StorageUploadResult {
    data class Success(
        val downloadUrl: String,
        val storagePath: String,
        val fileSizeBytes: Long,
        val fileName: String
    ) : StorageUploadResult

    data class Failure(val message: String) : StorageUploadResult
}

class StorageRepository(private val context: Context) {

    companion object {
        const val MAX_MATERIAL_BYTES = 25L * 1024L * 1024L // 25 MB
        const val MAX_SUBMISSION_BYTES = 10L * 1024L * 1024L // 10 MB
        private val ALLOWED_MIME_TYPES = setOf(
            "application/pdf",
            "image/jpeg",
            "image/png",
            "image/webp"
        )
    }

    private fun inspectUri(uri: Uri): Triple<String, String, Long> {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/pdf"
        var name = "document_${UUID.randomUUID().toString().take(6)}.pdf"
        var size = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
        return Triple(name, mime, size)
    }

    suspend fun uploadStudyMaterial(
        courseId: String,
        uri: Uri
    ): StorageUploadResult {
        val (fileName, mimeType, fileSize) = inspectUri(uri)
        if (!ALLOWED_MIME_TYPES.contains(mimeType) && !mimeType.startsWith("image/")) {
            return StorageUploadResult.Failure("Only PDF and image files (JPG/PNG/WEBP) are allowed.")
        }
        if (fileSize > MAX_MATERIAL_BYTES) {
            return StorageUploadResult.Failure("File exceeds 25 MB limit for course study materials.")
        }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
        val path = "courses/$courseId/materials/${System.currentTimeMillis()}_$safeName"
        return uploadToPath(path, uri, mimeType, fileSize, fileName)
    }

    suspend fun uploadAssignmentSubmission(
        assignmentId: String,
        userId: String,
        uri: Uri
    ): StorageUploadResult {
        val (fileName, mimeType, fileSize) = inspectUri(uri)
        if (!ALLOWED_MIME_TYPES.contains(mimeType) && !mimeType.startsWith("image/")) {
            return StorageUploadResult.Failure("Only PDF or JPG/PNG/WEBP answer sheets are permitted.")
        }
        if (fileSize > MAX_SUBMISSION_BYTES) {
            return StorageUploadResult.Failure("Submission file must be 10 MB or smaller.")
        }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
        val path = "assignments/$assignmentId/submissions/$userId/${System.currentTimeMillis()}_$safeName"
        return uploadToPath(path, uri, mimeType, fileSize, fileName)
    }

    private suspend fun uploadToPath(
        storagePath: String,
        uri: Uri,
        mimeType: String,
        knownSize: Long,
        fileName: String
    ): StorageUploadResult {
        return try {
            val ref = Firebase.storage.reference.child(storagePath)
            val metadata = storageMetadata {
                contentType = mimeType
            }
            val snapshot = ref.putFile(uri, metadata).await()
            val url = ref.downloadUrl.await().toString()
            val bytes = if (knownSize > 0) knownSize else snapshot.totalByteCount
            StorageUploadResult.Success(
                downloadUrl = url,
                storagePath = storagePath,
                fileSizeBytes = bytes.coerceAtLeast(0L),
                fileName = fileName
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: StorageException) {
            val detail = when (e.errorCode) {
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_PROJECT_NOT_FOUND ->
                    "Firebase Storage is not initialized yet. Enable Storage in Firebase Console."
                StorageException.ERROR_NOT_AUTHORIZED ->
                    "Upload denied by storage.rules. Deploy storage.rules and ensure Staff custom claims (or Super Admin email) are synced."
                else -> e.localizedMessage ?: "Firebase Storage upload failed."
            }
            StorageUploadResult.Failure(detail)
        } catch (e: Exception) {
            StorageUploadResult.Failure(
                e.localizedMessage ?: "Unable to upload file. Verify Firebase Storage is enabled in Firebase Console."
            )
        }
    }
}
