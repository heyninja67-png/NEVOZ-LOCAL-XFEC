package com.nevoz.app.windows

import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.util.Log
import java.io.File
import java.util.concurrent.atomic.AtomicReference

class NevozWindowsVmController(context: Context) {
    private val app = context.applicationContext
    val root = File(app.filesDir, "windows10")
    private val legacyIsoFile = File(root, "windows10.iso")
    private val appDownloads = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
    val isoFile = when {
        legacyIsoFile.isFile && legacyIsoFile.length() >= 1024L * 1024L * 1024L -> legacyIsoFile
        appDownloads != null -> File(appDownloads, "NEVOZ-Windows10-x64.iso")
        else -> File(root, "NEVOZ-Windows10-x64.iso")
    }
    val isoFileIsLegacy: Boolean = isoFile == legacyIsoFile
    val usesDownloadManager: Boolean = appDownloads != null && isoFile.parentFile?.canonicalPath == appDownloads.canonicalPath
    val isoStateFile = File(root, "windows10.iso.state.json")

    private val legacyRawDisk = File(root, "windows10.raw")
    private val expandableDisk = File(root, "windows10.qcow2")
    val diskFile: File
        get() = if (legacyRawDisk.isFile) legacyRawDisk else expandableDisk
    val diskFormat: String
        get() = if (diskFile == legacyRawDisk) "raw" else "qcow2"
    val logFile = File(root, "qemu.log")
    val imageToolLog = File(root, "qemu-img.log")
    val installer = NevozQemuInstaller(app)

    companion object {
        const val VNC_HOST = "127.0.0.1"
        const val VNC_PORT = 5901
        const val DISK_SIZE_GB = 40
        private val activeProcess = AtomicReference<Process?>(null)
    }

    init {
        root.mkdirs()
        appDownloads?.mkdirs()
    }

    val isRunning: Boolean
        get() = activeProcess.get()?.isAlive == true

    fun freeBytes(): Long = StatFs(root.absolutePath).availableBytes

    fun freeIsoBytes(): Long = StatFs((isoFile.parentFile ?: root).absolutePath).availableBytes

    fun diskFormatLabel(): String =
        if (diskFormat == "qcow2") "QCOW2 expansível · limite virtual de 40 GB"
        else "Disco RAW existente · preservado"

