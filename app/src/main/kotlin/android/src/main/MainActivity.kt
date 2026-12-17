package android.src.main

import android.app.AlertDialog
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import android.src.main.auth.AuthInterceptor
import android.src.main.auth.AuthRepository
import android.src.main.auth.KeystoreTokenStorage
import android.src.main.auth.SmtpAutoConfig
import android.src.main.auth.SmtpConfigCrypto
import android.src.main.auth.TokenAuthenticator
import android.src.main.data.AppDatabase
import android.src.main.data.SmtpConfigEntity
import android.src.main.data.SmtpDao
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import kotlinx.coroutines.launch

class MainActivity: AppCompatActivity() {
    lateinit var authRepository: AuthRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        initAuth()
        if (savedInstanceState == null) {
            showInitialFragment()
        }
    }

    private fun initAuth() {
        val tokenStorage = KeystoreTokenStorage(applicationContext)
        val appDatabase = AppDatabase.getInstance(applicationContext)
        val smtpDao: SmtpDao = appDatabase.smtpDao()
        val smtpCrypto = SmtpConfigCrypto(applicationContext)

        authRepository = AuthRepository(tokenStorage, smtpDao, smtpCrypto).apply {
            addInterceptor(AuthInterceptor(tokenStorage))
        }
        authRepository.setAuthenticator(TokenAuthenticator(authRepository))

        lifecycleScope.launch {
            for (event in authRepository.logoutChannel) {
                supportFragmentManager.beginTransaction().setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out).replace(R.id.container, StartFragment()).commit()
            }
        }
    }

    private fun requestSmtpPassword(smtpDao: SmtpDao, smtpCrypto: SmtpConfigCrypto) {
        val from = SmtpAutoConfig.DEFAULT_FROM
        val settings = SmtpAutoConfig.settingsForEmail(from)

        val passInput = EditText(this).apply {
            hint = "Пароль SMTP (пароль приложения)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            passInput.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            addView(passInput)
        }

        AlertDialog.Builder(this).setTitle("Настройка SMTP").setMessage(
            "Хост: ${settings.host}:${settings.port}\n" +
            "Отправитель: $from\n" +
            "Введите пароль приложения для отправки кодов подтверждения:"
        ).setView(container).setCancelable(false).setPositiveButton("Сохранить") { _, _ ->
            val pass = passInput.text.toString().trim()
            if (pass.isBlank()) {
                requestSmtpPassword(smtpDao, smtpCrypto)
                return@setPositiveButton
            }

            val encryptedPass = smtpCrypto.encrypt(pass)
            lifecycleScope.launch {
                smtpDao.saveConfig(
                    SmtpConfigEntity(
                        id = "smtp_config",
                        host = settings.host,
                        port = settings.port,
                        user = settings.from,
                        pass = encryptedPass,
                        from = settings.from
                    )
                )
            }
        }.show()
    }

    private fun showInitialFragment() {
        val fragment = if (authRepository.isLoggedIn()) DetailedFragment() else StartFragment()
        supportFragmentManager.beginTransaction().replace(R.id.container, fragment).commit()
    }
}
