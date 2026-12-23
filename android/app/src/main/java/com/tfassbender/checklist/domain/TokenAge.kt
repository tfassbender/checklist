package com.tfassbender.checklist.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.util.Base64

private const val RENEW_AFTER_SECONDS = 24 * 60 * 60

/** Whether the login token is older than a day and should be replaced by a fresh one, as in the web app. */
fun shouldRenew(token: String, nowSeconds: Long = System.currentTimeMillis() / 1000): Boolean =
    nowSeconds - (issuedAt(token) ?: 0) >= RENEW_AFTER_SECONDS

/** When the token was created, in seconds. The payload of a JWT is base64url-encoded JSON. */
private fun issuedAt(token: String): Long? = try {
    val payload = String(Base64.getUrlDecoder().decode(token.split(".")[1]), Charsets.UTF_8)
    Json.parseToJsonElement(payload).jsonObject.getValue("iat").jsonPrimitive.long
} catch (_: RuntimeException) {
    null
}
