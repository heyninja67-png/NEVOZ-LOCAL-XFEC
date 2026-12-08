package com.nevoz.app.windows

import org.json.JSONObject
import java.io.File
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID

/**
 * Obtains official Windows 10 22H2 x64 links through Microsoft's public
 * software-download workflow. Signed URLs expire; resolve a fresh link for a
 * new transfer instead of shipping or hard-coding one.
 */
class NevozWindowsIsoDownloader {
    companion object {
        private const val ORG_ID = "y6jn8c31"
        private const val PROFILE_ID = "606624d44113"
        private const val INSTANCE_ID = "560dc9f3-1aa5-4a2f-b63c-9e18f8d0e175"
        private const val WINDOWS_10_22H2_EDITION_ID = "2618"
        private const val LOCALE = "pt-BR"
        private const val EXPECTED_SHA256 =
            "0CA714572FCB5B8CE480ACC3C93EAF2F34CC6507DF5F693CFF021BF4A32FAC68"
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val MIN_ISO_BYTES = 1024L * 1024L * 1024L
    }

    data class ResolvedIso(val url: String)

    private val cookieManager = CookieManager(null, CookiePolicy.ACCEPT_ALL)

    fun resolveWindows10X64PtBr(): Result<ResolvedIso> {
        return try {
            val sessionId = UUID.randomUUID().toString()

            // Microsoft's public anti-abuse handshake, following the public Fido workflow.
            request(
                "https://vlscppe.microsoft.com/tags?org_id=$ORG_ID&session_id=" + enc(sessionId)
            )

            val challengeUrl =
                "https://ov-df.microsoft.com/mdt.js?instanceId=$INSTANCE_ID&PageId=si&session_id=" +
                    enc(sessionId)
            val challenge = request(challengeUrl)
            val widthToken = Regex("[?&]w=([A-F0-9]+)", RegexOption.IGNORE_CASE)
                .find(challenge)?.groupValues?.get(1)
                ?: throw IllegalStateException("A Microsoft não liberou o token de validação da sessão.")
            val rticks = Regex("""rticks\s*=\s*["']\+?(\d+)""", RegexOption.IGNORE_CASE)
                .find(challenge)?.groupValues?.get(1)
                ?: throw IllegalStateException("A Microsoft não retornou o marcador de validação.")

            val validationUrl =
                "https://ov-df.microsoft.com/?session_id=" + enc(sessionId) +
                    "&CustomerId=$INSTANCE_ID&PageId=si&w=$widthToken&mdt=" +
                    System.currentTimeMillis() + "&rticks=$rticks"
            // Microsoft may reply with an empty 200 or a redirect; both complete the challenge.
            request(validationUrl, allowRedirectResponse = true, allowEmptyResponse = true)

            val skuUrl =
                "https://www.microsoft.com/software-download-connector/api/getskuinformationbyproductedition" +
                    "?profile=$PROFILE_ID&productEditionId=$WINDOWS_10_22H2_EDITION_ID" +
                    "&SKU=undefined&friendlyFileName=undefined&Locale=$LOCALE&sessionID=" + enc(sessionId)
            val skuResponse = JSONObject(request(skuUrl))
            throwMicrosoftError(skuResponse)

            val skus = skuResponse.optJSONArray("Skus")
                ?: throw IllegalStateException("A Microsoft não retornou os idiomas disponíveis.")
            var selectedSku: String? = null
            for (index in 0 until skus.length()) {
                val sku = skus.optJSONObject(index) ?: continue
                val language = sku.optString("Language")
                val localized = sku.optString("LocalizedLanguage")
                val normalized = (language + " " + localized).lowercase()
                val portugueseBrazil =
                    normalized.contains("pt-br") ||
                        (normalized.contains("portugu") &&
                            (normalized.contains("brazil") || normalized.contains("brasil")))
                if (portugueseBrazil) {
                    selectedSku = sku.optString("Id").takeIf { it.isNotBlank() }
                    if (selectedSku != null) break
                }
            }
            val skuId = selectedSku
                ?: throw IllegalStateException("Português (Brasil) não apareceu na lista da Microsoft.")

            val linksUrl =
                "https://www.microsoft.com/software-download-connector/api/GetProductDownloadLinksBySku" +
                    "?profile=$PROFILE_ID&productEditionId=undefined&SKU=" + enc(skuId) +
                    "&friendlyFileName=undefined&Locale=$LOCALE&sessionID=" + enc(sessionId)
            val linksResponse = JSONObject(
                request(
                    linksUrl,
                    referer = "https://www.microsoft.com/pt-br/software-download/windows10ISO"
                )
            )
            throwMicrosoftError(linksResponse)

            val options = linksResponse.optJSONArray("ProductDownloadOptions")
                ?: throw IllegalStateException("A Microsoft não retornou as opções de download.")
            var officialUrl: String? = null
            for (index in 0 until options.length()) {
                val option = options.optJSONObject(index) ?: continue
                // Microsoft's connector identifies x64 using DownloadType=1.
                if (option.optInt("DownloadType", -1) != 1) continue
                val candidate = option.optString("Uri")
                if (isOfficialIsoUrl(candidate)) {
                    officialUrl = candidate
                    break
                }
            }
            Result.success(
                ResolvedIso(
                    officialUrl ?: throw IllegalStateException("A Microsoft não retornou um link x64 válido.")
                )
            )
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    fun verifyOfficialIso(file: File, onProgress: (Int) -> Unit = {}): Result<String> {
        return try {
            if (!file.isFile || file.length() < MIN_ISO_BYTES) {
                throw IllegalStateException("O arquivo está incompleto ou não parece uma ISO do Windows.")
            }
            val digest = MessageDigest.getInstance("SHA-256")
            val total = file.length()
            var readTotal = 0L
            var lastReported = -1
            file.inputStream().buffered(1024 * 1024).use { input ->
                val buffer = ByteArray(1024 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                    readTotal += count
                    val percent = (readTotal * 100L / total).toInt().coerceIn(0, 100)
                    if (percent != lastReported) {
                        lastReported = percent
                        onProgress(percent)
                    }
                }
            }
            val actual = digest.digest().joinToString("") { "%02X".format(it) }
            if (!actual.equals(EXPECTED_SHA256, ignoreCase = true)) {
                throw IllegalStateException(
                    "A ISO não corresponde ao SHA-256 oficial publicado pela Microsoft. O arquivo foi rejeitado."
                )
            }
            onProgress(100)
            Result.success(actual)
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    private fun request(
        address: String,
        referer: String? = null,
        allowRedirectResponse: Boolean = false,
        allowEmptyResponse: Boolean = false
    ): String {
        val url = URL(address)
        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = 30_000
        connection.readTimeout = 60_000
        connection.instanceFollowRedirects = false
        connection.requestMethod = "GET"
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.setRequestProperty("Accept", "application/json,text/javascript,text/html,*/*")
        connection.setRequestProperty("Accept-Language", "pt-BR,pt;q=0.9,en-US;q=0.8,en;q=0.7")
        connection.setRequestProperty("Cache-Control", "no-cache")
        if (!referer.isNullOrBlank()) connection.setRequestProperty("Referer", referer)

        cookieManager.get(url.toURI(), emptyMap()).forEach { (name, values) ->
            if (values.isNotEmpty()) connection.setRequestProperty(name, values.joinToString("; "))
        }

        try {
            connection.connect()
            cookieManager.put(url.toURI(), connection.headerFields)
            val code = connection.responseCode
            if (allowRedirectResponse && code in 300..399) return ""
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("A Microsoft respondeu HTTP $code ao preparar a ISO.")
            }
            if (body.isBlank() && !allowEmptyResponse) {
                throw IllegalStateException("A Microsoft retornou uma resposta vazia.")
            }
            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun throwMicrosoftError(response: JSONObject) {
        val errors = response.optJSONArray("Errors") ?: return
        if (errors.length() == 0) return
        val value = errors.optJSONObject(0)?.optString("Value")?.takeIf { it.isNotBlank() }
        throw IllegalStateException(value ?: "A Microsoft não permitiu emitir o link da ISO neste momento.")
    }

    private fun isOfficialIsoUrl(value: String): Boolean {
        return try {
            val parsed = URL(value)
            val host = parsed.host.lowercase()
            val microsoftHost =
                host == "microsoft.com" || host.endsWith(".microsoft.com") ||
                    host == "windows.com" || host.endsWith(".windows.com")
            parsed.protocol == "https" &&
                microsoftHost &&
                parsed.path.contains(".iso", ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
