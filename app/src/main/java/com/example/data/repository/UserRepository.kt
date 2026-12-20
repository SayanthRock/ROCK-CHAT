package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.core.unwrapFirestoreError
import com.example.data.model.OnlineState
import com.example.data.model.PrivacyLastSeen
import com.example.data.model.ThemeMode
import com.example.data.model.UserAccount
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class UserRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    fun observeAccount(uid: String): Flow<UserAccount?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val root = unwrapFirestoreError(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "userProfiles/$uid"
        emitAll(
            db.collection("userProfiles").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val root = unwrapFirestoreError(error) ?: throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeDiscoverableProfiles(currentUid: String): Flow<List<UserProfile>> = flow {
        require(currentUid.isNotBlank()) { "UID must not be blank" }
        val path = "userProfiles"
        emitAll(
            db.collection("userProfiles")
                .whereEqualTo("discoverable", true)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase(Locale.getDefault()) }
                }
                .catch { error ->
                    val root = unwrapFirestoreError(error) ?: throw error
                    if (auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getProfileOnce(uid: String): Result<UserProfile?> {
        val path = "userProfiles/$uid"
        return try {
            requireUserId()
            val snap = db.collection("userProfiles").document(uid).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun ensureAccountInitialized(
        email: String?,
        defaultTheme: ThemeMode = ThemeMode.DARK
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to email?.take(200),
                    "themeMode" to defaultTheme.wireValue,
                    "privacyLastSeen" to PrivacyLastSeen.EVERYONE.wireValue,
                    "readReceiptsEnabled" to true,
                    "notificationsEnabled" to true,
                    "language" to "English",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createOrUpdateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarData: String?,
        coverData: String?,
        discoverable: Boolean = true
    ): Result<Unit> {
        var path = "userProfiles/unknown"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(60)
            val cleanUser = username.trim().removePrefix("@").replace(Regex("[^a-zA-Z0-9_.]"), "").take(30)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            require(cleanUser.length >= 3) { "Username must be at least 3 characters." }

            val docRef = db.collection("userProfiles").document(uid)
            path = docRef.path
            val existing = docRef.get().await()

            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "username" to cleanUser,
                    "usernameLower" to cleanUser.lowercase(Locale.US),
                    "bio" to bio.trim().take(240),
                    "avatarData" to avatarData?.take(349_000),
                    "coverData" to coverData?.take(349_000),
                    "onlineState" to OnlineState.ONLINE.wireValue,
                    "discoverable" to discoverable,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "username" to cleanUser,
                    "usernameLower" to cleanUser.lowercase(Locale.US),
                    "bio" to bio.trim().take(240),
                    "discoverable" to discoverable,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (avatarData != null) {
                    updateMap["avatarData"] = avatarData.take(349_000)
                }
                if (coverData != null) {
                    updateMap["coverData"] = coverData.take(349_000)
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

    suspend fun updatePresence(state: OnlineState): Result<Unit> {
        var path = "userProfiles/unknown"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val docRef = db.collection("userProfiles").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "onlineState" to state.wireValue,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Silently record if profile hasn't been created yet during onboarding
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAccountPreferences(
        themeMode: ThemeMode? = null,
        privacyLastSeen: PrivacyLastSeen? = null,
        readReceiptsEnabled: Boolean? = null,
        notificationsEnabled: Boolean? = null,
        language: String? = null
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (themeMode != null) updates["themeMode"] = themeMode.wireValue
            if (privacyLastSeen != null) updates["privacyLastSeen"] = privacyLastSeen.wireValue
            if (readReceiptsEnabled != null) updates["readReceiptsEnabled"] = readReceiptsEnabled
            if (notificationsEnabled != null) updates["notificationsEnabled"] = notificationsEnabled
            if (language != null) updates["language"] = language.trim().take(30)
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
