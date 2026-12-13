package com.akira.island.service

import android.content.Context
import android.content.pm.PackageManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

/**
 * Прячет системные часы и значки уведомлений в строке состояния через Shizuku, чтобы их место занял остров.
 *
 * Системная служба строки состояния принимает флаги «скрыть» только от обладателя привилегии STATUS_BAR;
 * у оболочки (shell) она есть, и Shizuku одалживает нам её права. Флаги привязаны к [token]: пока наш процесс
 * жив, часы скрыты, а если процесс убит, система сама возвращает строку состояния в прежний вид.
 */
object StatusBarHider {
    private const val TAG = "StatusBarHider"
    private const val FLAG_NOTIFICATION_ICONS = 0x00020000
    private const val FLAG_CLOCK = 0x00800000
    private const val FLAG_SYSTEM_INFO = 0x00100000
    private const val REQUEST_CODE = 4107

    private val token = Binder()
    private val lock = Any()
    private var service: Any? = null
    private var bypassed = false
    private var started = false
    private var permissionAsked = false
    private var wanted = false
    private var wantedSystemInfo = false
    private var app: Context? = null

    private val hiddenState = MutableStateFlow(false)
    private val problemState = MutableStateFlow<String?>(null)
    private var lastError: String? = null

    /** true, пока системные часы действительно скрыты: тогда и нужно рисовать свои. */
    val hidden: StateFlow<Boolean> = hiddenState

    /** Почему часы не скрылись (по-русски, для показа пользователю); null — всё в порядке или скрытие не нужно. */
    val problem: StateFlow<String?> = problemState

    private val onBinder = Shizuku.OnBinderReceivedListener { sync() }
    private val onDead = Shizuku.OnBinderDeadListener {
        synchronized(lock) { service = null }
        hiddenState.value = false
    }
    private val onPermission = Shizuku.OnRequestPermissionResultListener { _, _ -> sync() }

    fun start(context: Context) {
        if (started) return
        started = true
        app = context.applicationContext
        Shizuku.addBinderReceivedListenerSticky(onBinder)
        Shizuku.addBinderDeadListener(onDead)
        Shizuku.addRequestPermissionResultListener(onPermission)
    }

    /** Хотим ли мы сейчас, чтобы системные часы были скрыты. */
    fun setWanted(on: Boolean, systemInfo: Boolean = false) {
        wanted = on
        wantedSystemInfo = on && systemInfo
        sync()
    }

    /** Служба останавливается: возвращаем строку состояния как была. */
    fun release() {
        wanted = false
        wantedSystemInfo = false
        if (started && isGranted()) write(false)
        hiddenState.value = false
        if (started) {
            runCatching { Shizuku.removeBinderReceivedListener(onBinder) }
            runCatching { Shizuku.removeBinderDeadListener(onDead) }
            runCatching { Shizuku.removeRequestPermissionResultListener(onPermission) }
        }
        started = false
        permissionAsked = false
    }

    private fun isAlive(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    private fun isGranted(): Boolean = runCatching {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    private fun sync() {
        if (!started) return
        if (!isAlive()) {
            hiddenState.value = false
            problemState.value = if (wanted) "Shizuku не запущен: запусти его, чтобы скрыть системные часы" else null
            return
        }
        if (!isGranted()) {
            hiddenState.value = false
            if (!wanted) {
                problemState.value = null
                return
            }
            val denied = runCatching { Shizuku.shouldShowRequestPermissionRationale() }.getOrDefault(false)
            problemState.value = if (denied) "В Shizuku запрещён доступ для приложения: разреши его в списке приложений"
                else "Разреши доступ в окне Shizuku"
            if (!permissionAsked && !denied) {
                permissionAsked = true
                runCatching { Shizuku.requestPermission(REQUEST_CODE) }
            }
            return
        }
        val ok = write(wanted)
        hiddenState.value = ok && wanted
        problemState.value = when {
            !wanted -> null
            ok -> null
            else -> "Не удалось скрыть системные часы: ${lastError ?: "неизвестная ошибка"}"
        }
    }

    private fun write(hide: Boolean): Boolean = synchronized(lock) {
        runCatching {
            if (!bypassed && Build.VERSION.SDK_INT >= 28) bypassed = HiddenApiBypass.addHiddenApiExemptions("L")
            val statusBar = service ?: connect().also { service = it }
            val systemInfo = if (wantedSystemInfo) FLAG_SYSTEM_INFO else 0
            disable(statusBar, if (hide) FLAG_CLOCK or FLAG_NOTIFICATION_ICONS or systemInfo else 0)
            true
        }.getOrElse { error ->
            Log.w(TAG, "Не удалось выставить флаги строки состояния (hide=$hide)", error)
            val cause = (error as? java.lang.reflect.InvocationTargetException)?.targetException ?: error
            lastError = "${cause.javaClass.simpleName}: ${cause.message}".take(160)
            service = null
            false
        }
    }

    private fun connect(): Any {
        val binder = ShizukuBinderWrapper(SystemServiceHelper.getSystemService("statusbar"))
        return Class.forName("com.android.internal.statusbar.IStatusBarService\$Stub")
            .getMethod("asInterface", IBinder::class.java)
            .invoke(null, binder) ?: error("IStatusBarService недоступна")
    }

    private fun disable(statusBar: Any, flags: Int) {
        val pkg = app?.packageName ?: "com.akira.island"
        val plain = runCatching {
            statusBar.javaClass.getMethod(
                "disable", Int::class.javaPrimitiveType, IBinder::class.java, String::class.java,
            )
        }.getOrNull()
        if (plain != null) {
            plain.invoke(statusBar, flags, token, pkg)
            return
        }
        statusBar.javaClass.getMethod(
            "disableForUser",
            Int::class.javaPrimitiveType, IBinder::class.java, String::class.java, Int::class.javaPrimitiveType,
        ).invoke(statusBar, flags, token, pkg, Process.myUserHandle().hashCode())
    }
}
