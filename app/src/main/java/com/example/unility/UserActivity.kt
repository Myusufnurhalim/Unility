package com.example.unility

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.unility.databinding.ActivityUserBinding

class UserActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUserBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityUserBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.mainUser) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        binding.btnBackFromUser.setOnClickListener {
            finish()
        }

        val prefs = getSharedPreferences("unility_session", Context.MODE_PRIVATE)
        val activeNim = prefs.getString("logged_in_user", null)
        val savedName = prefs.getString("logged_in_name", null)
        val isGuest = prefs.getBoolean("is_guest", false)

        val users = UserDataLoader.loadUsersFromJson(this)
        val activeUser = users.firstOrNull { it.nim.equals(activeNim, ignoreCase = true) }

        if (isGuest) {
            binding.tvStudentName.text = "Tamu Kampus"
            binding.tvStudentNim.text = "NIM: -"
            binding.tvStudentMajor.text = "Program Studi: -"
            binding.tvStudentFaculty.text = "Fakultas: -"
            binding.tvStudentStatus.text = "Status: Mode Tamu Kampus"
        } else if (activeUser != null) {
            binding.tvStudentName.text = activeUser.nama
            binding.tvStudentNim.text = "NIM: ${activeUser.nim}"
            binding.tvStudentMajor.text = "Program Studi: Sistem Informasi Geografis"
            binding.tvStudentFaculty.text = "Fakultas: Sekolah Vokasi"

        } else if (!activeNim.isNullOrBlank()) {
            binding.tvStudentName.text = savedName?.takeIf { it.isNotBlank() } ?: "Mahasiswa"
            binding.tvStudentNim.text = "NIM: $activeNim"
            binding.tvStudentMajor.text = "Program Studi: Sistem Informasi Geografis"
            binding.tvStudentFaculty.text = "Fakultas: Sekolah Vokasi"

        }

        binding.btnLogout.setOnClickListener {
            prefs.edit {
                remove("logged_in_user")
                remove("logged_in_name")
                putBoolean("is_guest", false)
            }

            val intent = Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
            finish()
        }
    }

    fun openLoginActivity() {
        startActivity(Intent(this, LoginActivity::class.java))
    }
}