package com.tfassbender.checklist.data.remote

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Failure(val error: ApiError) : ApiResult<Nothing>
}

sealed interface ApiError {
    /** No connection or a timeout. */
    data object Network : ApiError

    /** Plain HTTP, which Android blocks (see network_security_config.xml). */
    data object InsecureConnection : ApiError

    /** 401 for the login token: it expired or was revoked. */
    data object Unauthorized : ApiError

    /** Any other error status. [code] is the server's ErrorCode, if there is one. */
    data class Server(val status: Int, val code: String?) : ApiError

    /** 2xx, but not in the expected format (e.g. the address isn't a checklist server). */
    data object Unexpected : ApiError
}
