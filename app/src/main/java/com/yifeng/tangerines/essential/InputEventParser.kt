package com.yifeng.tangerines.essential

data class InputDeviceDescriptor(
    val path: String,
    val name: String,
    val keyCodes: Set<Int>
) {
    fun displayLabel(): String = if (name.isNotBlank()) "$path · $name" else path
}

data class RawInputEvent(
    val type: Int,
    val code: Int,
    val value: Int
)

/**
 * Parser puro (testabile su JVM) per output di `getevent -p` e frame binari Linux `struct input_event`.
 */
object InputEventParser {

    const val EV_KEY = 1
    const val VALUE_UP = 0
    const val VALUE_DOWN = 1
    const val VALUE_REPEAT = 2

    private val DEVICE_PATH_REGEX = Regex("""add device \d+:\s+(/dev/input/event\d+)""")
    private val DEVICE_NAME_REGEX = Regex("""name:\s+"([^"]*)"""")
    private val HEX_CODE_REGEX = Regex("""\b([0-9a-fA-F]{4})\b""")

    fun parseGeteventDevices(output: String): List<InputDeviceDescriptor> {
        val result = mutableListOf<InputDeviceDescriptor>()
        var currentPath: String? = null
        var currentName = ""
        val currentKeys = linkedSetOf<Int>()
        var readingKeyBlock = false

        fun flush() {
            val path = currentPath ?: return
            result += InputDeviceDescriptor(
                path = path,
                name = currentName,
                keyCodes = currentKeys.toSet()
            )
        }

        output.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            val devMatch = DEVICE_PATH_REGEX.find(trimmed)
            if (devMatch != null) {
                flush()
                currentPath = devMatch.groupValues[1]
                currentName = ""
                currentKeys.clear()
                readingKeyBlock = false
                return@forEach
            }

            if (currentPath == null) return@forEach

            val nameMatch = DEVICE_NAME_REGEX.find(trimmed)
            if (nameMatch != null) {
                currentName = nameMatch.groupValues[1]
                readingKeyBlock = false
                return@forEach
            }

            if (trimmed.startsWith("KEY (0001):")) {
                readingKeyBlock = true
                val afterColon = trimmed.substringAfter(':')
                HEX_CODE_REGEX.findAll(afterColon).forEach { m ->
                    m.groupValues[1].toIntOrNull(16)?.let { currentKeys.add(it) }
                }
                return@forEach
            }

            if (readingKeyBlock) {
                // Una riga di continuazione contiene solo codici hex (es. "0073  00fa")
                if (trimmed.isNotEmpty() && !trimmed.contains(':') && trimmed.all { it.isWhitespace() || it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' || it == '*' }) {
                    HEX_CODE_REGEX.findAll(trimmed).forEach { m ->
                        m.groupValues[1].toIntOrNull(16)?.let { currentKeys.add(it) }
                    }
                } else {
                    readingKeyBlock = false
                }
            }
        }
        flush()
        return result
    }

    fun selectEssentialKeyDevice(
        devices: List<InputDeviceDescriptor>,
        targetScanCode: Int
    ): InputDeviceDescriptor? {
        if (devices.isEmpty()) return null

        // 1. Dispositivo che dichiara esplicitamente lo scanCode (es. 00fa = 250 su gpio-keys)
        val exactMatches = devices.filter { targetScanCode in it.keyCodes }
        if (exactMatches.isNotEmpty()) {
            exactMatches.firstOrNull { it.name.contains("gpio", ignoreCase = true) }?.let { return it }
            exactMatches.firstOrNull { !it.name.contains("jack", ignoreCase = true) }?.let { return it }
            return exactMatches.first()
        }

        // 2. Fallback per nome tipico Nothing/Qualcomm: gpio-keys
        devices.firstOrNull { it.name.equals("gpio-keys", ignoreCase = true) }?.let { return it }
        devices.firstOrNull {
            it.name.contains("gpio", ignoreCase = true) && it.name.contains("key", ignoreCase = true)
        }?.let { return it }

        // 3. Fallback generico su qualsiasi dispositivo hardware con tasti non-touch / non-jack
        return devices.firstOrNull { dev ->
            dev.keyCodes.isNotEmpty() &&
                !dev.name.contains("jack", ignoreCase = true) &&
                !dev.name.contains("ts", ignoreCase = true) &&
                !dev.name.contains("pwrkey", ignoreCase = true) &&
                !dev.name.contains("qwerty", ignoreCase = true)
        }
    }

    /**
     * Decodifica un frame binario Linux `struct input_event` (little-endian).
     * - 64-bit (arm64/x86_64): 24 byte -> timeval(16), type(2), code(2), value(4)
     * - 32-bit (arm32/x86):    16 byte -> timeval(8),  type(2), code(2), value(4)
     */
    fun decodeInputEvent(buffer: ByteArray, is64Bit: Boolean): RawInputEvent? {
        val frameSize = if (is64Bit) 24 else 16
        if (buffer.size < frameSize) return null
        val offset = if (is64Bit) 16 else 8
        val type = (buffer[offset].toInt() and 0xFF) or
            ((buffer[offset + 1].toInt() and 0xFF) shl 8)
        val code = (buffer[offset + 2].toInt() and 0xFF) or
            ((buffer[offset + 3].toInt() and 0xFF) shl 8)
        val value = (buffer[offset + 4].toInt() and 0xFF) or
            ((buffer[offset + 5].toInt() and 0xFF) shl 8) or
            ((buffer[offset + 6].toInt() and 0xFF) shl 16) or
            ((buffer[offset + 7].toInt() and 0xFF) shl 24)
        return RawInputEvent(type = type, code = code, value = value)
    }
}
