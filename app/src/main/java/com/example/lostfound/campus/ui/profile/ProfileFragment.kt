package com.example.lostfound.campus.ui.profile

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.example.lostfound.campus.AuthActivity
import com.example.lostfound.campus.R
import com.example.lostfound.campus.databinding.FragmentProfileBinding
import com.example.lostfound.campus.model.Report
import com.example.lostfound.campus.ui.home.ReportAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class ProfileFragment : Fragment() {
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var adapter: ReportAdapter
    private val IMGBB_API_KEY = "ece05e11b14829c78e939559a6084f23"

    private val pickProfileImage = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            uploadProfilePhoto(uri)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // Setup RecyclerView (riwayat laporan user ini)
        adapter = ReportAdapter { report ->
            val bundle = bundleOf("reportId" to report.id)
            findNavController().navigate(R.id.action_profile_to_detail, bundle)
        }

        binding.rvMyReports.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = this@ProfileFragment.adapter
            isNestedScrollingEnabled = false
        }

        binding.civPhoto.setOnClickListener {
            pickProfileImage.launch("image/*")
        }
        binding.btnEditPhoto.setOnClickListener {
            pickProfileImage.launch("image/*")
        }

        loadUserProfile()
        loadMyReports()

        binding.btnLogout.setOnClickListener {
            auth.signOut()
            Toast.makeText(context, "Berhasil keluar", Toast.LENGTH_SHORT).show()
            startActivity(Intent(requireContext(), AuthActivity::class.java))
            requireActivity().finish()
        }
    }

    private fun loadUserProfile() {
        val uid = auth.currentUser?.uid ?: return

        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                if (_binding == null) return@addOnSuccessListener
                binding.tvProfileName.text = doc.getString("name") ?: "-"
                binding.tvProfileNpm.text = "NPM: ${doc.getString("npm") ?: "-"}"
                binding.tvProfileFaculty.text = doc.getString("faculty") ?: "-"
                binding.tvProfileEmail.text = doc.getString("email") ?: "-"

                // Menampilkan foto profil jika sudah pernah diupload
                val photoUrl = doc.getString("photoUrl") ?: ""
                if (photoUrl.isNotEmpty()) {
                    Glide.with(this)
                        .load(photoUrl)
                        .placeholder(R.mipmap.ic_launcher_round)
                        .into(binding.civPhoto)
                }

                // Cek role, tampilkan tombol Panel Admin jika role == "admin"
                val role = doc.getString("role") ?: "user"
                if (role == "admin") {
                    binding.btnAdminPanel.visibility = View.VISIBLE
                    binding.btnAdminPanel.setOnClickListener {
                        findNavController().navigate(R.id.action_profile_to_admin)
                    }
                } else {
                    binding.btnAdminPanel.visibility = View.GONE
                }
            }
    }

    private fun loadMyReports() {
        val uid = auth.currentUser?.uid ?: return

        db.collection("reports")
            .whereEqualTo("userId", uid)
            .addSnapshotListener { snapshot, _ ->
                if (_binding == null || snapshot == null) return@addSnapshotListener

                val reports = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(Report::class.java)?.also { it.id = doc.id }
                }

                adapter.updateData(reports)

                // Hitung stats
                val lostCount = reports.count { it.type == "LOST" }
                val foundCount = reports.count { it.type == "FOUND" }
                binding.tvCountLost.text = lostCount.toString()
                binding.tvCountFound.text = foundCount.toString()
            }
    }

    // Upload foto profil ke ImgBB, lalu simpan URL-nya ke Firestore
    private fun uploadProfilePhoto(imageUri: Uri) {
        val uid = auth.currentUser?.uid ?: return

        binding.progressPhoto.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val photoUrl = uploadImageToImgBB(imageUri)

                db.collection("users").document(uid)
                    .update("photoUrl", photoUrl)
                    .await()

                withContext(Dispatchers.Main) {
                    if (_binding == null) return@withContext
                    binding.progressPhoto.visibility = View.GONE
                    Glide.with(this@ProfileFragment)
                        .load(photoUrl)
                        .into(binding.civPhoto)
                    Toast.makeText(context, "Foto profil diperbarui ✅", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (_binding == null) return@withContext
                    binding.progressPhoto.visibility = View.GONE
                    Toast.makeText(context, "Gagal upload foto: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private suspend fun uploadImageToImgBB(imageUri: Uri): String = withContext(Dispatchers.IO) {
        val inputStream = requireContext().contentResolver.openInputStream(imageUri)
            ?: throw Exception("Tidak bisa membaca file gambar")
        val imageBytes = inputStream.readBytes()
        inputStream.close()

        val base64Image = Base64.encodeToString(imageBytes, Base64.DEFAULT)

        val requestBody = FormBody.Builder()
            .add("key", IMGBB_API_KEY)
            .add("image", base64Image)
            .build()

        val request = Request.Builder()
            .url("https://api.imgbb.com/1/upload")
            .post(requestBody)
            .build()

        val client   = OkHttpClient()
        val response = client.newCall(request).execute()
        val responseBody = response.body?.string() ?: throw Exception("Response ImgBB kosong")

        val json = JSONObject(responseBody)
        if (!json.getBoolean("success")) {
            throw Exception("Upload ImgBB gagal")
        }

        json.getJSONObject("data").getString("url")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}