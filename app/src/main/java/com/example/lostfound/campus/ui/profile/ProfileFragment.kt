package com.example.lostfound.campus.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.example.lostfound.campus.AuthActivity
import com.example.lostfound.campus.databinding.FragmentProfileBinding
import com.example.lostfound.campus.model.Report
import com.example.lostfound.campus.ui.home.ReportAdapter
import androidx.core.os.bundleOf
import com.example.lostfound.campus.R

class ProfileFragment : Fragment() {
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var adapter: ReportAdapter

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
            }
    }

    private fun loadMyReports() {
        val uid = auth.currentUser?.uid ?: return

        db.collection("reports")
            .whereEqualTo("userId", uid)
            .orderBy("timestamp", Query.Direction.DESCENDING)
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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}