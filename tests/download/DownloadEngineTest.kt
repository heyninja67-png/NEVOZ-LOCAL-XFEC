import com.nevoz.app.windows.NevozDownloadEngine
import com.nevoz.app.windows.NevozDownloadEngine.State
import java.io.File
import java.net.URL

var failures = 0
fun check(name: String, ok: Boolean, extra: String = "") { println((if (ok) "PASS " else "FAIL ") + name + (if (extra.isNotEmpty()) "  [$extra]" else "")); if (!ok) failures++ }
fun fresh(name: String): File { val d = File("/tmp/dltest/out/$name"); d.deleteRecursively(); d.mkdirs(); return File(d, "x.iso") }

fun main() {
    val sha = URL("http://127.0.0.1:8765/sha").readText()
    val base = "http://127.0.0.1:8765"
    val size = 24L * 1024 * 1024

    // 1. download completo + verificação
    run {
        val dest = fresh("full"); var maxPct = -1; var sawDownloading = false; var pctAtDone: Int? = null
        val e = NevozDownloadEngine(dest, { "$base/slow" }, sha, 1024, listener = { s ->
            if (s.state == State.DOWNLOADING) { sawDownloading = true; s.percent?.let { maxPct = maxOf(maxPct, it) } }
        })
        val r = e.run()
        check("completo: COMPLETED + 100%", r.state == State.COMPLETED && r.percent == 100, r.message)
        check("completo: tamanho correto", dest.length() == size)
        check("completo: nunca 100% durante download", maxPct in 1..99, "max=$maxPct")
        check("completo: .part removido", !File(dest.path + ".part").exists())
        // 2. já existente e verificado: não baixa de novo
        val r2 = NevozDownloadEngine(dest, { error("não deveria pedir URL") }, sha, 1024).run()
        check("já verificado: pula download", r2.state == State.COMPLETED && r2.message.contains("já existe"), r2.message)
    }
    // 3. queda no meio + retomada automática via Range
    run {
        val dest = fresh("flaky"); var sawRetry = false; var sawResume = false
        val e = NevozDownloadEngine(dest, { "$base/flaky" }, sha, 1024, maxAttempts = 4, listener = { s ->
            if (s.state == State.RETRYING) sawRetry = true
            if (s.state == State.DOWNLOADING && s.resumed) sawResume = true
        })
        val t0 = System.currentTimeMillis(); val r = e.run()
        check("queda: retry + retomada + sucesso", r.state == State.COMPLETED && sawRetry && sawResume, "retry=$sawRetry resume=$sawResume ${r.message}")
        check("queda: arquivo íntegro", dest.length() == size)
    }
    // 4. servidor ignora Range -> recomeça do zero e ainda assim completa
    run {
        val dest = fresh("norange")
        File(dest.path + ".part").writeBytes(ByteArray(5 * 1024 * 1024) { 1 })
        File(dest.path + ".part.json").writeText("etag=\"abc123\"\ntotal=$size\ndownloaded=5242880\n")
        val r = NevozDownloadEngine(dest, { "$base/norange" }, sha, 1024).run()
        check("sem Range: recomeça e valida SHA", r.state == State.COMPLETED && dest.length() == size, r.message)
    }
    // 5. link expirado (403) -> pede link novo
    run {
        val dest = fresh("expire"); var fresh = 0
        val r = NevozDownloadEngine(dest, { f -> if (f) { fresh++; "$base/expire?token=fresh" } else "$base/expire?token=old" }, sha, 1024, maxAttempts = 4).run()
        check("403: renova link e conclui", r.state == State.COMPLETED && fresh >= 1, "renovações=$fresh ${r.message}")
    }
    // 6. travamento (sem bytes) -> detecta, tenta de novo, retoma
    run {
        val dest = fresh("stall"); var sawRetry = false
        val r = NevozDownloadEngine(dest, { "$base/stall" }, sha, 1024, maxAttempts = 4, stallTimeoutMs = 2000, listener = { if (it.state == State.RETRYING) sawRetry = true }).run()
        check("travamento: detecta e conclui", r.state == State.COMPLETED && sawRetry, r.message)
    }
    // 7. SHA incorreto -> FAILED, arquivo descartado
    run {
        val dest = fresh("badsha")
        val r = NevozDownloadEngine(dest, { "$base/file" }, "00".repeat(32), 1024).run()
        check("SHA errado: FAILED e arquivo descartado", r.state == State.FAILED && !dest.exists(), r.message.take(80))
    }
    // 8. cancelamento mantém parcial e permite retomar
    run {
        val dest = fresh("cancel"); lateinit var eng: NevozDownloadEngine
        eng = NevozDownloadEngine(dest, { "$base/slow" }, sha, 1024, listener = { if (it.state == State.DOWNLOADING && it.downloadedBytes > 4_000_000) eng.cancel() })
        val r = eng.run()
        val part = File(dest.path + ".part")
        check("cancelar: CANCELLED com parcial mantido", r.state == State.CANCELLED && part.length() > 0 && !dest.exists(), "parcial=${part.length()}")
        val r2 = NevozDownloadEngine(dest, { "$base/file" }, sha, 1024).run()
        check("cancelar: retomar depois conclui", r2.state == State.COMPLETED && dest.length() == size, r2.message)
    }
    // 9. velocidade/ETA reportadas
    run {
        val dest = fresh("speed"); var speed = 0L; var eta: Long? = null
        NevozDownloadEngine(dest, { "$base/slow" }, sha, 1024, listener = { if (it.state == State.DOWNLOADING && it.bytesPerSecond > 0) { speed = it.bytesPerSecond; eta = it.etaSeconds } }).run()
        check("velocidade e ETA calculadas", speed > 0 && eta != null, "speed=${speed/1024}KB/s eta=$eta")
    }
    println(if (failures == 0) "TODOS OS TESTES PASSARAM" else "$failures FALHA(S)")
    System.exit(failures)
}
