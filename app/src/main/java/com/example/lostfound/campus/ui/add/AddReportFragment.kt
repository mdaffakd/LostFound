package com.example.lostfound.campus.ui.add

import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.example.lostfound.campus.R
import com.example.lostfound.campus.databinding.FragmentAddReportBinding
import com.example.lostfound.campus.model.Report
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class AddReportFragment : Fragment() {
    private var _binding: FragmentAddReportBinding? = null
    private val binding get() = _binding!!
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private var selectedImageUri: Uri? = null
    private var selectedCategory = ""
    private var reportType = "LOST"


    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            binding.ivPreview.setImageURI(uri)
            binding.ivPreview.visibility = View.VISIBLE
            binding.layoutPickPlaceholder.visibility = View.GONE
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAddReportBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // Setup Category Dropdown
        val categories = resources.getStringArray(R.array.categories).toList()
        val catAdapter = ArrayAdapter(requireContext(),
            android.R.layout.simple_dropdown_item_1line, categories)
        binding.actvCategory.setAdapter(catAdapter)
        binding.actvCategory.setOnItemClickListener { _, _, position, _ ->
            selectedCategory = categories[position]
        }

        // Toggle jenis laporan
        binding.toggleType.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                reportType = if (checkedId == R.id.btnTypeLost) "LOST" else "FOUND"
            }
        }

        // Buka galeri
        binding.frameImagePicker.setOnClickListener {
            pickImage.launch("image/*")
        }

        binding.btnSubmit.setOnClickListener { submitReport() }
    }

    private fun submitReport() {
        val itemName    = binding.etItemName.text.toString().trim()
        val location    = binding.etLocation.text.toString().trim()
        val description = binding.etDescription.text.toString().trim()

        // Validasi semua field wajib
        var isValid = true
        if (itemName.isEmpty()) {
            binding.tilItemName.error = "Nama barang wajib diisi"; isValid = false
        } else binding.tilItemName.error = null

        if (selectedCategory.isEmpty() || selectedCategory == "Pilih Kategori") {
            binding.tilCategory.error = "Pilih kategori"; isValid = false
        } else binding.tilCategory.error = null

        if (location.isEmpty()) {
            binding.tilLocation.error = "Lokasi wajib diisi"; isValid = false
        } else binding.tilLocation.error = null

        if (description.isEmpty()) {
            binding.tilDescription.error = "Deskripsi wajib diisi"; isValid = false
        } else binding.tilDescription.error = null

        if (!isValid) return

        binding.progressBar.visibility = View.VISIBLE
        binding.btnSubmit.isEnabled    = false

        val uid = auth.currentUser?.uid ?: run {
            Toast.makeText(context, "Sesi habis, silakan login ulang", Toast.LENGTH_SHORT).show()
            return
        }

        // Jalankan proses async di coroutine scope milik Fragment
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                // Ambil data profil user dari Firestore
                // ✅ .await() bekerja karena import kotlinx.coroutines.tasks.await di atas
                val userSnapshot = db.collection("users").document(uid).get().await()
                val userName  = userSnapshot.getString("name")  ?: "Anonim"
                val userPhone = userSnapshot.getString("phone") ?: ""

                // Upload gambar ke ImgBB jika user memilih foto, jika tidak biarkan URL kosong
                val imageUrl = if (selectedImageUri != null) {
                    uploadImageToImgBB(selectedImageUri!!)  // suspend function, berjalan di IO
                } else {
                    ""
                }

                // Simpan laporan ke Firestore
                saveReportToFirestore(
                    itemName, location, description,
                    userName, userPhone, uid, imageUrl
                )

            } catch (e: Exception) {
                // Kembali ke Main thread untuk update UI
                withContext(Dispatchers.Main) {
                    if (_binding == null) return@withContext
                    binding.progressBar.visibility = View.GONE
                    binding.btnSubmit.isEnabled    = true
                    Toast.makeText(
                        context,
                        "Gagal: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    /**
     * Upload gambar ke ImgBB menggunakan OkHttp.
     * Berjalan di Dispatchers.IO (background thread).
     * Mengembalikan URL gambar jika berhasil.
     */
    private suspend fun uploadImageToImgBB(imageUri: Uri): String = withContext(Dispatchers.IO) {
        // 1. Baca file gambar sebagai bytes
        val inputStream = requireContext().contentResolver.openInputStream(imageUri)
            ?: throw Exception("Tidak bisa membaca file gambar")
        val imageBytes = inputStream.readBytes()
        inputStream.close()

        // 2. Encode ke Base64 (format yang diterima ImgBB)
        val base64Image = Base64.encodeToString(imageBytes, Base64.DEFAULT)

        // 3. Buat HTTP POST request ke ImgBB API
        val requestBody = FormBody.Builder()
            .add("key", IMGBB_API_KEY)
            .add("image", base64Image)
            .build()

        val request = Request.Builder()
            .url("https://api.imgbb.com/1/upload")
            .post(requestBody)
            .build()

        // 4. Eksekusi request dan parse response
        val client   = OkHttpClient()
        val response = client.newCall(request).execute()
        val responseBody = response.body?.string()
            ?: throw Exception("Response ImgBB kosong")

        val json = JSONObject(responseBody as String)

        if (!json.getBoolean("success")) {
            throw Exception("Upload ImgBB gagal. Cek API Key kamu.")
        }

        // 5. Kembalikan URL gambar yang sudah dihosting
        json.getJSONObject("data").getString("url")
    }

    /**
     * Simpan objek Report ke Firestore setelah gambar berhasil diupload.
     */
    private suspend fun saveReportToFirestore(
        itemName: String, location: String, description: String,
        userName: String, userPhone: String, uid: String, imageUrl: String
    ) {
        val report = Report(
            type        = reportType,
            itemName    = itemName,
            description = description,
            category    = selectedCategory,
            location    = location,
            imageUrl    = imageUrl,     // URL dari ImgBB (atau "" jika tanpa foto)
            userId      = uid,
            userName    = userName,
            userPhone   = userPhone,
            timestamp   = Timestamp.now(),
            status      = "OPEN"
        )

        // .await() menunggu sampai dokumen benar-benar tersimpan di Firestore
        db.collection("reports").add(report).await()

        // Kembali ke Main thread untuk navigasi
        withContext(Dispatchers.Main) {
            if (_binding == null) return@withContext
            binding.progressBar.visibility = View.GONE
            Toast.makeText(context, "Laporan berhasil dibuat! ✅", Toast.LENGTH_SHORT).show()
            findNavController().navigate(R.id.homeFragment)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val IMGBB_API_KEY = "ece05e11b14829c78e939559a6084f23"
    }
}