package android.src.main.auth

sealed interface AuthResult {
    data class Success(val session: AuthSession): AuthResult
    data class Error(val message: String): AuthResult
    data class OtpChallenge(val challengeId: String, val email: String, val expiresInSeconds: Long, val code: String? = null): AuthResult
    data class OAuthUrl(val authorizationUrl: String, val provider: String): AuthResult
}
