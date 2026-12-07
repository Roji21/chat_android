package com.example.chat.ui.splash

import android.content.Intent
import android.os.Bundle
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.chat.MainActivity
import com.example.chat.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        tvStatus = findViewById(R.id.tvStatus)
        progressBar = findViewById(R.id.progressBar)

        mulaiPengecekanAwal()
    }

    private fun mulaiPengecekanAwal() {
        lifecycleScope.launch {
            // Tahap 1: Cek versi ke server (Mode Indeterminate / berjalan terus)
            progressBar.isIndeterminate = true
            tvStatus.text = "Memeriksa pembaruan sistem..."

            // Simulasi cek API GitHub (nanti diganti panggilan API asli)
            delay(1500)
            val adaUpdate = false // Ubah ke true untuk mengetes tampilan unduhan

            if (adaUpdate) {
                simulasiUnduhPatch()
            } else {
                tvStatus.text = "Sistem siap"
                delay(400)
                masukKeHalamanUtama()
            }
        }
    }

    private suspend fun simulasiUnduhPatch() {
        // Tahap 2: Ubah ProgressBar ke mode persentase (0 - 100%)
        progressBar.isIndeterminate = false
        for (persen in 0..100 step 10) {
            progressBar.progress = persen
            tvStatus.text = "Mengunduh pembaruan ($persen%)..."
            delay(250)
        }
        tvStatus.text = "Memasang pembaruan..."
    }

    private fun masukKeHalamanUtama() {
        startActivity(Intent(this, MainActivity::class.java))
        finish() // Tutup SplashActivity agar tidak bisa kembali ke sini dengan tombol Back
    }
}