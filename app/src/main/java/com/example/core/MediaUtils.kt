package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.util.LruCache
import com.example.data.model.MessageType
import com.example.data.model.PendingAttachment
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

object MediaUtils {
    const val MAX_PROFILE_IMAGE_BYTES = 220_000
    const val MAX_INLINE_ATTACHMENT_BYTES = 350_000
    const val MAX_INLINE_BASE64_CHARS = 500_000

    private val bitmapCache = object : LruCache<Int, Bitmap>(32) {}

    fun deterministicDirectConversationId(uidA: String, uidB: String): String {
        val pair = listOf(uidA.trim(), uidB.trim()).sorted()
        return "dm_${pair[0]}_${pair[1]}"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)
    }

    fun decodeBase64Bitmap(encoded: String?): Bitmap? {
        if (encoded.isNullOrBlank()) return null
        val key = encoded.hashCode()
        bitmapCache.get(key)?.let { return it }
        return try {
            val payload = encoded.substringAfter("base64,", encoded)
            val bytes = Base64.decode(payload, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bitmap != null) {
                bitmapCache.put(key, bitmap)
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    suspend fun compressUriToDataUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 720,
        maxBytes: Int = MAX_PROFILE_IMAGE_BYTES
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open image."))

            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > maxDimension) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext Result.failure(IllegalStateException("Could not decode image."))

            var scaled = scaleDownIfNeeded(rawBitmap, maxDimension)
            var quality = 82
            var outBytes: ByteArray
            val buffer = ByteArrayOutputStream()
            do {
                buffer.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, buffer)
                outBytes = buffer.toByteArray()
                quality -= 10
            } while (outBytes.size > maxBytes && quality >= 35)

            if (outBytes.size > maxBytes) {
                scaled = scaleDownIfNeeded(scaled, 420)
                buffer.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, 55, buffer)
                outBytes = buffer.toByteArray()
            }

            if (outBytes.size > maxBytes) {
                return@withContext Result.failure(
                    IllegalArgumentException("Image is too large after compression.")
                )
            }

            val base64 = Base64.encodeToString(outBytes, Base64.NO_WRAP)
            Result.success("data:image/jpeg;base64,$base64")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxDim || longest <= 0) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val newW = max(1, (w * ratio).toInt())
        val newH = max(1, (h * ratio).toInt())
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    suspend fun readDocumentAttachment(
        context: Context,
        uri: Uri,
        forcedType: MessageType? = null
    ): Result<PendingAttachment> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            var displayName = "attachment"
            var reportedSize = 0L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx)
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            reportedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }

            val resolvedType = forcedType ?: when {
                mimeType.startsWith("image/") -> MessageType.IMAGE
                mimeType.startsWith("video/") -> MessageType.VIDEO
                mimeType.startsWith("audio/") -> MessageType.VOICE
                else -> MessageType.DOCUMENT
            }

            if (resolvedType == MessageType.IMAGE) {
                val compressed = compressUriToDataUri(
                    context = context,
                    uri = uri,
                    maxDimension = 960,
                    maxBytes = MAX_INLINE_ATTACHMENT_BYTES
                )
                return@withContext compressed.map { dataUri ->
                    PendingAttachment(
                        type = MessageType.IMAGE,
                        name = displayName.take(160),
                        mimeType = "image/jpeg",
                        sizeBytes = (dataUri.length * 3L) / 4L,
                        encodedData = dataUri
                    )
                }
            }

            val bytes = resolver.openInputStream(uri)?.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_INLINE_ATTACHMENT_BYTES) {
                        break
                    }
                    out.write(buf, 0, read)
                }
                if (total > MAX_INLINE_ATTACHMENT_BYTES) null else out.toByteArray()
            }

            if (bytes != null && bytes.size <= MAX_INLINE_ATTACHMENT_BYTES) {
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                Result.success(
                    PendingAttachment(
                        type = resolvedType,
                        name = displayName.take(160),
                        mimeType = mimeType.take(120),
                        sizeBytes = bytes.size.toLong(),
                        encodedData = if (base64.length <= MAX_INLINE_BASE64_CHARS) base64 else ""
                    )
                )
            } else {
                // Store verified metadata cleanly and inform the user that large binary sync requires Storage
                Result.success(
                    PendingAttachment(
                        type = resolvedType,
                        name = displayName.take(160),
                        mimeType = mimeType.take(120),
                        sizeBytes = max(reportedSize, (MAX_INLINE_ATTACHMENT_BYTES + 1).toLong()),
                        encodedData = ""
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    fun formatMessageTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
    }

    fun formatConversationTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { time = date }
        return when {
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) ->
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR) == 1 ->
                "Yesterday"
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) ->
                SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
            else ->
                SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(date)
        }
    }

    fun formatDateDivider(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Today"
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { time = date }
        return when {
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) -> "Today"
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR) == 1 -> "Yesterday"
            else -> SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(date)
        }
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = max(0L, durationMs / 1000L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%d:%02d", minutes, seconds)
    }

    fun calculateCacheSizeBytes(context: Context): Long {
        fun folderSize(file: File): Long {
            if (!file.exists()) return 0L
            if (file.isFile) return file.length()
            return file.listFiles()?.sumOf { folderSize(it) } ?: 0L
        }
        return folderSize(context.cacheDir)
    }

    fun clearAppCache(context: Context): Long {
        val before = calculateCacheSizeBytes(context)
        context.cacheDir.listFiles()?.forEach { child ->
            try {
                child.deleteRecursively()
            } catch (_: Exception) {
                // Ignore locked files
            }
        }
        bitmapCache.evictAll()
        return before
    }

    fun sanitizeUsername(input: String): String =
        input.trim().removePrefix("@").replace(Regex("[^a-zA-Z0-9_.]"), "").take(30)

    fun defaultUsernameFromEmailOrName(displayName: String, email: String?, uid: String): String {
        val candidate = when {
            !email.isNullOrBlank() -> email.substringBefore("@")
            displayName.isNotBlank() -> displayName.replace(" ", "_").lowercase(Locale.US)
            else -> "rock_${uid.take(6)}"
        }
        val cleaned = sanitizeUsername(candidate).lowercase(Locale.US)
        return if (cleaned.length >= 3) cleaned else "rock_${uid.take(6).lowercase(Locale.US)}"
    }

    fun formatLastSeen(timestamp: Timestamp?): String {
        if (timestamp == null) return "Recently active"
        val date = timestamp.toDate()
        val diffMs = max(0L, Date().time - date.time)
        val mins = diffMs / 60_000L
        return when {
            mins < 1 -> "Active just now"
            mins < 60 -> "Last seen ${mins}m ago"
            mins < 1440 -> "Last seen ${mins / 60}h ago"
            else -> "Last seen ${SimpleDateFormat("MMM d", Locale.getDefault()).format(date)}"
        }
    }
}
