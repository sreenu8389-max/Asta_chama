package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun unwrapFirestoreError(error: Throwable): Throwable {
    val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    return firestoreError ?: error
}

fun isQuotaExceededError(error: Throwable?): Boolean {
    if (error == null) return false
    val chain = generateSequence(error) { it.cause }
    return chain.any { t ->
        (t is FirebaseFirestoreException && t.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED) ||
            (t.message?.contains("RESOURCE_EXHAUSTED", ignoreCase = true) == true) ||
            (t.message?.contains("Quota exceeded", ignoreCase = true) == true)
    }
}

fun friendlyFirestoreErrorMessage(error: Throwable?, fallback: String): String {
    if (isQuotaExceededError(error)) {
        return "Online server daily limit reached right now. You can continue playing Offline, or try Online again after the daily reset."
    }
    val root = error?.let { runCatching { unwrapFirestoreError(it) }.getOrNull() } ?: error
    return root?.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
}

