package com.nevoz.app.windows

import android.content.Context
import android.system.Os
import android.util.Log
import org.apache.commons.compress.archivers.ar.ArArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * Downloads the official Termux ARM64 QEMU headless packages into a directory
 * dedicated to the Windows 10 VM. Linux root filesystems are never touched.
 */
class NevozQemuInstaller(context: Context) {
    companion object {
        private const val TAG = "NEVOZ-QEMU"
        private const val REPO = "https://packages.termux.dev/apt/termux-main"
        private const val INDEX_URL = REPO + "/dists/stable/main/binary-aarch64/Packages.gz"
        private const val TERMUX_PREFIX = "data/data/com.termux/files/usr/"
    }

    private val appContext = context.applicationContext
    val rootDir = File(appContext.filesDir, "windows10/qemu")
    val usrDir = File(rootDir, "usr")
    val binDir = File(usrDir, "bin")
    val libDir = File(usrDir, "lib")
    val shareDir = File(usrDir, "share")
    private val cacheDir = File(rootDir, "cache")
    private val stateDir = File(rootDir, "installed")

    data class PackageInfo(
        val name: String,
        val filename: String,
        val sha256: String,
        val dependencies: String
    )

    val isInstalled: Boolean
        get() = File(binDir, "qemu-system-x86_64").isFile &&
            File(binDir, "qemu-img").isFile &&
            File(shareDir, "qemu").isDirectory

    init {
        listOf(rootDir, usrDir, binDir, libDir, shareDir, cacheDir, stateDir)
            .forEach { it.mkdirs() }
    }

    fun environment(): Map<String, String> = mapOf(
        "QEMU_AUDIO_DRV" to "none",
        "HOME" to appContext.filesDir.absolutePath,
        "TMPDIR" to appContext.cacheDir.absolutePath,
        "LD_LIBRARY_PATH" to libDir.absolutePath + ":" + File(libDir, "pulseaudio").absolutePath + ":/system/lib64",
        "PATH" to binDir.absolutePath + ":/system/bin",
        "TERMUX_PREFIX" to usrDir.absolutePath
    )

    fun linkerPath(): String =
        if (android.os.Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()) "/system/bin/linker64"
        else "/system/bin/linker"

    fun qemuBinary(): File = File(binDir, "qemu-system-x86_64")

    fun qemuImgBinary(): File = File(binDir, "qemu-img")

    suspend fun installQemu(onProgress: (Int, String) -> Unit): Result<Unit> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                if (isInstalled) {
                    onProgress(100, "QEMU já está instalado")
                    return@withContext Result.success(Unit)
                }

                onProgress(1, "Consultando pacotes QEMU ARM64…")
                val packages = parsePackageIndex(downloadIndex())
                val ordered = resolvePackages(listOf("qemu-system-x86-64-headless", "qemu-utils"), packages)
                if (ordered.isEmpty()) throw IllegalStateException("O repositório não retornou o pacote QEMU ARM64")

                var complete = 0
                ordered.forEach { pkg ->
                    val marker = File(stateDir, pkg.name + ".sha256")
                    if (marker.isFile && marker.readText().trim() == pkg.sha256) {
                        complete++
                        onProgress(5 + complete * 90 / ordered.size, "Verificado: " + pkg.name)
                        return@forEach
                    }

                    val deb = File(cacheDir, pkg.name + ".deb")
                    onProgress(5 + complete * 90 / ordered.size, "Baixando " + pkg.name + "…")
                    downloadPackage(pkg, deb) { value ->
                        val stage = if (ordered.isEmpty()) 0 else (complete * 90 / ordered.size)
                        onProgress((5 + stage + value * 90 / ordered.size / 100).coerceIn(5, 95),
                            pkg.name + " · " + value + "%")
                    }
                    onProgress(5 + complete * 90 / ordered.size, "Extraindo " + pkg.name + "…")
                    extractDeb(deb)
                    marker.writeText(pkg.sha256)
                    deb.delete()
                    complete++
                }

