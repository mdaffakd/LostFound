package com.example.lostfound.campus.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.example.lostfound.campus.R
import com.example.lostfound.campus.databinding.FragmentHomeBinding
import com.example.lostfound.campus.model.Report

class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var db: FirebaseFirestore
    private lateinit var adapter: ReportAdapter
    private var currentFilter = "ALL" // ALL, LOST, FOUND
    private var listenerRegistration: ListenerRegistration? = null
    private var allReports: List<Report> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        db = FirebaseFirestore.getInstance()

        // Setup RecyclerView
        adapter = ReportAdapter { report ->
            // Navigasi ke DetailFragment dengan reportId
            val bundle = bundleOf("reportId" to report.id)
            findNavController().navigate(R.id.action_home_to_detail, bundle)
        }
        binding.rvReports.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = this@HomeFragment.adapter
        }

        // Setup Filter Chips
        binding.chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            currentFilter = when {
                checkedIds.contains(R.id.chipLost) -> "LOST"
                checkedIds.contains(R.id.chipFound) -> "FOUND"
                else -> "ALL"
            }
            applyFilter()
        }

        loadReports()
    }

    private fun loadReports() {
        binding.progressBar.visibility = View.VISIBLE
        binding.tvEmpty.visibility     = View.GONE
        binding.rvReports.visibility   = View.GONE

        listenerRegistration?.remove()

        // Query sederhana tanpa whereEqualTo → tidak perlu composite index
        listenerRegistration = db.collection("reports")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (_binding == null) return@addSnapshotListener

                binding.progressBar.visibility = View.GONE

                if (error != null || snapshot == null) {
                    showEmpty()
                    return@addSnapshotListener
                }

                // Simpan semua data
                allReports = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(Report::class.java)?.also { it.id = doc.id }
                }

                // Terapkan filter yang sedang aktif
                applyFilter()
            }
    }

    // Filter dilakukan di memori — tidak butuh query Firestore baru
    private fun applyFilter() {
        val filtered = when (currentFilter) {
            "LOST"  -> allReports.filter { it.type == "LOST" }
            "FOUND" -> allReports.filter { it.type == "FOUND" }
            else    -> allReports
        }

        adapter.updateData(filtered)

        if (filtered.isEmpty()) {
            showEmpty()
        } else {
            binding.tvEmpty.visibility   = View.GONE
            binding.rvReports.visibility = View.VISIBLE
        }
    }

    private fun showEmpty() {
        binding.tvEmpty.visibility   = View.VISIBLE
        binding.rvReports.visibility = View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listenerRegistration?.remove()
        _binding = null
    }
}