    fun hasKvmAcceleration(): Boolean {
        // qemu-system-x86_64 cannot use ARM KVM to accelerate an x86_64 guest.
        val hostArch = System.getProperty("os.arch").orEmpty().lowercase()
        if (!hostArch.startsWith("x86")) return false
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

    fun createVirtualDisk(): Result<File> {
        return try {
            if (diskFile.isFile && diskFile.length() > 0L) return Result.success(diskFile)
            if (!installer.isInstalled) throw IllegalStateException("Instale o motor QEMU e qemu-utils primeiro")
            val imageTool = installer.qemuImgBinary()
            if (!imageTool.isFile) throw IllegalStateException("A ferramenta qemu-img não foi instalada")
            if (freeBytes() < 1024L * 1024L * 1024L) {
                throw IllegalStateException("Libere pelo menos 1 GB para criar os metadados do disco virtual")
            }

            // QCOW2: 40 GB of virtual capacity, physical file grows as Windows writes.
            // Existing RAW disks are preserved and never converted or overwritten.
            val temporary = File(root, "windows10.qcow2.part")
            if (temporary.exists()) temporary.delete()
            val command = listOf(
                installer.linkerPath(),
                imageTool.absolutePath,
                "create",
                "-f", "qcow2",
                "-o", "compat=1.1,preallocation=off",
                temporary.absolutePath,
                DISK_SIZE_GB.toString() + "G"
            )
            val builder = ProcessBuilder(command)
                .directory(root)
                .redirectErrorStream(true)
                .redirectOutput(imageToolLog)
            builder.environment().putAll(installer.environment())
            builder.environment()["HOME"] = root.absolutePath
            builder.environment()["TMPDIR"] = File(root, "tmp").apply { mkdirs() }.absolutePath
            val process = builder.start()
            if (!process.waitFor(120, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly()
                throw IllegalStateException("qemu-img demorou demais para criar o disco")
            }
            if (process.exitValue() != 0 || !temporary.isFile || temporary.length() < 65536L) {
                val log = try { imageToolLog.readText().takeLast(1200) } catch (_: Exception) { "" }
                temporary.delete()
                throw IllegalStateException("Falha ao criar o disco QCOW2. " + log)
            }
            if (expandableDisk.exists()) expandableDisk.delete()
            if (!temporary.renameTo(expandableDisk)) {
                temporary.delete()
                throw IllegalStateException("Não foi possível salvar o disco expansível")
            }
            Result.success(expandableDisk)
        } catch (error: Exception) {
            Log.e("NEVOZ-WINDOWS", "QCOW2 disk creation failed", error)
            Result.failure(error)
        }
    }

    private data class VmProfile(
        val memoryMiB: Int,
        val cpuCount: Int,
        val translationCacheMiB: Int,
        val tcgThreadMode: String
    )

    /**
     * Keep enough RAM and CPU available for Android on 4 GB phones.
     * Windows x64 remains memory-hungry and TCG is software emulation, so the
     * low-memory profile deliberately favors stability over speed.
     */
    private fun vmProfile(): VmProfile {
        val manager = app.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        val info = android.app.ActivityManager.MemoryInfo()
        manager?.getMemoryInfo(info)
        return when {
            info.totalMem >= 8L * 1024L * 1024L * 1024L ->
                VmProfile(memoryMiB = 3072, cpuCount = 2, translationCacheMiB = 64, tcgThreadMode = "multi")
            info.totalMem >= 6L * 1024L * 1024L * 1024L ->
                VmProfile(memoryMiB = 2560, cpuCount = 2, translationCacheMiB = 48, tcgThreadMode = "multi")
            else ->
                VmProfile(memoryMiB = 2048, cpuCount = 1, translationCacheMiB = 32, tcgThreadMode = "single")
        }
    }

    @Synchronized
    fun startWindows(bootInstaller: Boolean): Result<Unit> {
        return try {
            if (isRunning) return Result.success(Unit)
            if (!installer.isInstalled) throw IllegalStateException("Instale o motor QEMU primeiro")
            if (!diskFile.isFile) throw IllegalStateException("Crie o disco virtual primeiro")
            if (bootInstaller && (!isoFile.isFile || isoFile.length() < 1024L * 1024L * 1024L)) throw IllegalStateException("A ISO oficial ainda não está pronta")

            val binary = installer.qemuBinary()
            if (!binary.isFile) throw IllegalStateException("Executável QEMU não encontrado")
            val profile = vmProfile()
            Log.i(
                "NEVOZ-WINDOWS",
                "Perfil QEMU: ${profile.memoryMiB} MiB RAM, ${profile.cpuCount} vCPU, " +
                    "TCG ${profile.tcgThreadMode}, cache ${profile.translationCacheMiB} MiB"
            )
            val args = mutableListOf(
                installer.linkerPath(),
                binary.absolutePath,
                "-name", "NEVOZ Windows 10",
                "-machine", "pc",
                "-cpu", "qemu64",
                "-L", File(installer.usrDir, "share/qemu").absolutePath,
                "-m", profile.memoryMiB.toString(),
                "-smp", profile.cpuCount.toString(),
                "-vga", "std",
                "-display", "none",
                "-vnc", VNC_HOST + ":1",
                "-drive", "file=" + diskFile.absolutePath + ",format=" + diskFormat + ",if=ide",
                "-boot", if (bootInstaller) "order=d,menu=on" else "order=c,menu=on",
                "-netdev", "user,id=net0",
                "-device", "e1000,netdev=net0",
                "-usb",
                "-device", "usb-tablet",
                "-rtc", "base=localtime,clock=host",
                "-no-reboot"
            )
            val tcg = "tcg,thread=${profile.tcgThreadMode},tb-size=${profile.translationCacheMiB}"
            val acceleration = if (hasKvmAcceleration()) {
                listOf("-accel", "kvm", "-accel", tcg)
            } else {
                listOf("-accel", tcg)
            }
            args.addAll(args.indexOf("-cpu"), acceleration)
            if (bootInstaller) {
                args.addAll(listOf("-cdrom", isoFile.absolutePath))
            }
            // The official ISO is pt-BR, so Windows starts with the ABNT2 layout. Without the matching
            // QEMU keymap, punctuation and c-cedilla arrive as the wrong keys. Use it only when the
            // installed QEMU actually ships the file, so a missing keymap can never stop the VM.
            val ptBrKeymap = File(installer.usrDir, "share/qemu/keymaps/pt-br")
            if (ptBrKeymap.isFile) {
                args.addAll(listOf("-k", "pt-br"))
            } else {
                Log.w("NEVOZ-WINDOWS", "Mapa de teclado pt-br ausente no QEMU instalado; usando o padrão.")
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
