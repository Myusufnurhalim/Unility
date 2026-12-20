package com.example.unility

import android.content.Context
import org.json.JSONArray

data class UserAccount(
    val nama: String,
    val nim: String,
    val pass: String
)

object UserDataLoader {

    fun loadUsersFromJson(context: Context, fileName: String = "users.json"): List<UserAccount> {
        return try {
            val jsonText = context.assets.open(fileName).bufferedReader().use { it.readText() }
            val array = JSONArray(jsonText)
            val result = mutableListOf<UserAccount>()

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val nama = obj.optString("nama").trim()
                val nim = obj.optString("nim").trim()
                val pass = obj.optString("pass").trim()
                if (nama.isNotEmpty() && nim.isNotEmpty()) {
                    result.add(UserAccount(nama = nama, nim = nim, pass = pass))
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun authenticate(context: Context, nimOrNameInput: String, passwordInput: String): UserAccount? {
        val cleanInput = nimOrNameInput.trim()
        return loadUsersFromJson(context).firstOrNull { user ->
            user.nim.equals(cleanInput, ignoreCase = true) && user.pass == passwordInput
        }
    }
}