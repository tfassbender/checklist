package com.tfassbender.checklist.ui

import androidx.annotation.StringRes
import com.tfassbender.checklist.R
import com.tfassbender.checklist.data.remote.ApiError

/** The texts for the server's ErrorCodes. */
val SERVER_ERROR_TEXTS: Map<String, Int> = mapOf(
    "USERNAME_REQUIRED" to R.string.error_username_required,
    "USERNAME_INVALID" to R.string.error_username_invalid,
    "USERNAME_EXISTS" to R.string.error_username_exists,
    "PASSWORD_TOO_SHORT" to R.string.error_password_too_short,
    "INVALID_CREDENTIALS" to R.string.error_invalid_credentials,
    "REGISTRATION_CLOSED" to R.string.error_registration_closed,
    "TOO_MANY_ATTEMPTS" to R.string.error_too_many_attempts,
    "LIST_NOT_FOUND" to R.string.error_list_not_found,
    "LIST_NAME_REQUIRED" to R.string.error_list_name_required,
    "LIST_NAME_EXISTS" to R.string.error_list_name_exists,
    "ITEM_NOT_FOUND" to R.string.error_item_not_found,
    "ITEM_DESCRIPTION_REQUIRED" to R.string.error_item_description_required,
    "STORAGE_FAILED" to R.string.error_storage_failed,
)

/** A short text for the user. */
@get:StringRes
val ApiError.text: Int
    get() = when (this) {
        ApiError.Network -> R.string.error_network
        ApiError.InsecureConnection -> R.string.error_insecure_connection
        ApiError.Unauthorized -> R.string.login_session_expired
        is ApiError.Server -> SERVER_ERROR_TEXTS[code] ?: R.string.error_unknown
        ApiError.Unexpected -> R.string.error_unknown
    }
