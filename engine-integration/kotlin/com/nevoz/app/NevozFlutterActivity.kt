package com.nevoz.app

import android.app.NativeActivity
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.os.StatFs
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import com.nevoz.app.windows.NevozWindowsVmActivity
import java.io.File

/**
 * Flutter is the presentation layer only. PRoot and QEMU remain in their
 * existing native activities and keep their existing storage locations.
 */
class NevozFlutterActivity : FlutterActivity() {
    private val channelName = "com.nevoz.app/nevoz_platform"
    private lateinit var preferences: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        preferences = getSharedPreferences("nevoz.native", MODE_PRIVATE)
        super.onCreate(savedInstanceState)
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, channelName)
            .setMethodCallHandler { call, result ->
                try {
                    when (call.method) {
                        "getStatus" -> result.success(readStatus())
                        "startLinux" -> {
                            val distro = call.argument<String>("distro") ?: "arch"
                            startLinux(distro, result)
                        }
                        "startWindows" -> {
                            startActivity(Intent(this, NevozWindowsVmActivity::class.java))
                            result.success(true)
                        }
                        "getInstallerLogs" -> {
                            val distro = call.argument<String>("distro") ?: "debian"
                            result.success(readInstallerLogs(distro))
                        }
                        "shareInstallerLogs" -> {
                            val distro = call.argument<String>("distro") ?: "debian"
                            shareInstallerLogs(distro)
                            result.success(true)
                        }
                        else -> result.notImplemented()
                    }
                } catch (error: Exception) {
                    result.error("NEVOZ_NATIVE_ERROR", error.message ?: "Erro nativo", null)
                }
            }
    }

    private fun startLinux(distro: String, result: MethodChannel.Result) {
        val safeDistro = when (distro) {
            "arch", "debian", "mint" -> distro
            else -> "arch"
        }
        val root = distroRoot(safeDistro)
        val available = StatFs(filesDir.absolutePath).availableBytes
        if (!root.exists() && available < 4L * 1024L * 1024L * 1024L) {
            result.error(
                "LOW_STORAGE",
                "Libere pelo menos 4 GB para preparar esse ambiente Linux.",
                null
            )
            return
        }
        preferences.edit().putString("linux_distro", safeDistro).apply()
        startActivity(Intent(this, NativeActivity::class.java))
        result.success(true)
    }

    private fun distroRoot(distro: String): File {
        return if (distro == "arch") {
            File(filesDir, "arch")
        } else {
            File(File(filesDir, "linux"), distro)
        }
    }

    private fun isLinuxInstalled(distro: String): Boolean {
        val root = distroRoot(distro)
        val desktopReady = if (distro == "mint") {
            File(root, "usr/bin/cinnamon").isFile &&
                File(root, "usr/bin/cinnamon-session-cinnamon").isFile
        } else {
            File(root, "usr/bin/xfce4-session").isFile
        }
        return desktopReady && File(root, "usr/bin/labwc").isFile
    }

    private fun hasLinuxRootfs(distro: String): Boolean {
        val root = distroRoot(distro)
        return root.isDirectory && (root.list()?.isNotEmpty() == true)
    }

    private fun readStatus(): Map<String, Any> {
        val status = mutableMapOf<String, Any>()
        status["availableBytes"] = StatFs(filesDir.absolutePath).availableBytes
        status["selectedDistro"] = preferences.getString("linux_distro", "arch") ?: "arch"
        for (distro in listOf("arch", "debian", "mint")) {
            status["${distro}Installed"] = isLinuxInstalled(distro)
            status["${distro}RootfsExists"] = hasLinuxRootfs(distro)
        }
        val windowsDir = File(filesDir, "windows10")
        val windowsDiskExists = windowsDir.isDirectory &&
            (File(windowsDir, "windows10.qcow2").isFile ||
             File(windowsDir, "windows10.img").isFile ||
             File(windowsDir, "windows10.raw").isFile)
        status["windowsDiskExists"] = windowsDiskExists
        // A virtual disk may be empty or contain only the installer.
        // Report installed only after the user confirms reaching the real desktop.
        val windowsPreferences = getSharedPreferences("nevoz.windows", MODE_PRIVATE)
        status["windowsInstalled"] = windowsDiskExists &&
            windowsPreferences.getBoolean("windows_desktop_confirmed", false)
        return status
    }

    private fun logFile(distro: String): File {
        val safeDistro = when (distro) {
            "arch", "debian", "mint" -> distro
            else -> "debian"
        }
        return File(File(filesDir, "nevoz-logs"), "${safeDistro}-install.log")
    }

    private fun readInstallerLogs(distro: String): String {
        val file = logFile(distro)
        if (!file.isFile) {
            return "Nenhum log foi salvo para esse ambiente ainda.\n\nO NEVOZ passará a registrar as saídas do instalador, inclusive erros do APT, nessa atualização."
        }
        val bytes = file.readBytes()
        val start = (bytes.size - 160_000).coerceAtLeast(0)
        return String(bytes, start, bytes.size - start, Charsets.UTF_8)
    }

    private fun shareInstallerLogs(distro: String) {
        val text = readInstallerLogs(distro)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "NEVOZ - diagnóstico ${distro}")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, "Compartilhar diagnóstico NEVOZ"))
    }
}
