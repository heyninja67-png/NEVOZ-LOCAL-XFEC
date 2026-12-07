package com.nevoz.app.windows

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicReference

class NevozWindowsVmController(context: Context) {
    private val app = context.applicationContext
    val root = File(app.filesDir, "windows10")
    val isoFile = File(root, "windows10.iso")
    val diskFile = File(root, "windows10.raw")
    val logFile = File(root, "qemu.log")
    val installer = NevozQemuInstaller(app)

    companion object {
        const val VNC_HOST = "127.0.0.1"
        const val VNC_PORT = 5901
        const val DISK_SIZE_GB = 40
        private val activeProcess = AtomicReference<Process?>(null)
    }

    init {
        root.mkdirs()
    }

    val isRunning: Boolean
        get() = activeProcess.get()?.isAlive == true

    fun freeBytes(): Long = StatFs(root.absolutePath).availableBytes

    fun hasKvmAcceleration(): Boolean {
        val device = File("/dev/kvm")
        return device.exists() && device.canRead() && device.canWrite()
    }

    fun acceleratorLabel(): String =
        if (hasKvmAcceleration()) "KVM • hardware" else "TCG • software lento"

    fun readLogTail(maxChars: Int = 4500): String {
        return try {
            if (!logFile.isFile) "O QEMU ainda não criou o arquivo de log."
            else logFile.readText().takeLast(maxChars).ifBlank { "O arquivo de log está vazio." }
        } catch (error: Exception) {
            "Não foi possível ler o log: ${error.message ?: "erro desconhecido"}"
        }
    }

