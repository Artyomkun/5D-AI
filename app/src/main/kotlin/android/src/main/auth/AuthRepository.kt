package android.src.main.auth

import android.util.Log
import android.src.main.BuildConfig
import android.src.main.auth.SmtpConfigCrypto
import android.src.main.data.SmtpDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds

class AuthRepository(
    private val tokenStorage: TokenStorage,
    private val smtpDao: SmtpDao,
    private val smtpCrypto: SmtpConfigCrypto,
    val baseUrl: String = BuildConfig.AUTH_BASE_URL,
    private var httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
) {
    companion object {
        private const val MAX_RETRIES = 2
    }

    private val refreshClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val _logoutChannel = Channel<Unit>(Channel.BUFFERED)
    val logoutChannel: ReceiveChannel<Unit> = _logoutChannel

    private val otpCodes = mutableMapOf<String, String>()

    fun currentSession(): AuthSession? {
        return tokenStorage.load()
    }

    fun isLoggedIn(): Boolean = currentSession()?.accessToken?.isNotBlank() == true

    suspend fun requestOtp(email: String): AuthResult {
        if (baseUrl.isBlank()) {
            return withContext(Dispatchers.IO) {
                val secureRandom = SecureRandom()
                val code = (1..6).map { ('0'.code + secureRandom.nextInt(10)).toChar() }.joinToString("")

                val challengeBytes = ByteArray(24)
                secureRandom.nextBytes(challengeBytes)
                val challengeId = Base64.getUrlEncoder().withoutPadding().encodeToString(challengeBytes)

                // SMTP настройки берутся из сохранённой конфигурации (не из конфиг-файлов).
                // Если SMTP не настроен — не показываем ошибку, просто логируем код локально.
                val config = smtpDao.getConfig()
                var smtp: SmtpEmailSender? = null
                if (config != null) {
                    val pass = smtpCrypto.decrypt(config.pass)
                    if (pass != null) {
                        smtp = try {
                            SmtpEmailSender.getInstance(config.host, config.port, config.user, pass, config.from)
                        } catch (e: Exception) {
                            Log.e("AuthRepository", "Ошибка конфигурации SMTP", e)
                            null
                        }
                    }
                }

                if (smtp != null) {
                    val sent = smtp.sendOtpCode(email, code, challengeId)
                    if (!sent) {
                        Log.d("AuthRepository", "Local OTP for $email: $code (challengeId: $challengeId)")
                    }
                } else {
                    Log.d("AuthRepository", "Local OTP for $email: $code (challengeId: $challengeId)")
                }

                otpCodes[challengeId] = code

                AuthResult.OtpChallenge(
                    challengeId = challengeId,
                    email = email,
                    expiresInSeconds = 300
                )
            }
        }

        return withContext(Dispatchers.IO) {
            var lastError: Exception? = null
            var result: AuthResult? = null

            for (attempt in 0..MAX_RETRIES) {
                if (result != null) break

                try {
                    val body = JSONObject().put("email", email).toString()
                    val request = Request.Builder().url(postUrl("/auth/otp/request")).post(body.toRequestBody("application/json".toMediaType())).build()

                    result = httpClient.newCall(request).execute().use { response ->
                        when {
                            response.isSuccessful -> {
                                val bodyStr = response.body.string()
                                if (bodyStr.isBlank()) {
                                    AuthResult.Error("Пустой ответ сервера")
                                } else {
                                    val json = JSONObject(bodyStr)
                                    AuthResult.OtpChallenge(
                                        challengeId = json.getString("challengeId"),
                                        email = json.optString("email", email),
                                        expiresInSeconds = json.optLong("expiresInSeconds", 300)
                                    )
                                }
                            }

                            else -> {
                                val bodyStr = response.body.string()
                                AuthResult.Error(
                                    "Ошибка сервера: ${response.code}" + if (bodyStr.isNotBlank()) " ($bodyStr)" else ""
                                )
                            }
                        }
                    }
                } catch (e: IOException) {
                    lastError = e
                    if (attempt < MAX_RETRIES) {
                        kotlinx.coroutines.delay(
                            (1000 * (attempt + 1)).milliseconds
                        )
                    }
                } catch (e: Exception) {
                    lastError = e
                    break
                }
            }

            result ?: lastError?.let {
                AuthResult.Error("Нет соединения с сервером после ${MAX_RETRIES + 1} попыток")
            } ?: AuthResult.Error("Ошибка запроса кода")
        }
    }

    suspend fun verifyOtp(challengeId: String, code: String): AuthResult {
        if (baseUrl.isBlank()) {
            return withContext(Dispatchers.IO) {
                kotlinx.coroutines.delay(800.milliseconds)
                val expectedCode = otpCodes.remove(challengeId)
                if (expectedCode != null && expectedCode == code) {
                    val session = AuthSession(
                        userId = "stub-user-${System.currentTimeMillis()}",
                        email = "stub@example.com",
                        accessToken = "stub-access-token",
                        refreshToken = "stub-refresh-token"
                    )
                    tokenStorage.save(session)
                    AuthResult.Success(session)
                } else {
                    AuthResult.Error("Неверный код")
                }
            }
        }

        return withContext(Dispatchers.IO) {
            try {
                val body = JSONObject()
                    .put("challengeId", challengeId)
                    .put("code", code)
                    .toString()
                val request = Request.Builder()
                    .url(postUrl("/auth/otp/verify"))
                    .post(body.toRequestBody("application/json".toMediaType()))
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    when {
                        response.isSuccessful -> {
                            val bodyStr = response.body.string()
                            if (bodyStr.isBlank()) {
                                AuthResult.Error("Пустой ответ сервера")
                            } else {
                                val json = JSONObject(bodyStr)
                                val expiresIn = json.optLong("expiresIn", 0)
                                val expiresAt = if (expiresIn > 0) System.currentTimeMillis() + (expiresIn * 1000) else 0
                                val session = AuthSession(
                                    userId = json.getString("userId"),
                                    email = json.optString("email", ""),
                                    accessToken = json.getString("accessToken"),
                                    refreshToken = json.getString("refreshToken"),
                                    expiresAt = expiresAt
                                )
                                tokenStorage.save(session)
                                AuthResult.Success(session)
                            }
                        }
                        response.code == 400 -> {
                            val bodyStr = response.body.string()
                            val errMsg = if (bodyStr.isNotBlank()) { runCatching { JSONObject(bodyStr).optString("error", "Неверный код") }.getOrDefault("Неверный код") } else "Неверный код"
                            AuthResult.Error(errMsg)
                        }
                        response.code == 401 -> AuthResult.Error("Неверный код или код истёк")
                        else -> {
                            val bodyStr = response.body.string()
                            AuthResult.Error("Ошибка сервера: ${response.code}${if (bodyStr.isNotBlank()) " ($bodyStr)" else ""}")
                        }
                    }
                }
            } catch (e: IOException) {
                AuthResult.Error("Нет соединения с сервером")
            } catch (e: Exception) {
                AuthResult.Error("Ошибка проверки кода: ${e.message}")
            }
        }
    }

    suspend fun getOAuthAuthorizeUrl(provider: String): AuthResult {
        if (baseUrl.isBlank()) {
            return withContext(Dispatchers.IO) {
                kotlinx.coroutines.delay(500.milliseconds)
                val state = "stub-state-${System.currentTimeMillis()}"
                val authUrl = when (provider) {
                    "google" -> "https://accounts.google.com/o/oauth2/v2/auth?client_id=stub&redirect_uri=ai.app://oauth/callback&response_type=code&scope=openid%20email%20profile&state=$state"
                    "github" -> "https://github.com/login/oauth/authorize?client_id=stub&redirect_uri=ai.app://oauth/callback&response_type=code&scope=user:email&state=$state"
                    else -> throw IllegalArgumentException("Неизвестный провайдер: $provider")
                }
                AuthResult.OAuthUrl(authorizationUrl = authUrl, provider = provider)
            }
        }

        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder().url(getUrl("/auth/oauth/$provider/authorize")).get().build()
                httpClient.newCall(request).execute().use { response ->
                    when {
                        response.isSuccessful -> {
                            val json = JSONObject(response.body.string())
                            AuthResult.OAuthUrl(
                                authorizationUrl = json.getString("authorizationUrl"),
                                provider = provider
                            )
                        }
                        else -> AuthResult.Error("Ошибка сервера: ${response.code}")
                    }
                }
            } catch (e: IOException) {
                AuthResult.Error("Нет соединения с сервером")
            } catch (e: Exception) {
                AuthResult.Error("Ошибка получения URL авторизации: ${e.message}")
            }
        }
    }

    suspend fun exchangeOAuthCode(provider: String, code: String, codeVerifier: String?, state: String): AuthResult {
        if (baseUrl.isBlank()) {
            return withContext(Dispatchers.IO) {
                kotlinx.coroutines.delay(800.milliseconds)
                val session = AuthSession(
                    userId = "oauth-${provider}-${System.currentTimeMillis()}",
                    email = "oauth-${provider}@example.com",
                    accessToken = "oauth-access-token",
                    refreshToken = "oauth-refresh-token"
                )
                tokenStorage.save(session)
                AuthResult.Success(session)
            }
        }

        return withContext(Dispatchers.IO) {
            try {
                val body = JSONObject().put("provider", provider).put("code", code).put("state", state).apply { if (codeVerifier != null) put("codeVerifier", codeVerifier) }.toString()
                val request = Request.Builder().url(postUrl("/auth/oauth/$provider/callback")).post(body.toRequestBody("application/json".toMediaType())).build()
                httpClient.newCall(request).execute().use { response ->
                    when {
                        response.isSuccessful -> {
                            val json = JSONObject(response.body.string())
                            val expiresIn = json.optLong("expiresIn", 0)
                            val expiresAt = if (expiresIn > 0) System.currentTimeMillis() + (expiresIn * 1000) else 0
                            val session = AuthSession(
                                userId = json.getString("userId"),
                                email = json.optString("email", ""),
                                accessToken = json.getString("accessToken"),
                                refreshToken = json.getString("refreshToken"),
                                expiresAt = expiresAt
                            )
                            tokenStorage.save(session)
                            AuthResult.Success(session)
                        }
                        response.code == 400 -> {
                            val json = JSONObject(response.body.string())
                            AuthResult.Error(json.optString("error", "Ошибка авторизации"))
                        }
                        response.code == 401 -> AuthResult.Error("Неверный код авторизации")
                        else -> AuthResult.Error("Ошибка сервера: ${response.code}")
                    }
                }
            } catch (e: IOException) {
                AuthResult.Error("Нет соединения с сервером")
            } catch (e: Exception) {
                AuthResult.Error("Ошибка обмена кода: ${e.message}")
            }
        }
    }

    suspend fun exchangeGoogleIdToken(idToken: String): AuthResult {
        return withContext(Dispatchers.IO) {
            try {
                val body = JSONObject().put("idToken", idToken).toString()
                val request = Request.Builder().url(postUrl("/auth/google/callback")).post(body.toRequestBody("application/json".toMediaType())).build()
                refreshClient.newCall(request).execute().use { response ->
                    when {
                        response.isSuccessful -> {
                            val bodyStr = response.body.string()
                            if (bodyStr.isBlank()) {
                                AuthResult.Error("Пустой ответ сервера")
                            } else {
                                val json = runCatching { JSONObject(bodyStr) }.getOrNull()
                                if (json == null) {
                                    AuthResult.Error("Некорректный ответ сервера")
                                } else {
                                    val userId = json.optString("userId", "")
                                    val accessToken = json.optString("accessToken", "")
                                    val refreshToken = json.optString("refreshToken", "")
                                    if (userId.isBlank() || accessToken.isBlank()) {
                                        AuthResult.Error("Некорректный ответ сервера")
                                    } else {
                                        val expiresIn = json.optLong("expiresIn", 0)
                                        val expiresAt = if (expiresIn > 0) System.currentTimeMillis() + (expiresIn * 1000) else 0
                                        val session = AuthSession(
                                            userId = userId,
                                            email = json.optString("email", ""),
                                            accessToken = accessToken,
                                            refreshToken = refreshToken,
                                            expiresAt = expiresAt
                                        )
                                        tokenStorage.save(session)
                                        AuthResult.Success(session)
                                    }
                                }
                            }
                        }
                        response.code == 400 -> {
                            val errBody = response.body.string()
                            val errMsg = if (errBody.isNotBlank()) {
                                runCatching { JSONObject(errBody).optString("error", "Ошибка авторизации Google") }.getOrDefault("Ошибка авторизации Google")
                            } else "Ошибка авторизации Google"
                            AuthResult.Error(errMsg)
                        }
                        response.code == 401 -> AuthResult.Error("Неверный токен Google")
                        else -> AuthResult.Error("Ошибка сервера: ${response.code}")
                    }
                }
            } catch (e: IOException) {
                AuthResult.Error("Нет соединения с сервером")
            } catch (e: Exception) {
                AuthResult.Error("Ошибка обмена токена Google: ${e.message}")
            }
        }
    }

    suspend fun refreshSession(): Boolean {
        val session = tokenStorage.load() ?: return false
        if (baseUrl.isBlank()) return true

        return withContext(Dispatchers.IO) {
            try {
                val body = JSONObject().put("refreshToken", session.refreshToken).toString()
                val request = Request.Builder().url(postUrl("/auth/refresh")).post(body.toRequestBody("application/json".toMediaType())).build()
                refreshClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        tokenStorage.clear()
                        _logoutChannel.trySend(Unit)
                        false
                    } else {
                        val json = JSONObject(response.body.string())
                        val expiresIn = json.optLong("expiresIn", 0)
                        val expiresAt = if (expiresIn > 0) System.currentTimeMillis() + (expiresIn * 1000) else 0
                        val refreshed = session.copy(
                            accessToken = json.getString("accessToken"),
                            refreshToken = json.optString("refreshToken", session.refreshToken),
                            expiresAt = expiresAt
                        )
                        tokenStorage.save(refreshed)
                        true
                    }
                }
            } catch (e: Exception) {
                tokenStorage.clear()
                _logoutChannel.trySend(Unit)
                false
            }
        }
    }

    fun logout() {
        tokenStorage.clear()
        _logoutChannel.trySend(Unit)
    }

    fun logoutAndClearAll() {
        tokenStorage.clear()
        _logoutChannel.trySend(Unit)
    }

    fun addInterceptor(interceptor: okhttp3.Interceptor) {
        httpClient = httpClient.newBuilder().addInterceptor(interceptor).build()
    }

    fun setAuthenticator(authenticator: Authenticator) {
        httpClient = httpClient.newBuilder().authenticator(authenticator).build()
    }

    private fun postUrl(path: String): String = baseUrl.trimEnd('/') + path

    private fun getUrl(path: String): String = baseUrl.trimEnd('/') + path

    fun generateCodeVerifier(): String {
        val random = SecureRandom()
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun generateCodeChallenge(codeVerifier: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(codeVerifier.toByteArray())
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun generateState(): String {
        val random = SecureRandom()
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}
