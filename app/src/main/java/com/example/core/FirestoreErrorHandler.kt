package com.example.core

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String
) {
    val user = Firebase.auth.currentUser
    val code = (error as? FirebaseFirestoreException)?.code?.name ?: error::class.java.simpleName
    val msg = error.message?.replace("\"", "\\\"") ?: "unknown"
    val json = buildString {
        append("{")
        append("\"error\":\"$msg\",")
        append("\"code\":\"$code\",")
        append("\"operationType\":\"${operationType.name}\",")
        append("\"path\":\"$path\",")
        append("\"authInfo\":{")
        append("\"userId\":\"${user?.uid ?: ""}\",")
        append("\"hasEmail\":${!user?.email.isNullOrBlank()},")
        append("\"provider\":\"${user?.providerData?.firstOrNull()?.providerId ?: ""}\"")
        append("}}")
    }
    Log.e("RockChatFirestore", json, error)
}

fun unwrapFirestoreError(error: Throwable): Throwable? {
    val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) {
        return null
    }
    return firestoreError ?: error
}