    fun copyWindowsIso(uri: Uri, progress: (Int) -> Unit): Result<File> {
        return try {
            val resolver = app.contentResolver
            val total = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            val available = freeBytes()
            if (total > 0 && total + 16L * 1024L * 1024L * 1024L > available) {
                throw IllegalStateException("Libere espaço para a ISO e pelo menos mais 16 GB para instalar o Windows")
            }
            val temporary = File(root, "windows10.iso.part")
            var copied = 0L
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(512 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        if (total > 0) progress((copied * 100 / total).toInt().coerceIn(0, 100))
                    }
                    output.fd.sync()
                }
            } ?: throw IllegalStateException("Não foi possível ler a ISO selecionada")
            if (copied < 1024L * 1024L * 1024L) {
                temporary.delete()
                throw IllegalStateException("A imagem selecionada é pequena demais para uma ISO do Windows")
            }
            if (isoFile.exists()) isoFile.delete()
            if (!temporary.renameTo(isoFile)) throw IllegalStateException("Não foi possível salvar a ISO")
            Result.success(isoFile)
        } catch (error: Exception) {
            Log.e("NEVOZ-WINDOWS", "ISO copy failed", error)
            Result.failure(error)
        }
    }

    fun createVirtualDisk(): Result<File> {
        return try {
            if (diskFile.isFile && diskFile.length() == DISK_SIZE_GB.toLong() * 1024L * 1024L * 1024L) {
                return Result.success(diskFile)
            }
            val free = freeBytes()
            if (free < 8L * 1024L * 1024L * 1024L) {
                throw IllegalStateException("Libere pelo menos 8 GB para começar a instalar o Windows no disco virtual")
            }
            val temp = File(root, "windows10.raw.part")
            RandomAccessFile(temp, "rw").use { it.setLength(DISK_SIZE_GB.toLong() * 1024L * 1024L * 1024L) }
            if (diskFile.exists()) diskFile.delete()
            if (!temp.renameTo(diskFile)) throw IllegalStateException("Não foi possível criar o disco virtual")
            Result.success(diskFile)
        } catch (error: Exception) {
            Log.e("NEVOZ-WINDOWS", "Disk creation failed", error)
            Result.failure(error)
        }
    }


    /**
     * Keep the VM conservative on 4 GB phones. Larger devices can give Windows
     * more RAM without starving Android and the NEVOZ front end.
     */
    private fun guestMemoryMiB(): Int {
        val manager = app.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        val info = android.app.ActivityManager.MemoryInfo()
        manager?.getMemoryInfo(info)
        return when {
            info.totalMem >= 8L * 1024L * 1024L * 1024L -> 3072
            info.totalMem >= 6L * 1024L * 1024L * 1024L -> 2560
            else -> 2048
        }
    }

    private fun guestCpuCount(): Int {
        val cores = Runtime.getRuntime().availableProcessors()
        return if (cores >= 8 && guestMemoryMiB() >= 2560) 4 else 2
    }

    @Synchronized
    fun startWindows(bootInstaller: Boolean): Result<Unit> {
        return try {
            if (isRunning) return Result.success(Unit)
            if (!installer.isInstalled) throw IllegalStateException("Instale o motor QEMU primeiro")
            if (!diskFile.isFile) throw IllegalStateException("Crie o disco virtual primeiro")
            if (bootInstaller && !isoFile.isFile) throw IllegalStateException("Selecione uma ISO do Windows 10 primeiro")

            val binary = installer.qemuBinary()
            if (!binary.isFile) throw IllegalStateException("Executável QEMU não encontrado")
            val args = mutableListOf(
                installer.linkerPath(),
                binary.absolutePath,
                "-name", "NEVOZ Windows 10",
                "-machine", "pc",
                "-cpu", "qemu64",
                "-L", File(installer.usrDir, "share/qemu").absolutePath,
                "-m", guestMemoryMiB().toString(),
                "-smp", guestCpuCount().toString(),
                "-vga", "std",
                "-display", "none",
                "-vnc", VNC_HOST + ":1",
                "-drive", "file=" + diskFile.absolutePath + ",format=raw,if=ide",
                "-boot", if (bootInstaller) "order=d,menu=on" else "order=c,menu=on",
                "-netdev", "user,id=net0",
                "-device", "e1000,netdev=net0",
                "-usb",
                "-device", "usb-tablet",
                "-rtc", "base=localtime,clock=host",
                "-no-reboot"
            )
            val acceleration = if (hasKvmAcceleration()) {
                listOf("-accel", "kvm", "-accel", "tcg,thread=multi,tb-size=128")
            } else {
                listOf("-accel", "tcg,thread=multi,tb-size=128")
            }
            args.addAll(args.indexOf("-cpu"), acceleration)
            if (bootInstaller) {
                args.addAll(listOf("-cdrom", isoFile.absolutePath))
            }

            val builder = ProcessBuilder(args)
                .directory(root)
                .redirectErrorStream(true)
                .redirectOutput(logFile)
            builder.environment().putAll(installer.environment())
            builder.environment()["HOME"] = root.absolutePath
            builder.environment()["TMPDIR"] = File(root, "tmp").apply { mkdirs() }.absolutePath
            val process = builder.start()
            activeProcess.set(process)
            val ready = waitForVnc(process, 20_000)
            if (!ready) {
                val log = readLogTail(1800)
                stopWindows()
                throw IllegalStateException(
                    if (!process.isAlive) "O QEMU encerrou antes de abrir a tela VNC.\n\n$log"
                    else "O QEMU iniciou, mas não abriu a tela VNC na porta 5901.\n\n$log"
                )
            }
            Result.success(Unit)
        } catch (error: Exception) {
            stopWindows()
            Log.e("NEVOZ-WINDOWS", "QEMU launch failed", error)
            Result.failure(error)
        }
    }

    private fun waitForVnc(process: Process, timeoutMs: Long): Boolean {
        val deadline = android.os.SystemClock.elapsedRealtime() + timeoutMs
        while (android.os.SystemClock.elapsedRealtime() < deadline) {
            if (!process.isAlive) return false
            try {
                java.net.Socket().use { socket ->
                    socket.connect(
                        java.net.InetSocketAddress(VNC_HOST, VNC_PORT),
                        350
                    )
                }
                return true
            } catch (_: Exception) {
                try { Thread.sleep(250) } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return false
                }
            }
        }
        return false
    }

    @Synchronized
    fun stopWindows() {
        val process = activeProcess.getAndSet(null) ?: return
        try {
            process.destroy()
            if (!process.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)) process.destroyForcibly()
        } catch (error: Exception) {
            Log.w("NEVOZ-WINDOWS", "QEMU stop failed", error)
            process.destroyForcibly()
        }
    }
}
