package com.example.lostfound.campus.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.example.lostfound.campus.MainActivity
import com.example.lostfound.campus.R
import com.example.lostfound.campus.databinding.FragmentRegisterBinding
import com.example.lostfound.campus.model.User

class RegisterFragment : Fragment() {
    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var selectedFaculty = ""

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val faculties = resources.getStringArray(R.array.faculties).toList()
        val facultyAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, faculties)
        binding.actvFaculty.setAdapter(facultyAdapter)
        binding.actvFaculty.setOnItemClickListener { _, _, position, _ ->
            selectedFaculty = faculties[position]
        }

        binding.btnRegister.setOnClickListener { doRegister() }
        binding.tvLogin.setOnClickListener { findNavController().popBackStack() }
    }

    private fun doRegister() {
        val name = binding.etName.text.toString().trim()
        val npm = binding.etNpm.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()
        val phone = binding.etPhone.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()

        var isValid = true
        if (name.isEmpty()) { binding.tilName.error = "Kosong"; isValid = false } else binding.tilName.error = null
        if (npm.isEmpty()) { binding.tilNpm.error = "Kosong"; isValid = false } else binding.tilNpm.error = null
        if (email.isEmpty()) { binding.tilEmail.error = "Kosong"; isValid = false } else binding.tilEmail.error = null
        if (phone.isEmpty()) { binding.tilPhone.error = "Kosong"; isValid = false } else binding.tilPhone.error = null
        if (password.length < 6) { binding.tilPassword.error = "Min 6 char"; isValid = false } else binding.tilPassword.error = null
        if (selectedFaculty.isEmpty()) { binding.tilFaculty.error = "Pilih fakultas"; isValid = false } else binding.tilFaculty.error = null
        if (!isValid) return

        binding.progressBar.visibility = View.VISIBLE
        binding.btnRegister.isEnabled = false

        // Buat akun di Firebase Auth
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val uid = result.user!!.uid

                // Simpan data user ke Firestore
                val user = User(
                    uid = uid,
                    name = name,
                    email = email,
                    npm = npm,
                    phone = phone,
                    faculty = selectedFaculty,
                    role     = "user"
                )

                db.collection("users").document(uid).set(user)
                    .addOnSuccessListener {
                        binding.progressBar.visibility = View.GONE
                        Toast.makeText(context, "Akun berhasil dibuat! 🎉", Toast.LENGTH_SHORT).show()
                        startActivity(Intent(requireContext(), MainActivity::class.java))
                        requireActivity().finish()
                    }
            }
            .addOnFailureListener { e ->
                binding.progressBar.visibility = View.GONE
                binding.btnRegister.isEnabled = true
                Toast.makeText(context, "Gagal simpan data: ${e.message}", Toast.LENGTH_LONG).show()
            }
            .addOnFailureListener { e ->
                binding.progressBar.visibility = View.GONE
                binding.btnRegister.isEnabled = true
                Toast.makeText(context, "Registrasi gagal: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}