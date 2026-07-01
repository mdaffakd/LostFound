package com.example.lostfound.campus.ui.detail

import android.annotation.SuppressLint
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.example.lostfound.campus.R
import com.example.lostfound.campus.databinding.FragmentDetailBinding
import com.example.lostfound.campus.model.Report
import java.text.SimpleDateFormat
import java.util.Locale

class DetailFragment : Fragment() {
    private var _binding: FragmentDetailBinding? = null
    private val binding get() = _binding!!
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()
        val reportId = arguments?.getString("reportId") ?: return
        loadDetail(reportId)
    }

    private fun loadDetail(reportId: String) {
        db.collection("reports").document(reportId).get()
            .addOnSuccessListener { doc ->
                if (!isAdded || _binding == null) return@addOnSuccessListener
                val report = doc.toObject(Report::class.java) ?: return@addOnSuccessListener
                report.id = doc.id
                displayReport(report)
            }
            .addOnFailureListener {
                Toast.makeText(context, "Gagal memuat detail", Toast.LENGTH_SHORT).show()
            }
    }

    @SuppressLint("SetTextI18n")
    @Suppress("SpellCheckingInspection")
    private fun displayReport(report: Report) {
        // Gambar
        if (report.imageUrl.isNotEmpty()) {
            Glide.with(this)
                .load(report.imageUrl)
                .placeholder(R.drawable.ic_image_placeholder)
                .centerCrop()
                .into(binding.ivDetailImage)

            // klik gambar untuk lihat ukuran penuh
            binding.ivDetailImage.setOnClickListener {
                ImageViewerDialogFragment.newInstance(report.imageUrl)
                    .show(childFragmentManager, "image_viewer")
            }
        } else {
            // Jika tidak ada foto, klik tidak melakukan apa-apa
            binding.ivDetailImage.setOnClickListener(null)
        }

        // Type
        binding.tvDetailType.text = if (report.type == "LOST") "HILANG" else "DITEMUKAN"
        binding.tvDetailType.setBackgroundColor(
            if (report.type == "LOST")
                ContextCompat.getColor(requireContext(), R.color.color_lost)
            else
                ContextCompat.getColor(requireContext(), R.color.color_found)
        )

        // Status
        binding.tvDetailStatus.text = if (report.status == "RESOLVED") "Selesai" else "Aktif"
        binding.tvDetailStatus.setBackgroundColor(
            if (report.status == "RESOLVED")
                ContextCompat.getColor(requireContext(), R.color.color_resolved)
            else
                ContextCompat.getColor(requireContext(), R.color.secondary)
        )

        binding.tvDetailItemName.text = report.itemName
        binding.tvDetailCategory.text = report.category
        binding.tvDetailLocation.text = report.location
        binding.tvDetailDescription.text = report.description
        binding.tvDetailReporter.text = report.userName

        val sdf = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale("id", "ID"))
        binding.tvDetailTime.text = sdf.format(report.timestamp.toDate())

        // Tombol Hubungi via WhatsApp
        binding.btnContact.setOnClickListener {
            openWhatsApp(report.userPhone, report.itemName, report.type)
        }

        // Tombol "Tandai Selesai" — hanya muncul jika pemilik laporan & status masih OPEN
        val currentUid = auth.currentUser?.uid
        if (currentUid == report.userId && report.status == "OPEN") {
            binding.btnMarkResolved.visibility = View.VISIBLE
        } else {
            binding.btnMarkResolved.visibility = View.GONE
        }

        binding.btnMarkResolved.setOnClickListener {
            showConfirmDialog(report.id)
        }
    }

    // Dialog konfirmasi sebelum ubah status
    @Suppress("SpellCheckingInspection")
    private fun showConfirmDialog(reportId: String) {
        AlertDialog.Builder(requireContext())
            .setTitle("Tandai Selesai?")
            .setMessage("Konfirmasi bahwa barang ini sudah berhasil ditemukan atau dikembalikan. Status tidak bisa diubah kembali.")
            .setPositiveButton("Ya, Selesai") { dialog: DialogInterface, _: Int ->
                dialog.dismiss()
                markAsResolved(reportId)
            }
            .setNegativeButton("Batal") { dialog: DialogInterface, _: Int ->
                dialog.dismiss()
            }
            .show()
    }

    // Update status ke Firestore
    @Suppress("SpellCheckingInspection")
    private fun markAsResolved(reportId: String) {
        binding.btnMarkResolved.isEnabled = false

        db.collection("reports").document(reportId)
            .update("status", "RESOLVED")
            .addOnSuccessListener {
                Toast.makeText(context, "Laporan ditandai selesai ✅", Toast.LENGTH_SHORT).show()
                // Reload detail agar badge status & tombol ikut berubah
                loadDetail(reportId)
            }
            .addOnFailureListener { e ->
                binding.btnMarkResolved.isEnabled = true
                Toast.makeText(context, "Gagal: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    @Suppress("SpellCheckingInspection")
    private fun openWhatsApp(phone: String, itemName: String, type: String) {
        if (phone.isEmpty()) {
            Toast.makeText(context, "Nomor WA tidak tersedia", Toast.LENGTH_SHORT).show()
            return
        }

        // Format nomor (hapus 0 depan, ganti dengan 62)
        val formattedPhone = if (phone.startsWith("0")) "62${phone.substring(1)}" else phone
        val typeText = if (type == "LOST") "kehilangan" else "temuan"
        val message = "Halo, saya melihat laporan $typeText barang \"$itemName\" di aplikasi LostFound Campus. Apakah sudah teratasi?"

        try {
            val url = "https://api.whatsapp.com/send?phone=$formattedPhone" +
                    "&text=${android.net.Uri.encode(message)}"
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        } catch (e: Exception) {
            Toast.makeText(context, "WhatsApp tidak terpasang", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}