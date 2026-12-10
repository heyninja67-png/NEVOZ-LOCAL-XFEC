package com.nevoz.app.windows

import com.nevoz.app.windows.NevozDownloadEngine.Snapshot
import com.nevoz.app.windows.NevozDownloadEngine.State

/**
 * Converte o estado do [NevozDownloadEngine] em textos para a interface nativa.
 * Reutilizável por qualquer tela de download (Windows, Linux...). Sem dependência de Android.
 */
object NevozDownloadPresenter {
    data class Presentation(
        val heading: String,
        val message: String,
        /** Linha de métricas: bytes, velocidade, tempo restante. Vazia quando não há nada honesto a mostrar. */
        val detail: String,
        /** null = barra indeterminada (tamanho desconhecido ou ainda conectando). */
        val percent: Int?,
        val canCancel: Boolean
    )

    fun present(s: Snapshot, subject: String): Presentation {
        val fmt = NevozDownloadEngine::formatBytes
        val sizePart = when {
            s.totalBytes > 0 -> "${fmt(s.downloadedBytes)} de ${fmt(s.totalBytes)}"
            s.downloadedBytes > 0 -> "${fmt(s.downloadedBytes)} baixados"
            else -> ""
        }
        val speedPart = if (s.state == State.DOWNLOADING) {
            if (s.bytesPerSecond > 0) "${fmt(s.bytesPerSecond)}/s" else "aguardando dados…"
        } else ""
        val etaPart = if (s.state == State.DOWNLOADING && s.etaSeconds != null && s.bytesPerSecond > 0)
            "restam ${NevozDownloadEngine.formatEta(s.etaSeconds)}" else ""
        val detail = listOf(sizePart, speedPart, etaPart).filter { it.isNotEmpty() }.joinToString("  ·  ")
        val tryPart = if (s.attempt > 1) "  ·  tentativa ${s.attempt}" else ""

        return when (s.state) {
            State.IDLE -> Presentation("Preparando", s.message, "", null, false)
            State.CONNECTING -> Presentation("Conectando", s.message, sizePart, null, true)
            State.DOWNLOADING -> Presentation(
                if (s.resumed) "Continuando $subject" else "Baixando $subject",
                s.message, detail + tryPart, s.percent, true
            )
            State.RETRYING -> Presentation("Reconectando", s.message, sizePart, null, true)
            State.VERIFYING -> Presentation("Verificando $subject", "Conferindo a integridade do arquivo. Isso pode levar alguns minutos.",
                "${s.percent ?: 0}% verificado", s.percent, true)
            State.COMPLETED -> Presentation("$subject pronto", s.message, sizePart, 100, false)
            State.FAILED -> Presentation("Download não concluído", s.error ?: s.message, sizePart, s.percent, false)
            State.CANCELLED -> Presentation("Download cancelado", s.message, sizePart, s.percent, false)
        }
    }
}
