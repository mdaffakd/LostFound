package com.example.lostfound.campus.ui.admin

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.lostfound.campus.R
import com.example.lostfound.campus.databinding.ItemAdminReportBinding
import com.example.lostfound.campus.model.Report

class AdminReportAdapter(
    private val reports: MutableList<Report> = mutableListOf(),
    private val onResolveClick: (Report) -> Unit,
    private val onDeleteClick: (Report) -> Unit
) : RecyclerView.Adapter<AdminReportAdapter.AdminViewHolder>() {

    inner class AdminViewHolder(private val binding: ItemAdminReportBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(report: Report) {
            binding.tvItemName.text     = report.itemName
            binding.tvReporterName.text = "Oleh: ${report.userName}"

            binding.tvType.text = if (report.type == "LOST") "HILANG" else "DITEMUKAN"
            binding.tvType.setBackgroundColor(
                ContextCompat.getColor(
                    binding.root.context,
                    if (report.type == "LOST") R.color.color_lost else R.color.color_found
                )
            )

            binding.tvStatus.text = if (report.status == "RESOLVED") "Status: Selesai" else "Status: Aktif"

            if (report.imageUrl.isNotEmpty()) {
                Glide.with(binding.root.context)
                    .load(report.imageUrl)
                    .placeholder(R.drawable.ic_image_placeholder)
                    .centerCrop()
                    .into(binding.ivItemImage)
            } else {
                binding.ivItemImage.setImageResource(R.drawable.ic_image_placeholder)
            }

            // Tombol "Tandai Selesai" disembunyikan jika sudah selesai
            binding.btnAdminResolve.isEnabled = report.status != "RESOLVED"
            binding.btnAdminResolve.text = if (report.status == "RESOLVED")
                "Sudah Selesai" else "Tandai Selesai"

            binding.btnAdminResolve.setOnClickListener { onResolveClick(report) }
            binding.btnAdminDelete.setOnClickListener { onDeleteClick(report) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AdminViewHolder {
        val binding = ItemAdminReportBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return AdminViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AdminViewHolder, position: Int) {
        holder.bind(reports[position])
    }

    override fun getItemCount() = reports.size

    fun updateData(newReports: List<Report>) {
        reports.clear()
        reports.addAll(newReports)
        notifyDataSetChanged()
    }
}