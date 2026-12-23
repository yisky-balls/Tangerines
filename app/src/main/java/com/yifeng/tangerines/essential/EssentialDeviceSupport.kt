package com.yifeng.tangerines.essential

import android.os.Build

/**
 * Rileva se il dispositivo appartiene alla famiglia Nothing (Nothing Phone / CMF by Nothing).
 * La rimappatura hardware dell'Essential Key viene abilitata esclusivamente su questi dispositivi.
 */
object EssentialDeviceSupport {

    fun isNothingDevice(): Boolean = isNothingFamily(
        manufacturer = Build.MANUFACTURER.orEmpty(),
        brand = Build.BRAND.orEmpty(),
        model = Build.MODEL.orEmpty()
    )

    fun deviceDisplayName(): String {
        val mfg = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        return when {
            mfg.isBlank() && model.isBlank() -> "Dispositivo sconosciuto"
            model.startsWith(mfg, ignoreCase = true) -> model
            mfg.isBlank() -> model
            model.isBlank() -> mfg
            else -> "$mfg · $model"
        }
    }

    internal fun isNothingFamily(
        manufacturer: String,
        brand: String,
        model: String
    ): Boolean {
        val mfg = manufacturer.trim()
        val brd = brand.trim()
        val mdl = model.trim()
        return mfg.contains("nothing", ignoreCase = true) ||
            brd.contains("nothing", ignoreCase = true) ||
            brd.equals("cmf", ignoreCase = true) ||
            mdl.contains("nothing", ignoreCase = true) ||
            mdl.startsWith("cmf", ignoreCase = true)
    }
}
