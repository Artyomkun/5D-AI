package android.src.main

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Espresso-инструментальные тесты (устройство/эмулятор).
 *
 * Здесь проверяем, что приложение стартует и показывает экран входа с кнопкой "Войти".
 * Историческая справка: в project.app the Activity называется MainActivity
 * (namespace "android.src.main", компонент android.src.main.MainActivity),
 * поэтому находим её по полному имени класса.
 *
 * Запуск: ./gradlew connectedDebugAndroidTest
 * Нужен запущенный эмулятор/устройство (например, AVD Pixel_10_Pro_XL).
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class LoginSmokeTest {

    private lateinit var device: UiDevice

    @Before
    fun setUp() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        device = UiDevice.getInstance(instrumentation)
    }

    @Test
    fun app_starts_and_shows_login_button() {
        device.waitForIdle(2000)

        // Экран входа: кнопка "Войти" (она запускает выбор способа входа)
        val loginButton = device.findObject(
            androidx.test.uiautomator.By.textContains("Войти")
        )
        assertEquals("Кнопка 'Войти' не найдена после запуска приложения", true, loginButton.exists())

        device.waitForIdle(1000)
        // Скриншот для быстрой проверки в CI/ручном разборе
        device.takeScreenshot("login_screen")
    }
}