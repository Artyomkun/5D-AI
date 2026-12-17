package android.src.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.animation.ValueAnimator
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import android.src.main.auth.AuthRepository
import android.src.main.auth.AuthResult
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class StartFragment: Fragment() {
    private val authRepository: AuthRepository by lazy {
        (requireActivity() as MainActivity).authRepository
    }

    private var oauthCodeVerifier: String? = null
    private var oauthState: String? = null

    private lateinit var btnLogin: Button
    private lateinit var btnGoogle: Button
    private lateinit var btnGithub: Button
    private lateinit var etEmail: EditText
    private var pendingOtpEmail: String? = null
    private lateinit var etCode: EditText
    private lateinit var btnSubmitEmail: Button
    private lateinit var tvOr: TextView
    private lateinit var tvBackToEmail: TextView
    private lateinit var etGuestMessage: EditText
    private lateinit var btnGuestSend: ImageButton
    private var isOtpStage2 = false
    private var otpChallengeId: String? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_start, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        savedInstanceState?.let {
            isOtpStage2 = it.getBoolean("isOtpStage2", false)
            otpChallengeId = it.getString("otpChallengeId")
            pendingOtpEmail = it.getString("pendingOtpEmail")
        }

        btnLogin = view.findViewById(R.id.btnLogin)
        btnGoogle = view.findViewById(R.id.btnGoogle)
        btnGithub = view.findViewById(R.id.btnGithub)
        etEmail = view.findViewById(R.id.etEmail)
        etCode = view.findViewById(R.id.etCode)
        btnSubmitEmail = view.findViewById(R.id.btnSubmitEmail)
        tvOr = view.findViewById(R.id.tvOr)
        tvBackToEmail = view.findViewById(R.id.tvBackToEmail)
        etGuestMessage = view.findViewById(R.id.etGuestMessage)
        btnGuestSend = view.findViewById(R.id.btnGuestSend)

        startLoginShimmer()

        btnLogin.setOnClickListener {
            showLoginOptions()
        }

        btnGoogle.setOnClickListener {
            signInWithGoogle()
        }

        btnGithub.setOnClickListener {
            startOAuthFlow("github")
        }

        btnSubmitEmail.setOnClickListener {
            if (isOtpStage2) {
                val code = etCode.text.toString().trim()
                if (code.isEmpty()) {
                    etCode.error = "Введите код из письма"
                    return@setOnClickListener
                }
                if (code.length != 6) {
                    etCode.error = "Код должен содержать 6 цифр"
                    return@setOnClickListener
                }
                etCode.error = null
                btnSubmitEmail.isEnabled = false
                btnSubmitEmail.text = "Войти..."
                if (otpChallengeId == null) {
                    etCode.error = "Сессия истекла, отправьте код повторно"
                    btnSubmitEmail.isEnabled = true
                    btnSubmitEmail.text = "Отправить код"
                    return@setOnClickListener
                }
                viewLifecycleOwner.lifecycleScope.launch {
                    when (val result = authRepository.verifyOtp(otpChallengeId!!, code)) {
                        is AuthResult.Success -> openChat(null)
                        is AuthResult.Error -> {
                            btnSubmitEmail.isEnabled = true
                            btnSubmitEmail.text = "Войти"
                            etCode.error = result.message
                        }
                        else -> {
                            btnSubmitEmail.isEnabled = true
                            btnSubmitEmail.text = "Войти"
                            etCode.error = "Неожиданный ответ сервера"
                        }
                    }
                }
            } else {
                val email = etEmail.text.toString().trim()
                if (email.isEmpty()) {
                    etEmail.error = "Введите email"
                    return@setOnClickListener
                }
                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    etEmail.error = "Неверный формат email"
                    return@setOnClickListener
                }
                etEmail.error = null
                btnSubmitEmail.isEnabled = false
                btnSubmitEmail.text = "Отправка..."
                viewLifecycleOwner.lifecycleScope.launch {
                    when (val result = authRepository.requestOtp(email)) {
                        is AuthResult.OtpChallenge -> {
                            otpChallengeId = result.challengeId
                            showOtpStage2(result.email)
                            btnSubmitEmail.isEnabled = true
                            btnSubmitEmail.text = "Войти"
                            requireContext().applicationContext?.let {
                                Toast.makeText(it, "Код отправлен на ${result.email}", Toast.LENGTH_LONG).show()
                            }
                        }
                        is AuthResult.Error -> {
                            btnSubmitEmail.isEnabled = true
                            btnSubmitEmail.text = "Отправить код"
                            etEmail.error = result.message
                        }
                        else -> {
                            btnSubmitEmail.isEnabled = true
                            btnSubmitEmail.text = "Отправить код"
                            etEmail.error = "Неизвестный ответ сервера"
                        }
                    }
                }
            }
        }

        tvBackToEmail.setOnClickListener {
            showOtpStage1()
        }

        btnGuestSend.setOnClickListener {
            val text = etGuestMessage.text.toString().trim()
            if (text.isEmpty()) return@setOnClickListener
            openChat(text)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("isOtpStage2", isOtpStage2)
        outState.putString("otpChallengeId", otpChallengeId)
        outState.putString("pendingOtpEmail", pendingOtpEmail)
    }

    private fun startLoginShimmer() {
        val container = view?.findViewById<FrameLayout>(
            R.id.loginButtonContainer
        ) ?: return

        val shimmer = container.findViewById<View>(
            R.id.btnLoginShimmer
        )

        shimmer.post {
            val containerWidth = container.width.toFloat()
            val shimmerWidth = shimmer.width.toFloat()

            if (containerWidth <= 0f || shimmerWidth <= 0f) return@post

            shimmer.translationX = -shimmerWidth

            ValueAnimator.ofFloat(
                -shimmerWidth,
                containerWidth
            ).apply {
                duration = 2000L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()

                addUpdateListener { animation ->
                    shimmer.translationX = animation.animatedValue as Float
                }

                start()
            }
        }
    }

    private fun showLoginOptions() {
        btnLogin.visibility = View.GONE
        etGuestMessage.visibility = View.GONE
        btnGuestSend.visibility = View.GONE
        btnGoogle.visibility = View.VISIBLE
        btnGithub.visibility = View.VISIBLE
        tvOr.visibility = View.VISIBLE
        etEmail.visibility = View.VISIBLE
        btnSubmitEmail.visibility = View.VISIBLE
        etCode.visibility = View.GONE
        tvBackToEmail.visibility = View.GONE
        isOtpStage2 = false
        otpChallengeId = null
        btnSubmitEmail.text = "Отправить код"
    }

    private fun showOtpStage2(email: String) {
        pendingOtpEmail = email
        etEmail.visibility = View.GONE
        tvOr.visibility = View.GONE
        btnGoogle.visibility = View.GONE
        btnGithub.visibility = View.GONE
        etCode.visibility = View.VISIBLE
        tvBackToEmail.visibility = View.VISIBLE
        btnSubmitEmail.visibility = View.VISIBLE
        btnSubmitEmail.text = "Войти"
        isOtpStage2 = true
    }

    private fun showOtpStage1() {
        etEmail.visibility = View.VISIBLE
        etCode.visibility = View.GONE
        tvOr.visibility = View.VISIBLE
        btnGoogle.visibility = View.VISIBLE
        btnGithub.visibility = View.VISIBLE
        tvBackToEmail.visibility = View.GONE
        btnSubmitEmail.visibility = View.VISIBLE
        etCode.text.clear()
        btnSubmitEmail.text = "Отправить код"
        isOtpStage2 = false
        otpChallengeId = null
    }

    private fun signInWithGoogle() {
        val serverClientId = requireContext().getString(R.string.default_web_client_id)
        if (serverClientId.startsWith("YOUR_")) {
            requireContext().applicationContext?.let {
                Toast.makeText(it, "Настройте default_web_client_id в strings.xml", Toast.LENGTH_LONG).show()
            }
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val googleIdOption = GetGoogleIdOption.Builder().setServerClientId(serverClientId).setFilterByAuthorizedAccounts(false).setAutoSelectEnabled(false).build()
                val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
                val result = withContext(Dispatchers.IO) {
                    CredentialManager.create(requireContext()).getCredential(
                        request = request,
                        context = requireContext()
                    )
                }

                val credential = result.credential
                if (credential is androidx.credentials.CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data)
                    val idToken = googleIdToken.idToken
                    if (idToken.isNotBlank()) {
                        when (val result = authRepository.exchangeGoogleIdToken(idToken)) {
                            is AuthResult.Success -> openChat(null)
                            is AuthResult.Error -> {
                                requireContext().applicationContext?.let {
                                    Toast.makeText(it, result.message, Toast.LENGTH_LONG).show()
                                }
                            }
                            else -> {
                                requireContext().applicationContext?.let {
                                    Toast.makeText(it, "Неизвестный ответ сервера", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                }
            } catch (e: GetCredentialException) {
                requireContext().applicationContext?.let {
                    Toast.makeText(it, "Google sign-in failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun startOAuthFlow(provider: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val result = authRepository.getOAuthAuthorizeUrl(provider)) {
                is AuthResult.OAuthUrl -> {
                    val state = authRepository.generateState()
                    val codeVerifier = authRepository.generateCodeVerifier()
                    oauthState = state
                    oauthCodeVerifier = codeVerifier
                    val codeChallenge = authRepository.generateCodeChallenge(codeVerifier)
                    val fullUrl = result.authorizationUrl.replace("response_type=code", "response_type=code&code_challenge=$codeChallenge&code_challenge_method=S256").replace(Regex("state=[^&]*"), "state=$state")
                    openOAuthWebView(fullUrl, provider)
                }
                is AuthResult.Error -> {
                    requireContext().applicationContext?.let {
                        Toast.makeText(it, result.message, Toast.LENGTH_LONG).show()
                    }
                }
                else -> {
                    requireContext().applicationContext?.let {
                        Toast.makeText(it, "Неизвестный ответ сервера", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun openOAuthWebView(authUrl: String, provider: String) {
        if (!isAdded) return
        val capturedState = oauthState
        val capturedCodeVerifier = oauthCodeVerifier
        val webView = WebView(requireContext()).apply {
            webViewClient = object: WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest
                ): Boolean {
                    val redirectUrl = request.url.toString()

                    if (redirectUrl.startsWith("ai.app://oauth/callback")) {
                        val uri = request.url
                        val code = uri.getQueryParameter("code")
                        val returnedState = uri.getQueryParameter("state")
                        val error = uri.getQueryParameter("error")

                        if (error != null) {
                            requireContext().applicationContext?.let {
                                Toast.makeText(it, "Ошибка авторизации: $error", Toast.LENGTH_LONG).show()
                            }
                            return true
                        }

                        if (returnedState != capturedState) {
                            requireContext().applicationContext?.let {
                                Toast.makeText(it, "Неверный state параметр", Toast.LENGTH_LONG).show()
                            }
                            return true
                        }

                        if (code != null && returnedState != null && capturedCodeVerifier != null) {
                            viewLifecycleOwner.lifecycleScope.launch {
                                when (
                                    val result = authRepository.exchangeOAuthCode(
                                        provider,
                                        code,
                                        capturedCodeVerifier,
                                        returnedState
                                    )
                                ) {
                                    is AuthResult.Success -> openChat(null)

                                    is AuthResult.Error -> {
                                        requireContext().applicationContext?.let {
                                            Toast.makeText(it, result.message, Toast.LENGTH_LONG).show()
                                        }
                                    }

                                    else -> {
                                        requireContext().applicationContext?.let {
                                            Toast.makeText(it, "Неизвестный ответ сервера", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            }
                        }

                        return true
                    }

                    return false
                }
            }
            settings.domStorageEnabled = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            loadUrl(authUrl)
        }

        androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle("Вход через $provider").setView(webView).setNegativeButton("Отмена") { _, _ -> }.create().show()
    }

    private fun openChat(guestMessage: String?) {
        if (!isAdded) return
        val args = Bundle().apply { if (!guestMessage.isNullOrEmpty()) putString("guest_message", guestMessage) }
        val fragment = DetailedFragment().apply { arguments = args }
        parentFragmentManager.beginTransaction().setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out).replace(R.id.container, fragment).commit()
    }
}