                makeExecutables()
                if (!isInstalled) throw IllegalStateException("QEMU não foi localizado após a instalação")
                onProgress(100, "QEMU pronto")
                Result.success(Unit)
            } catch (error: Exception) {
                Log.e(TAG, "QEMU installation failed", error)
                Result.failure(error)
            }
        }

    private fun downloadIndex(): String {
        val connection = URL(INDEX_URL).openConnection() as HttpURLConnection
        connection.connectTimeout = 30_000
        connection.readTimeout = 60_000
        connection.setRequestProperty("User-Agent", "NEVOZ/1.0 Android")
        try {
            connection.connect()
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("Índice Termux HTTP " + connection.responseCode)
            }
            return connection.inputStream.use { input ->
                java.util.zip.GZIPInputStream(BufferedInputStream(input))
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun parsePackageIndex(text: String): Map<String, PackageInfo> {
        val result = LinkedHashMap<String, PackageInfo>()
        var fields = LinkedHashMap<String, StringBuilder>()
        var previousKey: String? = null

        fun flush() {
            if (fields.isEmpty()) return
            fun value(key: String): String = fields[key]?.toString()?.trim().orEmpty()
            val name = value("Package")
            val arch = value("Architecture")
            val filename = value("Filename")
            if (name.isNotEmpty() && filename.isNotEmpty() &&
                (arch == "aarch64" || arch == "all")) {
                result[name] = PackageInfo(name, filename, value("SHA256"),
                    listOf(value("Pre-Depends"), value("Depends"))
                        .filter { it.isNotEmpty() }.joinToString(","))
            }
            fields = LinkedHashMap()
            previousKey = null
        }

        text.lineSequence().forEach { line ->
            when {
                line.isBlank() -> flush()
                line.startsWith(" ") || line.startsWith("\t") ->
                    previousKey?.let { fields[it]?.append(" ")?.append(line.trim()) }
                else -> {
                    val split = line.indexOf(':')
                    if (split > 0) {
                        val key = line.substring(0, split)
                        fields[key] = StringBuilder(line.substring(split + 1).trim())
                        previousKey = key
                    }
                }
            }
        }
        flush()
        return result
    }

    private fun resolvePackages(roots: List<String>, index: Map<String, PackageInfo>): List<PackageInfo> {
        val result = mutableListOf<PackageInfo>()
        val visited = mutableSetOf<String>()
        val visiting = mutableSetOf<String>()

        fun visit(name: String) {
            if (name in visited) return
            if (!visiting.add(name)) return
            val pkg = index[name] ?: throw IllegalStateException("Dependência não encontrada: " + name)
            pkg.dependencies.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach { item ->
                val alternatives = item.split('|').map {
                    it.trim().substringBefore('(').substringBefore(':').trim()
                }
                val dependency = alternatives.firstOrNull { index.containsKey(it) }
                    ?: throw IllegalStateException("Dependência QEMU não resolvida: " + item)
                visit(dependency)
            }
            visiting.remove(name)
            visited.add(name)
            result.add(pkg)
        }

        roots.forEach { visit(it) }
        return result
    }

    private fun downloadPackage(pkg: PackageInfo, destination: File, onProgress: (Int) -> Unit) {
        val partial = File(destination.parentFile, destination.name + ".part")
        val url = URL(REPO + "/" + pkg.filename)
        var connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = 30_000
        connection.readTimeout = 300_000
        connection.setRequestProperty("User-Agent", "NEVOZ/1.0 Android")
        val existing = if (partial.isFile) partial.length() else 0L
        if (existing > 0) connection.setRequestProperty("Range", "bytes=" + existing + "-")

        try {
            connection.connect()
            val code = connection.responseCode
            val append = existing > 0 && code == HttpURLConnection.HTTP_PARTIAL
            if (code !in 200..299) throw IllegalStateException("Download HTTP " + code + " · " + pkg.name)
            if (!append && partial.exists()) partial.delete()

            val total = if (append) {
                val range = connection.getHeaderField("Content-Range") ?: ""
                range.substringAfterLast('/').toLongOrNull() ?: -1L
            } else connection.contentLengthLong

            var count = if (append) existing else 0L
            connection.inputStream.use { input ->
                FileOutputStream(partial, append).use { output ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        count += read
                        if (total > 0) onProgress((count * 100 / total).toInt().coerceIn(0, 100))
                    }
                    output.fd.sync()
                }
            }
        } finally {
            connection.disconnect()
        }

        if (!partial.isFile || partial.length() < 1_000) {
            throw IllegalStateException("Pacote incompleto: " + pkg.name)
        }
        if (pkg.sha256.isNotBlank()) {
            val digest = MessageDigest.getInstance("SHA-256")
            partial.inputStream().use { input ->
                val buffer = ByteArray(256 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(Locale.US, it) }
            if (!actual.equals(pkg.sha256, ignoreCase = true)) {
                partial.delete()
                throw IllegalStateException("SHA-256 inválido: " + pkg.name)
            }
        }
        if (destination.exists()) destination.delete()
        if (!partial.renameTo(destination)) throw IllegalStateException("Não foi possível finalizar " + pkg.name)
    }

    private fun extractDeb(file: File) {
        var foundData = false
        ArArchiveInputStream(BufferedInputStream(FileInputStream(file))).use { ar ->
            while (true) {
                val entry = ar.nextEntry ?: break
                if (entry.name.startsWith("data.tar")) {
                    foundData = true
                    val data = File(cacheDir, file.name + ".data.tar")
                    FileOutputStream(data).use { ar.copyTo(it) }
                    try {
                        extractTar(data, entry.name)
                    } finally {
                        data.delete()
                    }
                    break
                }
            }
        }
        if (!foundData) throw IllegalStateException("Pacote sem data.tar: " + file.name)
    }

    private fun extractTar(file: File, archiveName: String) {
        val raw = BufferedInputStream(FileInputStream(file))
        val decompressed = when {
            archiveName.endsWith(".xz") -> XZCompressorInputStream(raw)
            archiveName.endsWith(".gz") -> org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream(raw)
            else -> throw IllegalStateException("Formato de arquivo QEMU não suportado: " + archiveName)
        }

        val rootCanonical = usrDir.canonicalFile
        val rootPrefix = rootCanonical.absolutePath + File.separator
        TarArchiveInputStream(BufferedInputStream(decompressed)).use { tar ->
            while (true) {
                val entry: TarArchiveEntry = tar.nextTarEntry ?: break
                val relative = mapPath(entry.name) ?: continue
                val target = File(rootCanonical, relative).canonicalFile
                if (target.absolutePath != rootCanonical.absolutePath &&
                    !target.absolutePath.startsWith(rootPrefix)) {
                    throw SecurityException("Caminho inválido no pacote QEMU")
                }
                when {
                    entry.isDirectory -> target.mkdirs()
                    entry.isSymbolicLink -> createLink(target, entry.linkName)
                    entry.isFile -> {
                        target.parentFile?.mkdirs()
                        FileOutputStream(target).use { tar.copyTo(it) }
                        if ((entry.mode and 73) != 0) target.setExecutable(true, false)
                        target.setReadable(true, false)
                    }
                }
            }
        }
    }

    private fun mapPath(path: String): String? {
        val normalized = path.removePrefix("./").replace('\\', '/')
        val index = normalized.indexOf(TERMUX_PREFIX)
        if (index >= 0) return normalized.substring(index + TERMUX_PREFIX.length)
        if (normalized.startsWith("usr/")) return normalized.removePrefix("usr/")
        return null
    }

    private fun createLink(link: File, linkTarget: String) {
        link.parentFile?.mkdirs()
        try {
            if (link.exists() || link.isSymbolicLink()) Os.remove(link.absolutePath)
            val mapped = when {
                linkTarget.startsWith("/data/data/com.termux/files/usr/") ->
                    File(usrDir, linkTarget.substringAfter("/data/data/com.termux/files/usr/")).absolutePath
                linkTarget.startsWith("/usr/") ->
                    File(usrDir, linkTarget.removePrefix("/usr/")).absolutePath
                linkTarget.startsWith("/") -> File(usrDir, linkTarget.removePrefix("/")).absolutePath
                else -> linkTarget
            }
            Os.symlink(mapped, link.absolutePath)
        } catch (error: Exception) {
            Log.w(TAG, "Link ignorado " + link.name + ": " + error.message)
        }
    }

    private fun File.isSymbolicLink(): Boolean =
        try { Os.readlink(absolutePath); true } catch (_: Exception) { false }

    private fun makeExecutables() {
        listOf("qemu-system-x86_64", "qemu-img").forEach { File(binDir, it).takeIf(File::exists)?.setExecutable(true, false) }
        libDir.walkTopDown().filter { it.isFile && (it.extension == "so" || it.name.contains(".so.")) }
            .forEach { it.setReadable(true, false) }
    }
}
