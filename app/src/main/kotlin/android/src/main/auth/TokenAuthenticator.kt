package android.src.main.auth

import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import kotlinx.coroutines.runBlocking

class TokenAuthenticator(
    private val authRepository: AuthRepository
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        if (authAttempts(response) >= 2) return null
        val refreshed = runBlocking {
            authRepository.refreshSession()
        }
        return if (refreshed) {
            response.request.newBuilder()
                .header("Authorization", "Bearer ${authRepository.currentSession()?.accessToken}")
                .build()
        } else {
            authRepository.logout()
            null
        }
    }

    private fun authAttempts(response: Response): Int {
        var count = 0
        var r: Response? = response
        while (r != null) {
            r = r.priorResponse
            count++
        }
        return count
    }
}
