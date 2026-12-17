package android.src.main.auth

data class OtpChallengeRequest(
    val email: String
)

data class OtpChallengeResponse(
    val challengeId: String,
    val email: String,
    val expiresInSeconds: Long
)

data class OtpVerifyRequest(
    val challengeId: String,
    val code: String
)

data class OAuthAuthorizeRequest(
    val provider: String
)

data class OAuthAuthorizeResponse(
    val authorizationUrl: String,
    val state: String
)

data class OAuthCallbackRequest(
    val provider: String,
    val code: String,
    val state: String
)

data class AuthTokensResponse(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String?,
    val expiresInSeconds: Long
)
