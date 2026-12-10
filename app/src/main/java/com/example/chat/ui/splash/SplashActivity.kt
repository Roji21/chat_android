package com.example.chat.ui.splash

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.example.chat.MainActivity
import com.example.chat.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class SplashActivity : AppCompatActivity() {

    // GANTI DENGAN USERNAME DAN NAMA REPO GITHUB KAMU
    private val GITHUB_USER = "Roji21"
    private val GITHUB_REPO = "chat_android"

    private lateinit var tvStatus: TextView
    private lateinit var progressBar: ProgressBar
    private var fileApkTerunduh: File? = null

    private val izinInstallLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        fileApkTerunduh?.let { pasangApk(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        tvStatus = findViewById(R.id.tvStatus)
        progressBar = findViewById(R.id.progressBar)

        cekPembaruanDariGitHub()
    }

    private fun cekPembaruanDariGitHub() {
        lifecycleScope.launch {
            progressBar.isIndeterminate = true
            tvStatus.text = "Memeriksa pembaruan..."

            val hasilCek = withContext(Dispatchers.IO) {
                ambilInfoRilisTerbaru()
            }

            if (hasilCek != null) {
                val (versiServer, urlApk) = hasilCek
                val versiLokal = packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.0"

                if (apakahVersiLebihBaru(versiServer, versiLokal) && urlApk.isNotEmpty()) {
                    unduhDanPasangApk(urlApk, versiServer)
                } else {
                    tvStatus.text = "Aplikasi sudah versi terbaru"
                    delay(400)
                    masukKeMainActivity()
                }
            } else {
                // Jika offline atau gagal cek server, tetap izinkan masuk aplikasi
                tvStatus.text = "Memuat aplikasi..."
                delay(400)
                masukKeMainActivity()
            }
        }
    }

    private suspend fun ambilInfoRilisTerbaru(): Pair<String, String>? {
        return try {
            val domainApi = "api" + "." + "github" + "." + "com"
            val uri = Uri.Builder()
                .scheme("https")
                .authority(domainApi)
                .appendPath("repos")
                .appendPath(GITHUB_USER)
                .appendPath(GITHUB_REPO)
                .appendPath("releases")
                .appendPath("latest")
                .build()

            val url = URL(uri.toString())
            val koneksi = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                setRequestProperty("User-Agent", "chat-android-updater")
                connectTimeout = 15000
                readTimeout = 15000
            }

            if (koneksi.responseCode == 200) {
                val responJson = koneksi.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responJson)
                val tagName = json.getString("tag_name").removePrefix("v")

                var downloadUrl = ""
                val assets = json.getJSONArray("assets")
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.getString("name").endsWith(".apk")) {
                        downloadUrl = asset.getString("browser_download_url")
                        break
                    }
                }
                Pair(tagName, downloadUrl)
            } else {
                withContext(Dispatchers.Main) {
                    tvStatus.text = "Gagal API: HTTP ${koneksi.responseCode}"
                }
                delay(3000)
                null
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                tvStatus.text = "Error: ${e.message}"
            }
            delay(3000)
            null
        }
    }


    private fun apakahVersiLebihBaru(versiServer: String, versiLokal: String): Boolean {
        val bagianServer = versiServer.split(".").map { it.toIntOrNull() ?: 0 }
        val bagianLokal = versiLokal.split(".").map { it.toIntOrNull() ?: 0 }
        val panjangMaks = maxOf(bagianServer.size, bagianLokal.size)

        for (i in 0 until panjangMaks) {
            val s = bagianServer.getOrElse(i) { 0 }
            val l = bagianLokal.getOrElse(i) { 0 }
            if (s > l) return true
            if (s < l) return false
        }
        return false
    }

    private suspend fun unduhDanPasangApk(urlApk: String, versiBaru: String) {
        progressBar.isIndeterminate = false
        progressBar.progress = 0
        tvStatus.text = "Mengunduh pembaruan v$versiBaru (0%)..."

        val fileApk = withContext(Dispatchers.IO) {
            try {
                val fileTujuan = File(cacheDir, "update_v$versiBaru.apk")
                if (fileTujuan.exists()) fileTujuan.delete()

                val koneksi = (URL(urlApk).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 15000
                }
                val ukuranTotal = koneksi.contentLength

                koneksi.inputStream.use { input ->
                    FileOutputStream(fileTujuan).use { output ->
                        val buffer = ByteArray(8192)
                        var totalTerunduh = 0L
                        var byteDibaca: Int

                        while (input.read(buffer).also { byteDibaca = it } != -1) {
                            output.write(buffer, 0, byteDibaca)
                            totalTerunduh += byteDibaca

                            if (ukuranTotal > 0) {
                                val persen = ((totalTerunduh * 100) / ukuranTotal).toInt()
                                withContext(Dispatchers.Main) {
                                    progressBar.progress = persen
                                    tvStatus.text = "Mengunduh pembaruan v$versiBaru ($persen%)..."
                                }
                            }
                        }
                    }
                }
                fileTujuan
            } catch (e: Exception) {
                null
            }
        }

        if (fileApk != null && fileApk.exists()) {
            fileApkTerunduh = fileApk
            tvStatus.text = "Memasang pembaruan..."
            pasangApk(fileApk)
        } else {
            Toast.makeText(this, "Gagal mengunduh pembaruan", Toast.LENGTH_SHORT).show()
            masukKeMainActivity()
        }
    }

    private fun pasangApk(fileApk: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            tvStatus.text = "Izinkan instalasi dari sumber ini..."
            val intentIzin = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:$packageName")
            )
            izinInstallLauncher.launch(intentIzin)
            return
        }

        val apkUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", fileApk)
        val intentInstall = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        startActivity(intentInstall)
    }

    private fun masukKeMainActivity() {
        val prefs = getSharedPreferences("SesiChatApp", Context.MODE_PRIVATE)
        val tokenTersimpan = prefs.getString("auth_token", null)

        if (tokenTersimpan.isNullOrEmpty()) {
            startActivity(Intent(this, com.example.chat.ui.auth.LoginActivity::class.java))
        } else {
            startActivity(Intent(this, MainActivity::class.java))
        }
        finish()
    }
}
