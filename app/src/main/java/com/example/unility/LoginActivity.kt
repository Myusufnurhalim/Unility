package com.example.unility

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.unility.databinding.ActivityLoginBinding

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.mainLogin) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val prefs = getSharedPreferences("unility_session", Context.MODE_PRIVATE)
        val savedUser = prefs.getString("logged_in_user", null)
        if (!savedUser.isNullOrBlank()) {
            binding.etIdentifier.setText(savedUser)
        }

        binding.btnLogin.setOnClickListener {
            val identifier = binding.etIdentifier.text?.toString()?.trim().orEmpty()
            val password = binding.etPassword.text?.toString().orEmpty()

            binding.tilIdentifier.error = null
            binding.tilPassword.error = null

            if (identifier.isEmpty()) {
                binding.tilIdentifier.error = "Masukkan NIM mahasiswa"
                return@setOnClickListener
            }
            if (password.isEmpty()) {
                binding.tilPassword.error = "Masukkan kata sandi"
                return@setOnClickListener
            }

            val matchedUser = UserDataLoader.authenticate(this, identifier, password)
            if (matchedUser == null) {
                binding.tilPassword.error = "NIM atau kata sandi (1234) tidak sesuai"
                return@setOnClickListener
            }

            prefs.edit {
                putString("logged_in_user", matchedUser.nim)
                putString("logged_in_name", matchedUser.nama)
                putBoolean("is_guest", false)
            }

            navigateToMain()
        }

        binding.btnGuestMode.setOnClickListener {
            prefs.edit {
                putString("logged_in_user", "Tamu Kampus")
                putBoolean("is_guest", true)
            }

            navigateToMain()
        }
    }

    private fun navigateToMain() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }
}