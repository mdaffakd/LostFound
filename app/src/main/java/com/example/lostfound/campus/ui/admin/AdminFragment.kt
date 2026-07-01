package com.example.lostfound.campus.ui.admin

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.example.lostfound.campus.databinding.FragmentAdminBinding
import com.example.lostfound.campus.model.Report

/**
 * Halaman khusus Admin — menampilkan SEMUA laporan dari SEMUA user.
 * Admin bisa menghapus laporan siapapun, atau menandainya selesai.
 * Hanya bisa diakses dari ProfileFragment jika role user == "admin".
 */
class AdminFragment : Fragment() {

    private var _binding: FragmentAdminBinding? = null
    private val binding get() = _binding!!
    private lateinit var db: FirebaseFirestore
    private lateinit var adapter: AdminReportAdapter
    private var listenerRegistration: ListenerRegistration? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdminBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        db = FirebaseFirestore.getInstance()

        binding.toolbar.setNavigationOnClickListener {
            findNavController().popBackStack()
        }

        adapter = AdminReportAdapter(
            onResolveClick = { report -> markResolved(report) },
            onDeleteClick  = { report -> confirmDelete(report) }
        )

        binding.rvAllReports.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = this@AdminFragment.adapter
        }

        loadAllReports()
    }

    private fun loadAllReports() {
        binding.progressBar.visibility = View.VISIBLE

        listenerRegistration?.remove()

        // Admin melihat SEMUA laporan, tanpa filter userId
        listenerRegistration = db.collection("reports")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, _ ->
                if (_binding == null) return@addSnapshotListener
                binding.progressBar.visibility = View.GONE

                if (snapshot == null) {
                    binding.tvEmpty.visibility = View.VISIBLE
                    return@addSnapshotListener
                }

                val reports = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(Report::class.java)?.also { it.id = doc.id }
                }

                adapter.updateData(reports)

                binding.tvEmpty.visibility = if (reports.isEmpty()) View.VISIBLE else View.GONE
                binding.rvAllReports.visibility = if (reports.isEmpty()) View.GONE else View.VISIBLE
            }
    }

    private fun markResolved(report: Report) {
        db.collection("reports").document(report.id)
            .update("status", "RESOLVED")
            .addOnSuccessListener {
                Toast.makeText(context, "Ditandai selesai oleh Admin", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(context, "Gagal: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun confirmDelete(report: Report) {
        AlertDialog.Builder(requireContext())
            .setTitle("Hapus Laporan?")
            .setMessage("Laporan \"${report.itemName}\" akan dihapus permanen. Lanjutkan?")
            .setPositiveButton("Hapus") { dialog, _ ->
                dialog.dismiss()
                deleteReport(report)
            }
            .setNegativeButton("Batal") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun deleteReport(report: Report) {
        db.collection("reports").document(report.id)
            .delete()
            .addOnSuccessListener {
                Toast.makeText(context, "Laporan dihapus", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(context, "Gagal hapus: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listenerRegistration?.remove()
        _binding = null
    }
}