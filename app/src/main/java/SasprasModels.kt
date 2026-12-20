package com.example.unility

import android.content.Context
import org.json.JSONObject
import java.io.IOException

// Konstanta kategori agar penamaan konsisten di data JSON, filter, dan tampilan
object SarprasCategories {
    const val ALL = "Semua"
    const val UTILITAS = "Utilitas"
    const val AKADEMIK = "Akademik"
    const val LOUNGE = "Lounge"
    const val UNILITY = "Unility"
    const val GAWAT_DARURAT = "Gawat Darurat"

    // Daftar kategori utama sesuai dataset UniLity UGM
    fun getFilterCategories(): List<String> {
        return listOf(ALL, UTILITAS, AKADEMIK, LOUNGE)
    }
}

// Model data utama untuk setiap sarana/prasarana kampus
data class SarprasItem(
    val id: String,
    val name: String,
    val category: String,
    val locationName: String,
    val description: String,
    val latitude: Double,
    val longitude: Double
)

// Model data dummy profil mahasiswa untuk halaman User
data class StudentProfile(
    val fullName: String,
    val nim: String,
    val major: String,
    val faculty: String,
    val email: String,
    val status: String
)

// Sumber data dummy profil mahasiswa terpusat di level package com.example.unility
object DummyStudentData {
    val currentStudent = StudentProfile(
        fullName = "Raka Pratama Wijaya",
        nim = "23/518290/TK/56789",
        major = "Teknologi Informasi",
        faculty = "Fakultas Teknik",
        email = "raka.pratama@mail.kampus.ac.id",
        status = "Mahasiswa Aktif • KampuSpot"
    )
}

// Data pilihan basemap OpenFreeMap untuk halaman Settings
data class BasemapOption(
    val label: String,
    val styleUrl: String
)

// Penyedia data fasilitas murni dari file JSON di folder assets
object DummySarprasData {

    private const val ASSET_FILE_NAME = "UniLity_UGM_Facility_Coordinates.json"

    fun getSarprasList(context: Context): List<SarprasItem> {
        return loadFromAssets(context, ASSET_FILE_NAME)
    }

    private fun loadFromAssets(context: Context, fileName: String): List<SarprasItem> {
        return try {
            val jsonString = context.assets.open(fileName).bufferedReader().use { it.readText() }
            val root = JSONObject(jsonString)
            val recordsArray = root.optJSONArray("records") ?: return emptyList()

            val result = mutableListOf<SarprasItem>()
            for (i in 0 until recordsArray.length()) {
                val obj = recordsArray.optJSONObject(i) ?: continue
                val lat = obj.optDouble("latitude", Double.NaN)
                val lng = obj.optDouble("longitude", Double.NaN)
                if (lat.isNaN() || lng.isNaN() || lat == 0.0 || lng == 0.0) continue
                if (lat !in -90.0..90.0 || lng !in -180.0..180.0) continue

                val id = obj.optString("id", "sarpras_${i + 1}")
                val name = obj.optString("name", "Fasilitas UGM")
                val category = obj.optString("category", SarprasCategories.UTILITAS)
                val area = obj.optString("area", "Kawasan Kampus UGM")
                val subcategory = obj.optString("subcategory", "")
                val locationName = if (subcategory.isNotBlank()) "$area • $subcategory" else area
                val description = obj.optString("description", "")

                result.add(
                    SarprasItem(
                        id = id,
                        name = name,
                        category = category,
                        locationName = locationName,
                        description = description,
                        latitude = lat,
                        longitude = lng
                    )
                )
            }
            result
        } catch (_: IOException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    // Fungsi bantu menyaring sarana berdasarkan kategori terpilih dan kata kunci pencarian
    fun filterSarpras(
        context: Context,
        category: String = SarprasCategories.ALL,
        query: String = "",
        sourceList: List<SarprasItem> = getSarprasList(context)
    ): List<SarprasItem> {
        val cleanQuery = query.trim().lowercase()

        return sourceList.filter { item ->
            val matchesCategory = category == SarprasCategories.ALL ||
                    item.category.equals(category, ignoreCase = true)

            val matchesQuery = cleanQuery.isEmpty() ||
                    item.name.lowercase().contains(cleanQuery) ||
                    item.locationName.lowercase().contains(cleanQuery) ||
                    item.description.lowercase().contains(cleanQuery) ||
                    item.category.lowercase().contains(cleanQuery)

            matchesCategory && matchesQuery
        }
    }

    // Pilihan basemap OpenFreeMap untuk tab Settings
    fun getBasemapOptions(): List<BasemapOption> {
        return listOf(
            BasemapOption(
                label = "Liberty",
                styleUrl = "https://tiles.openfreemap.org/styles/liberty"
            ),
            BasemapOption(
                label = "Bright",
                styleUrl = "https://tiles.openfreemap.org/styles/bright"
            ),
            BasemapOption(
                label = "Positron",
                styleUrl = "https://tiles.openfreemap.org/styles/positron"
            )
        )
    }
}