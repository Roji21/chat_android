package com.example.chat.ui.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.chat.MainActivity
import com.example.chat.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class LoginActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        val etLogin = findViewById<EditText>(R.id.etLogin)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val pbLogin = findViewById<ProgressBar>(R.id.pbLogin)

        btnLogin.setOnClickListener {
            val inputLogin = etLogin.text.toString().trim()
            val inputPassword = etPassword.text.toString()

            if (inputLogin.isEmpty() || inputPassword.isEmpty()) {
                Toast.makeText(this, "Username/Email dan kata sandi wajib diisi", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            prosesLoginKeServer(inputLogin, inputPassword, btnLogin, pbLogin)
        }
    }

    private fun prosesLoginKeServer(
        loginInput: String,
        passwordInput: String,
        btnLogin: Button,
        pbLogin: ProgressBar
    ) {
        lifecycleScope.launch {
            btnLogin.isEnabled = false
            pbLogin.visibility = View.VISIBLE

            val hasilJson = withContext(Dispatchers.IO) {
                kirimRequestLogin(loginInput, passwordInput)
            }

            btnLogin.isEnabled = true
            pbLogin.visibility = View.GONE

            if (hasilJson != null) {
                val status = hasilJson.optBoolean("status", false)
                val message = hasilJson.optString("message", "Terjadi kesalahan")

                if (status) {
                    val token = hasilJson.optString("token", "")
                    val userObj = hasilJson.optJSONObject("user")
                    val namaUser = userObj?.optString("name", "") ?: ""

                    // Simpan token sesi ke HP
                    val prefs = getSharedPreferences("SesiChatApp", Context.MODE_PRIVATE)
                    prefs.edit()
                        .putString("auth_token", token)
                        .putString("user_name", namaUser)
                        .apply()

                    Toast.makeText(this@LoginActivity, message, Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                    finish()
                } else {
                    Toast.makeText(this@LoginActivity, message, Toast.LENGTH_LONG).show()
                }
            } else {
                Toast.makeText(this@LoginActivity, "Gagal terhubung ke server", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun kirimRequestLogin(loginInput: String, passwordInput: String): JSONObject? {
        return try {
            val domainChat = "chat" + "." + "goji" + "." + "my" + "." + "id"
            val uri = Uri.Builder()
                .scheme("https")
                .authority(domainChat)
                .appendPath("api")
                .appendPath("android")
                .appendPath("login")
                .build()

            val url = URL(uri.toString())
            val koneksi = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                doOutput = true
                connectTimeout = 15000
                readTimeout = 15000
            }

            val bodyJson = JSONObject().apply {
                put("login_input", loginInput) // Ganti "email" jika di controller Laravel pakai $request->email
                put("password", passwordInput)
            }

            OutputStreamWriter(koneksi.outputStream).use { writer ->
                writer.write(bodyJson.toString())
                writer.flush()
            }

            val stream = if (koneksi.responseCode in 200..299) {
                koneksi.inputStream
            } else {
                koneksi.errorStream
            }

            val responTeks = stream?.bufferedReader()?.use { it.readText() } ?: return null
            JSONObject(responTeks)
        } catch (e: Exception) {
            null
        }
    }
}
