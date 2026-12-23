package com.yifeng.tangerines.essential

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Servizio Accessibilità minimale (canRetrieveWindowContent=false) per intercettare
 * la pressione lunga dell'Essential Key su Nothing Phone (a) a schermo acceso e garantire
 * l'esenzione microfono in background per Android 14-17.
 */
class EssentialKeyAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (!EssentialDeviceSupport.isNothingDevice()) {
            EssentialKeyBus.setServiceConnected(false)
            return
        }
        EssentialKeyBus.setServiceConnected(true)
        EssentialKeyController.ensureObservingSettings(applicationContext)
        EssentialShizukuBridge.init(applicationContext)
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!EssentialDeviceSupport.isNothingDevice()) return false
        val isDown = when (event.action) {
            KeyEvent.ACTION_DOWN -> true
            KeyEvent.ACTION_UP -> false
            else -> return false
        }
        return EssentialKeyController.handleKeyEvent(
            context = applicationContext,
            scanCode = event.scanCode,
            keyCode = event.keyCode,
            isDown = isDown,
            repeatCount = event.repeatCount,
            source = KeyEventSource.ACCESSIBILITY
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() {
        EssentialKeyController.onInterrupt()
    }

    override fun onDestroy() {
        EssentialKeyController.onInterrupt()
        EssentialKeyBus.setServiceConnected(false)
        super.onDestroy()
    }

    companion object {
        fun isEnabledInSystemSettings(context: Context): Boolean {
            if (EssentialKeyBus.isServiceConnected.value) return true
            val enabledServices = runCatching {
                Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                )
            }.getOrNull().orEmpty()
            val expectedSuffix = "/${EssentialKeyAccessibilityService::class.java.name}"
            val shortSuffix = "/.essential.EssentialKeyAccessibilityService"
            return enabledServices.split(':').any { entry ->
                entry.contains(context.packageName) &&
                    (entry.endsWith(expectedSuffix) || entry.endsWith(shortSuffix))
            }
        }
    }
}
