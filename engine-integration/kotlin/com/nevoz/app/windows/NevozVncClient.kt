package com.nevoz.app.windows

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Small RFB 3.8 viewer for QEMU's loopback-only VNC display.
 * Uses RGB565 frames and reusable buffers to keep Android memory pressure low.
 */
class NevozVncClient(
    private val host: String,
    private val port: Int,
    private val listener: Listener
) {
    interface Listener {
        fun onConnected(width: Int, height: Int)
        fun onFrame(bitmap: Bitmap)
        fun onError(message: String)
        fun onDisconnected()
    }

    private val running = AtomicBoolean(false)
    private val writeLock = Any()

    companion object {
        private const val MAX_FRAME_PIXELS = 4_194_304L
        private const val MAX_FRAME_EDGE = 3072
        private const val BYTES_PER_PIXEL = 2
    }
    @Volatile private var socket: Socket? = null
    @Volatile private var input: DataInputStream? = null
    @Volatile private var output: DataOutputStream? = null
    @Volatile private var frameWidth = 1024
    @Volatile private var frameHeight = 768
    @Volatile private var frameBitmap: Bitmap? = null
    // Reused for every Raw rectangle; do not allocate large arrays for every screen update.
    private var frameBytes = ByteArray(0)
    private var framePixels = IntArray(0)

    fun connect() {
        if (!running.compareAndSet(false, true)) return
        Thread({ readLoop() }, "NEVOZ-VNC").start()
    }

    fun disconnect() {
        running.set(false)
        try { socket?.close() } catch (_: Exception) {}
        socket = null
        input = null
        output = null
    }

    private fun readLoop() {
        try {
            val connection = Socket()
            socket = connection
            connection.tcpNoDelay = true
            connection.connect(InetSocketAddress(host, port), 10_000)
            connection.soTimeout = 0
            val source = DataInputStream(connection.getInputStream())
            val sink = DataOutputStream(connection.getOutputStream())
            input = source
            output = sink

            val serverVersion = ByteArray(12)
            source.readFully(serverVersion)
            val version = String(serverVersion, Charsets.US_ASCII)
            if (!version.startsWith("RFB 003.")) throw IllegalStateException("Servidor VNC incompatível: " + version)
            synchronized(writeLock) {
                sink.write("RFB 003.008\n".toByteArray(Charsets.US_ASCII))
                sink.flush()
            }

            val securityCount = source.readUnsignedByte()
            if (securityCount == 0) {
                val length = source.readInt().coerceIn(0, 4096)
                val reason = ByteArray(length)
                source.readFully(reason)
                throw IllegalStateException("QEMU VNC recusou conexão: " + String(reason, Charsets.UTF_8))
            }
            val securityTypes = ByteArray(securityCount)
            source.readFully(securityTypes)
            if (!securityTypes.contains(1.toByte())) {
                throw IllegalStateException("QEMU VNC não oferece autenticação sem senha no loopback")
            }
            synchronized(writeLock) {
                sink.writeByte(1)
                sink.flush()
            }
            val result = source.readInt()
            if (result != 0) throw IllegalStateException("Falha no handshake VNC: " + result)

            synchronized(writeLock) {
                sink.writeByte(1) // shared session
                sink.flush()
            }

            frameWidth = source.readUnsignedShort()
            frameHeight = source.readUnsignedShort()
            validateFrameSize(frameWidth, frameHeight)
            val serverPixelFormat = ByteArray(16)
            source.readFully(serverPixelFormat)
            val nameLength = source.readInt().coerceIn(0, 8192)
            val desktopName = ByteArray(nameLength)
            source.readFully(desktopName)
            frameBitmap = Bitmap.createBitmap(frameWidth, frameHeight, Bitmap.Config.RGB_565)

            setPixelFormat()
            setEncodings()
            listener.onConnected(frameWidth, frameHeight)
            requestFrame(false)

            while (running.get()) {
                when (source.readUnsignedByte()) {
                    0 -> readFramebufferUpdate(source)
                    2 -> Unit // bell
                    3 -> readServerCutText(source)
                    else -> throw IllegalStateException("Mensagem VNC desconhecida")
                }
            }
        } catch (error: Exception) {
            if (running.get()) {
                Log.e("NEVOZ-VNC", "VNC connection failed", error)
                listener.onError(error.message ?: "Falha de conexão com o Windows")
            }
        } finally {
            running.set(false)
            try { socket?.close() } catch (_: Exception) {}
            socket = null
            input = null
            output = null
            listener.onDisconnected()
        }
    }

    private fun setPixelFormat() {
        val sink = output ?: return
        synchronized(writeLock) {
            sink.writeByte(0) // SetPixelFormat
            sink.writeByte(0); sink.writeByte(0); sink.writeByte(0)
            sink.writeByte(16) // bits per pixel
            sink.writeByte(16) // depth
            sink.writeByte(0)  // little endian
            sink.writeByte(1)  // true colour
            sink.writeShort(31); sink.writeShort(63); sink.writeShort(31)
            sink.writeByte(11); sink.writeByte(5); sink.writeByte(0)
            sink.writeByte(0); sink.writeByte(0); sink.writeByte(0)
            sink.flush()
        }
    }

    private fun setEncodings() {
        val sink = output ?: return
        synchronized(writeLock) {
            sink.writeByte(2) // SetEncodings
            sink.writeByte(0)
            sink.writeShort(2)
            sink.writeInt(0)       // Raw
            sink.writeInt(-223)    // DesktopSize
            sink.flush()
        }
    }

    private fun requestFrame(incremental: Boolean) {
        val sink = output ?: return
        synchronized(writeLock) {
            sink.writeByte(3)
            sink.writeByte(if (incremental) 1 else 0)
            sink.writeShort(0); sink.writeShort(0)
            sink.writeShort(frameWidth); sink.writeShort(frameHeight)
            sink.flush()
        }
    }

    private fun readFramebufferUpdate(source: DataInputStream) {
        source.readUnsignedByte() // padding
        val count = source.readUnsignedShort()
        var latest: Bitmap? = null

        repeat(count) {
            val x = source.readUnsignedShort()
            val y = source.readUnsignedShort()
            val width = source.readUnsignedShort()
            val height = source.readUnsignedShort()
            val encoding = source.readInt()

            when (encoding) {
                0 -> {
                    val pixelCount = width.toLong() * height.toLong()
                    if (width == 0 || height == 0 ||
                        width > MAX_FRAME_EDGE || height > MAX_FRAME_EDGE ||
                        pixelCount > MAX_FRAME_PIXELS ||
                        x + width > frameWidth || y + height > frameHeight) {
                        throw IllegalStateException("Tamanho de quadro VNC inválido")
                    }
                    val count = pixelCount.toInt()
                    val byteCount = count * BYTES_PER_PIXEL
                    if (frameBytes.size < byteCount) frameBytes = ByteArray(byteCount)
                    if (framePixels.size < count) framePixels = IntArray(count)
                    source.readFully(frameBytes, 0, byteCount)

                    var p = 0
                    var i = 0
                    while (i < count) {
                        val packed = (frameBytes[p].toInt() and 0xff) or
                            ((frameBytes[p + 1].toInt() and 0xff) shl 8)
                        val red5 = (packed shr 11) and 0x1f
                        val green6 = (packed shr 5) and 0x3f
                        val blue5 = packed and 0x1f
                        val red = (red5 shl 3) or (red5 shr 2)
                        val green = (green6 shl 2) or (green6 shr 4)
                        val blue = (blue5 shl 3) or (blue5 shr 2)
                        framePixels[i] = Color.rgb(red, green, blue)
                        p += BYTES_PER_PIXEL
                        i++
                    }
                    val bitmap = frameBitmap ?: Bitmap.createBitmap(
                        frameWidth, frameHeight, Bitmap.Config.RGB_565
                    ).also { frameBitmap = it }
                    bitmap.setPixels(framePixels, 0, width, x, y, width, height)
                    latest = bitmap
                }
                -223 -> {
                    frameWidth = width
                    frameHeight = height
                    validateFrameSize(frameWidth, frameHeight)
                    frameBitmap = Bitmap.createBitmap(
                        frameWidth, frameHeight, Bitmap.Config.RGB_565
                    )
                }
                else -> throw IllegalStateException("Codificação de quadro não suportada: " + encoding)
            }
        }

        latest?.let { listener.onFrame(it) }
        requestFrame(true)
    }

    private fun validateFrameSize(width: Int, height: Int) {
        val pixels = width.toLong() * height.toLong()
        if (width < 1 || height < 1 || width > MAX_FRAME_EDGE ||
            height > MAX_FRAME_EDGE || pixels > MAX_FRAME_PIXELS) {
            throw IllegalStateException("Resolução VNC excede o limite seguro de memória")
        }
    }

    private fun readServerCutText(source: DataInputStream) {
        source.readUnsignedByte()
        source.readUnsignedByte()
        source.readUnsignedByte()
        val length = source.readInt().coerceIn(0, 1_000_000)
        var remaining = length
        while (remaining > 0) {
            val skipped = source.skipBytes(remaining)
            if (skipped <= 0) break
            remaining -= skipped
        }
    }

    fun sendPointer(x: Int, y: Int, buttonMask: Int) {
        val sink = output ?: return
        synchronized(writeLock) {
            sink.writeByte(5)
            sink.writeByte(buttonMask and 0xff)
            sink.writeShort(x.coerceIn(0, frameWidth - 1))
            sink.writeShort(y.coerceIn(0, frameHeight - 1))
            sink.flush()
        }
    }

    fun sendKey(keySym: Int, pressed: Boolean) {
        val sink = output ?: return
        synchronized(writeLock) {
            sink.writeByte(4)
            sink.writeByte(if (pressed) 1 else 0)
            sink.writeByte(0); sink.writeByte(0)
            sink.writeInt(keySym)
            sink.flush()
        }
    }

    fun sendCtrlAltDelete() {
        sendKey(0xffe3, true) // Control_L
        sendKey(0xffe9, true) // Alt_L
        sendKey(0xffff, true) // Delete
        sendKey(0xffff, false)
        sendKey(0xffe9, false)
        sendKey(0xffe3, false)
    }

    fun sendCharacter(char: Char) = sendCharacter(char.code)

    fun sendCharacter(codePoint: Int) {
        if (codePoint !in 32..0x10ffff || codePoint in 127..159) return
        val keySym = if (codePoint <= 0xff) codePoint else 0x01000000 or codePoint
        sendKey(keySym, true)
        sendKey(keySym, false)
    }
}
