package com.yifeng.tangerines.essential

import android.os.Process
import androidx.annotation.Keep
import java.io.FileInputStream
import java.io.InterruptedIOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/**
 * Shizuku UserService eseguito con privilegi `shell` (UID 2000, gruppo `input`).
 * Legge direttamente `/dev/input/eventX` (es. `/dev/input/event4 · gpio-keys`) in modalità raw
 * senza buffering, permettendo di intercettare l'Essential Key anche a schermo spento.
 */
@Keep
class EssentialShizukuUserService @Keep constructor() : IEssentialKeyMonitor.Stub() {

    private val running = AtomicBoolean(false)

    @Volatile
    private var targetScanCode: Int = 250

    @Volatile
    private var captureAnyKey: Boolean = false

    @Volatile
    private var callback: IEssentialKeyCallback? = null

    @Volatile
    private var activeDeviceInfo: String = ""

    @Volatile
    private var activeStream: FileInputStream? = null

    @Volatile
    private var readerThread: Thread? = null

    override fun startMonitoring(
        targetScanCode: Int,
        captureAnyKey: Boolean,
        callback: IEssentialKeyCallback?
    ) {
        this.targetScanCode = targetScanCode
        this.captureAnyKey = captureAnyKey
        this.callback = callback

        stopReaderInternal()

        val descriptor = discoverEssentialDevice(targetScanCode)
        if (descriptor == null) {
            activeDeviceInfo = ""
            notifyState(
                listening = false,
                devicePath = "",
                detail = "Nessun nodo /dev/input/event* gpio-keys trovato."
            )
            return
        }

        activeDeviceInfo = descriptor.displayLabel()
        running.set(true)

        val thread = Thread(
            {
                runEvdevLoop(descriptor)
            },
            "tangerines-evdev-reader"
        ).apply {
            isDaemon = true
        }
        readerThread = thread
        thread.start()
    }

    override fun updateConfig(targetScanCode: Int, captureAnyKey: Boolean) {
        val previousScan = this.targetScanCode
        this.targetScanCode = targetScanCode
        this.captureAnyKey = captureAnyKey
        // Se cambia lo scanCode e non eravamo connessi o vogliamo riallineare il device,
        // riavvia il listener solo se non è già in esecuzione.
        if (!running.get() && callback != null && previousScan != targetScanCode) {
            startMonitoring(targetScanCode, captureAnyKey, callback)
        }
    }

    override fun stopMonitoring() {
        stopReaderInternal()
        notifyState(
            listening = false,
            devicePath = activeDeviceInfo,
            detail = "Listener schermo spento fermo."
        )
    }

    override fun getActiveDeviceInfo(): String = activeDeviceInfo

    override fun destroy() {
        stopReaderInternal()
        callback = null
        exitProcess(0)
    }

    private fun stopReaderInternal() {
        running.set(false)
        runCatching { activeStream?.close() }
        activeStream = null
        readerThread?.interrupt()
        readerThread = null
    }

    private fun runEvdevLoop(descriptor: InputDeviceDescriptor) {
        val is64Bit = Process.is64Bit()
        val frameSize = if (is64Bit) 24 else 16
        val frame = ByteArray(frameSize)

        try {
            FileInputStream(descriptor.path).use { stream ->
                activeStream = stream
                notifyState(
                    listening = true,
                    devicePath = descriptor.displayLabel(),
                    detail = "In ascolto hardware (${descriptor.path})"
                )

                while (running.get()) {
                    var offset = 0
                    while (offset < frameSize && running.get()) {
                        val read = stream.read(frame, offset, frameSize - offset)
                        if (read < 0) {
                            running.set(false)
                            break
                        }
                        offset += read
                    }
                    if (!running.get() || offset < frameSize) break

                    val ev = InputEventParser.decodeInputEvent(frame, is64Bit) ?: continue
                    if (ev.type != InputEventParser.EV_KEY) continue
                    if (ev.value != InputEventParser.VALUE_DOWN && ev.value != InputEventParser.VALUE_UP) {
                        continue
                    }

                    val isDown = ev.value == InputEventParser.VALUE_DOWN
                    val matched = captureAnyKey || ev.code == targetScanCode
                    if (matched) {
                        runCatching {
                            callback?.onHardwareKeyEvent(ev.code, isDown, System.currentTimeMillis())
                        }
                    }
                }
            }
        } catch (_: InterruptedIOException) {
            // Chiusura volontaria
        } catch (e: Exception) {
            if (running.get()) {
                notifyState(
                    listening = false,
                    devicePath = descriptor.displayLabel(),
                    detail = "Errore lettura ${descriptor.path}: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        } finally {
            activeStream = null
            running.set(false)
        }
    }

    private fun discoverEssentialDevice(scanCode: Int): InputDeviceDescriptor? {
        val output = runCatching {
            val proc = ProcessBuilder("/system/bin/getevent", "-p")
                .redirectErrorStream(true)
                .start()
            val text = proc.inputStream.bufferedReader().use { it.readText() }
            proc.waitFor()
            text
        }.getOrNull().orEmpty()

        val devices = InputEventParser.parseGeteventDevices(output)
        return InputEventParser.selectEssentialKeyDevice(devices, scanCode)
    }

    private fun notifyState(listening: Boolean, devicePath: String, detail: String) {
        runCatching {
            callback?.onListenerStateChanged(listening, devicePath, detail)
        }
    }
}
