package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE,
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String,
): Nothing {
    val auth = try {
        Firebase.auth
    } catch (_: Throwable) {
        null
    }
    val currentUser = auth?.currentUser
    val payload = JSONObject().apply {
        put("error", exception.message ?: exception::class.java.simpleName)
        put("operationType", operationType.name)
        put("path", path)
        put("authInfo", JSONObject().apply {
            put("userId", currentUser?.uid ?: JSONObject.NULL)
            put("email", currentUser?.email ?: JSONObject.NULL)
            put("emailVerified", currentUser?.isEmailVerified ?: false)
            put("providerCount", currentUser?.providerData?.size ?: 0)
        })
    }
    Log.e("FirestoreError", payload.toString(), exception)
    throw exception
}

fun logFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String,
) {
    val auth = try {
        Firebase.auth
    } catch (_: Throwable) {
        null
    }
    val currentUser = auth?.currentUser
    val payload = JSONObject().apply {
        put("error", exception.message ?: exception::class.java.simpleName)
        put("operationType", operationType.name)
        put("path", path)
        put("authInfo", JSONObject().apply {
            put("userId", currentUser?.uid ?: JSONObject.NULL)
            put("email", currentUser?.email ?: JSONObject.NULL)
            put("emailVerified", currentUser?.isEmailVerified ?: false)
            put("providerCount", currentUser?.providerData?.size ?: 0)
        })
    }
    Log.e("FirestoreError", payload.toString(), exception)
}
