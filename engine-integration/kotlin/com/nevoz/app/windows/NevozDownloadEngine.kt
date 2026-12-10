package com.nevoz.app.windows

import java.util.Locale
import java.util.Properties
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Motor de download do NEVOZ, sem dependências do Android.
 *
 * - Progresso baseado em bytes realmente gravados no arquivo .part.
 * - Retomada por HTTP Range (If-Range com ETag/Last-Modified); se o servidor
 *   ignorar a faixa, recomeça do zero e informa isso.
 * - Detecta travamento (nenhum byte novo por [stallTimeoutMs]) e tenta de novo,
 *   pedindo um link novo ao [urlProvider] (links assinados expiram).
 * - Só chega a COMPLETED depois de renomear o arquivo e validar o SHA-256.
 * - Estado persistido em JSON ao lado do arquivo.
 */
class NevozDownloadEngine(
    private val destination: File,
    private val urlProvider: (forceFresh: Boolean) -> String,
    private val expectedSha256: String? = null,
    private val minimumBytes: Long = 0L,
    private val userAgent: String = "NEVOZ/1.0",
    private val extraHeaders: Map<String, String> = emptyMap(),
    private val maxAttempts: Int = 8,
    private val stallTimeoutMs: Int = 25_000,
    private val listener: (Snapshot) -> Unit = {}
) {
    enum class State { IDLE, CONNECTING, DOWNLOADING, RETRYING, VERIFYING, COMPLETED, FAILED, CANCELLED }

    data class Snapshot(
        val state: State,
        val downloadedBytes: Long,
        /** -1 quando o servidor não informou o tamanho. */
        val totalBytes: Long,
        val bytesPerSecond: Long,
        /** null quando não dá para calcular com honestidade. */
        val etaSeconds: Long?,
        /** 0..100 baseado em bytes; null quando o total é desconhecido. */
        val percent: Int?,
        val attempt: Int,
        val resumed: Boolean,
        val message: String,
        val error: String? = null
    )

    private val cancelled = AtomicBoolean(false)
    private val partFile = File(destination.path + ".part")
    private val stateFile = File(destination.path + ".part.json")
    private val verifiedFile = File(destination.path + ".verified.json")

    @Volatile private var lastSnapshot = snapshot(State.IDLE, 0, -1, 0, 1, false, "Aguardando")

    fun cancel() { cancelled.set(true) }
    fun current(): Snapshot = lastSnapshot

    /** Apaga os arquivos parciais (usado quando o usuário cancela e não quer manter). */
    fun discardPartial() {
        partFile.delete(); stateFile.delete()
    }

    /** Bloqueante. Chame fora da thread principal. */
    fun run(): Snapshot {
        cancelled.set(false)
        destination.parentFile?.mkdirs()

        if (isAlreadyVerified()) {
            return publish(snapshot(State.COMPLETED, destination.length(), destination.length(), 0, 0, false,
                "Arquivo já existe e foi verificado. Nenhum download necessário."))
        }

        var attempt = 0
        var forceFresh = false
        var lastError = "Erro desconhecido"
        while (attempt < maxAttempts) {
            attempt++
            if (cancelled.get()) return cancelledSnapshot()
            try {
                val result = downloadOnce(attempt, forceFresh)
                if (result != null) return result
                // downloadOnce devolve null quando terminou o corpo; seguimos para verificação.
                return finalizeDownload(attempt)
            } catch (c: CancelledException) {
                return cancelledSnapshot()
            } catch (e: HttpStatusException) {
                lastError = e.message ?: "Erro HTTP ${e.code}"
                if (e.code == 403 || e.code == 410 || e.code == 401) forceFresh = true
                if (e.code in 400..499 && e.code !in setOf(401, 403, 408, 410, 429)) {
                    return fail("O servidor recusou o pedido (HTTP ${e.code}).", partialKept = true)
                }
            } catch (e: DiskException) {
                return fail(e.message ?: "Sem espaço ou sem permissão para gravar.", partialKept = true)
            } catch (e: SocketTimeoutException) {
                lastError = "Sem dados do servidor por mais de ${stallTimeoutMs / 1000}s"
                forceFresh = true
            } catch (e: IOException) {
                lastError = e.message ?: "Falha de conexão"
            }
            if (attempt >= maxAttempts) break
            val waitMs = minOf(30_000L, 1_000L shl minOf(attempt, 5))
            val have = partFile.length()
            publish(snapshot(State.RETRYING, have, knownTotal(), 0, attempt, have > 0,
                "Conexão interrompida: $lastError. Nova tentativa em ${waitMs / 1000}s (tentativa ${attempt + 1} de $maxAttempts).",
                error = lastError))
            if (!sleepCancellable(waitMs)) return cancelledSnapshot()
        }
        return fail("Não foi possível concluir após $maxAttempts tentativas. Último erro: $lastError", partialKept = true)
    }

    // ---------------------------------------------------------------- download

    private class CancelledException : Exception()
    private class HttpStatusException(val code: Int, message: String) : IOException(message)
    private class DiskException(message: String) : IOException(message)

    private fun downloadOnce(attempt: Int, forceFresh: Boolean): Snapshot? {
        val address = urlProvider(forceFresh)
        val saved = readState()
        var offset = if (partFile.isFile) partFile.length() else 0L
        if (offset > 0 && saved == null) offset = 0L // sem metadados: não dá para validar a retomada
        publish(snapshot(State.CONNECTING, offset, saved?.total ?: -1, 0, attempt, offset > 0,
            if (offset > 0) "Reconectando para continuar de ${formatBytes(offset)}…" else "Conectando ao servidor…"))

        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 20_000
            connection.readTimeout = stallTimeoutMs
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", userAgent)
            connection.setRequestProperty("Accept-Encoding", "identity")
            extraHeaders.forEach { (k, v) -> connection.setRequestProperty(k, v) }
            if (offset > 0) {
                connection.setRequestProperty("Range", "bytes=$offset-")
                val validator = saved?.etag?.takeIf { it.isNotBlank() } ?: saved?.lastModified
                if (!validator.isNullOrBlank()) connection.setRequestProperty("If-Range", validator)
            }
            val code = connection.responseCode
            var resumed = false
            var total: Long
            when (code) {
                200 -> {
                    // Servidor ignorou a faixa (ou download novo): começa do zero.
                    if (offset > 0) { partFile.delete(); offset = 0 }
                    total = connection.getHeaderFieldLong("Content-Length", -1L)
                }
                206 -> {
                    resumed = true
                    val range = connection.getHeaderField("Content-Range").orEmpty()
                    total = range.substringAfter('/', "").trim().toLongOrNull()
                        ?: connection.getHeaderFieldLong("Content-Length", -1L).let { if (it < 0) -1L else offset + it }
                    val start = range.substringAfter("bytes ", "").substringBefore('-').trim().toLongOrNull()
                    if (start != null && start != offset) {
                        // O servidor começou em outro ponto: não dá para confiar, recomeça.
                        partFile.delete(); stateFile.delete()
                        throw IOException("O servidor retomou em posição diferente da esperada; reiniciando o arquivo.")
                    }
                }
                416 -> {
                    // Pedido além do fim: o .part pode já estar completo.
                    val t = saved?.total ?: -1L
                    if (t > 0 && offset == t) return null
                    partFile.delete(); stateFile.delete()
                    throw IOException("Faixa inválida; reiniciando o download do zero.")
                }
                else -> throw HttpStatusException(code, "O servidor respondeu HTTP $code.")
            }
            if (total <= 0 && code == 200) total = connection.contentLengthLong
            writeState(State.DOWNLOADING, address, connection, total, offset)

            if (total > 0) {
                val free = destination.parentFile?.usableSpace ?: Long.MAX_VALUE
                val needed = total - offset
                if (free < needed + 64L * 1024 * 1024) {
                    throw DiskException(
                        "Espaço insuficiente: faltam ${formatBytes(needed)} e há ${formatBytes(free)} livres."
                    )
                }
            }

            val meter = SpeedMeter()
            var written = offset
            var lastEmit = 0L
            RandomAccessFile(partFile, "rw").use { out ->
                out.seek(offset)
                connection.inputStream.use { input ->
                    val buffer = ByteArray(1024 * 1024)
                    while (true) {
                        if (cancelled.get()) throw CancelledException()
                        val n = input.read(buffer)
                        if (n < 0) break
                        try { out.write(buffer, 0, n) } catch (e: IOException) {
                            throw DiskException("Falha ao gravar no armazenamento: ${e.message}")
                        }
                        written += n
                        meter.add(n.toLong())
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 400) {
                            lastEmit = now
                            val speed = meter.bytesPerSecond()
                            val eta = if (total > 0 && speed > 0) (total - written) / speed else null
                            publish(snapshot(State.DOWNLOADING, written, total, speed, attempt, resumed,
                                if (resumed) "Continuando download salvo" else "Baixando", eta = eta))
                        }
                    }
                    try { out.fd.sync() } catch (_: Exception) { }
                }
            }
            if (total > 0 && written < total) {
                throw IOException("Conexão encerrada antes do fim: ${formatBytes(written)} de ${formatBytes(total)}.")
            }
            writeState(State.DOWNLOADING, address, connection, if (total > 0) total else written, written)
            return null
        } finally {
            connection.disconnect()
        }
    }

    private fun finalizeDownload(attempt: Int): Snapshot {
        val size = partFile.length()
        if (size < minimumBytes) {
            return fail("O arquivo recebido tem só ${formatBytes(size)}; parece incompleto ou não é a imagem esperada.",
                partialKept = false)
        }
        if (destination.exists()) destination.delete()
        if (!partFile.renameTo(destination)) {
            return fail("Não foi possível mover o arquivo baixado para o destino final.", partialKept = true)
        }
        stateFile.delete()
        val expected = expectedSha256
        if (expected.isNullOrBlank()) {
            return publish(snapshot(State.COMPLETED, size, size, 0, attempt, false, "Download concluído (sem checksum oficial para comparar)."))
        }
        val actual = try {
            sha256(destination) { read ->
                publish(snapshot(State.VERIFYING, read, size, 0, attempt, false, "Verificando integridade (SHA-256)"))
            }
        } catch (c: CancelledException) {
            return cancelledSnapshot(keepFile = true)
        }
        if (!actual.equals(expected, ignoreCase = true)) {
            destination.delete()
            return fail(
                "O SHA-256 do arquivo (${actual.take(16)}…) não corresponde ao esperado (${expected.take(16)}…). " +
                    "O arquivo foi descartado. Tente novamente; se repetir, a imagem oficial pode ter sido atualizada.",
                partialKept = false
            )
        }
        writeVerified(size, actual)
        return publish(snapshot(State.COMPLETED, size, size, 0, attempt, false, "Download concluído e verificado."))
    }

    private fun isAlreadyVerified(): Boolean {
        val expected = expectedSha256 ?: return false
        if (!destination.isFile || !verifiedFile.isFile) return false
        return try {
            val props = loadProps(verifiedFile)
            props.getProperty("size")?.toLongOrNull() == destination.length() &&
                props.getProperty("sha256").orEmpty().equals(expected, ignoreCase = true)
        } catch (_: Exception) { false }
    }

    // ---------------------------------------------------------------- estado

    private data class SavedState(val etag: String?, val lastModified: String?, val total: Long, val downloaded: Long)

    private fun readState(): SavedState? = try {
        if (!stateFile.isFile) null else {
            val p = loadProps(stateFile)
            SavedState(p.getProperty("etag")?.ifBlank { null }, p.getProperty("lastModified")?.ifBlank { null },
                p.getProperty("total")?.toLongOrNull() ?: -1L, p.getProperty("downloaded")?.toLongOrNull() ?: 0L)
        }
    } catch (_: Exception) { null }

    private fun writeState(state: State, address: String, c: HttpURLConnection, total: Long, downloaded: Long) {
        try {
            val p = Properties()
            p.setProperty("schemaVersion", "2")
            p.setProperty("state", state.name)
            p.setProperty("host", URL(address).host)
            p.setProperty("etag", c.getHeaderField("ETag") ?: "")
            p.setProperty("lastModified", c.getHeaderField("Last-Modified") ?: "")
            p.setProperty("total", total.toString())
            p.setProperty("downloaded", downloaded.toString())
            p.setProperty("updatedAt", System.currentTimeMillis().toString())
            val tmp = File(stateFile.path + ".tmp")
            storeProps(p, tmp)
            if (stateFile.exists()) stateFile.delete()
            if (!tmp.renameTo(stateFile)) { storeProps(p, stateFile); tmp.delete() }
        } catch (_: Exception) { }
    }

    private fun writeVerified(size: Long, sha: String) {
        try {
            val p = Properties()
            p.setProperty("size", size.toString()); p.setProperty("sha256", sha)
            storeProps(p, verifiedFile)
        } catch (_: Exception) { }
    }

    private fun loadProps(f: File): Properties = Properties().also { p -> f.inputStream().use { p.load(it) } }
    private fun storeProps(p: Properties, f: File) { f.outputStream().use { p.store(it, "NEVOZ") } }

    private fun knownTotal(): Long = readState()?.total ?: -1L

    // ---------------------------------------------------------------- utilidades

    private fun sha256(file: File, onProgress: (Long) -> Unit): String {
        val digest = MessageDigest.getInstance("SHA-256")
        var done = 0L
        var lastEmit = 0L
        file.inputStream().use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                if (cancelled.get()) throw CancelledException()
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
                done += n
                val now = System.currentTimeMillis()
                if (now - lastEmit > 300) { lastEmit = now; onProgress(done) }
            }
        }
        onProgress(done)
        return digest.digest().joinToString("") { "%02X".format(it) }
    }

    private fun sleepCancellable(ms: Long): Boolean {
        var left = ms
        while (left > 0) {
            if (cancelled.get()) return false
            Thread.sleep(minOf(250L, left)); left -= 250
        }
        return !cancelled.get()
    }

    private fun cancelledSnapshot(keepFile: Boolean = false): Snapshot {
        val have = if (keepFile) destination.length() else partFile.length()
        return publish(snapshot(State.CANCELLED, have, knownTotal(), 0, 0, false,
            "Download cancelado. O que já foi baixado foi mantido para retomar depois."))
    }

    private fun fail(message: String, partialKept: Boolean): Snapshot =
        publish(snapshot(State.FAILED, if (partFile.isFile) partFile.length() else 0, knownTotal(), 0, 0, partialKept,
            message, error = message))

    private fun publish(s: Snapshot): Snapshot { lastSnapshot = s; try { listener(s) } catch (_: Exception) { }; return s }

    private fun snapshot(
        state: State, downloaded: Long, total: Long, speed: Long, attempt: Int, resumed: Boolean,
        message: String, error: String? = null, eta: Long? = null
    ): Snapshot {
        val percent = if (total > 0) {
            val raw = (downloaded * 100L / total).toInt().coerceIn(0, 100)
            // Nunca mostrar 100% de download antes de terminar (a verificação tem a própria barra).
            if (state == State.DOWNLOADING || state == State.CONNECTING || state == State.RETRYING) minOf(raw, 99) else raw
        } else null
        return Snapshot(state, downloaded, total, speed, eta, percent, attempt, resumed, message, error)
    }

    /** Velocidade média numa janela de ~5 s. */
    private class SpeedMeter {
        private val times = ArrayDeque<Long>()
        private val amounts = ArrayDeque<Long>()
        fun add(n: Long) {
            val now = System.currentTimeMillis()
            times.addLast(now); amounts.addLast(n)
            while (times.isNotEmpty() && now - times.first() > 5_000) { times.removeFirst(); amounts.removeFirst() }
        }
        fun bytesPerSecond(): Long {
            if (times.size < 2) return 0
            val span = (times.last() - times.first()).coerceAtLeast(1)
            return amounts.sum() * 1000L / span
        }
    }

    companion object {
        private val PT_BR = Locale("pt", "BR")

        fun formatBytes(bytes: Long): String = when {
            bytes < 0 -> "—"
            bytes >= 1L shl 30 -> "%.2f GB".format(PT_BR, bytes / 1073741824.0)
            bytes >= 1L shl 20 -> "%.1f MB".format(PT_BR, bytes / 1048576.0)
            bytes >= 1L shl 10 -> "%.0f KB".format(PT_BR, bytes / 1024.0)
            else -> "$bytes B"
        }

        fun formatEta(seconds: Long?): String = when {
            seconds == null || seconds < 0 -> "—"
            seconds >= 3600 -> "%dh %02dmin".format(seconds / 3600, (seconds % 3600) / 60)
            seconds >= 60 -> "%dmin %02ds".format(seconds / 60, seconds % 60)
            else -> "${seconds}s"
        }
    }
}
