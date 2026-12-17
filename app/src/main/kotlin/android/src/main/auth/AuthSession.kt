package android.src.main.auth

import java.util.Date

data class AuthSession(
    val userId: String,
    val email: String?,
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Long = 0
) {
    fun isExpired(): Boolean = expiresAt > 0 && System.currentTimeMillis() >= expiresAt
}
