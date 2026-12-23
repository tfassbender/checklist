package com.tfassbender.checklist.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class VersionResponse(val application: String, val version: String)

/** @param longLived asks for a token that is valid for 365 days instead of the web app's 30 */
@Serializable
data class CredentialsRequest(val username: String, val password: String, val longLived: Boolean)

@Serializable
data class AuthResponse(val token: String, val username: String)

@Serializable
data class CreateListRequest(val name: String)

/** Null: unchanged. */
@Serializable
data class UpdateListRequest(val name: String? = null, val notes: String? = null)

@Serializable
data class CreateItemRequest(val description: String)

/** Null: unchanged. */
@Serializable
data class UpdateItemRequest(val description: String? = null, val checked: Boolean? = null)

@Serializable
data class ReorderItemsRequest(val itemIds: List<String>)

@Serializable
data class ErrorResponse(val code: String? = null)
