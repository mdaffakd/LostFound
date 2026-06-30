package com.example.lostfound.campus.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.lostfound.campus.R
import com.example.lostfound.campus.databinding.ItemReportBinding
import com.example.lostfound.campus.model.Report
import java.text.SimpleDateFormat
import java.util.Locale

class ReportAdapter(
    private val reports: MutableList<Report> = mutableListOf(),
    private val onItemClick: (Report) -> Unit
) : RecyclerView.Adapter<ReportAdapter.ReportViewHolder>() {

    inner class ReportViewHolder(private val binding: ItemReportBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(report: Report) {
            binding.tvItemName.text = report.itemName
            binding.tvCategory.text = report.category
            binding.tvLocation.text = "📍 ${report.location}"

            val sdf = SimpleDateFormat("dd MMM, HH:mm", Locale("id", "ID"))
            binding.tvTime.text = sdf.format(report.timestamp.toDate())

            if (report.type == "LOST") {
                binding.tvType.text = "HILANG"
                binding.tvType.setBackgroundColor(ContextCompat.getColor(binding.root.context, R.color.color_lost))
            } else {
                binding.tvType.text = "DITEMUKAN"
                binding.tvType.setBackgroundColor(ContextCompat.getColor(binding.root.context, R.color.color_found))
            }

            if (report.status == "RESOLVED") {
                binding.tvStatus.text = "✓ Selesai"
                binding.tvStatus.setBackgroundColor(ContextCompat.getColor(binding.root.context, R.color.color_resolved))
                binding.tvStatus.visibility = View.VISIBLE
            } else {
                binding.tvStatus.visibility = View.GONE
            }

            if (report.imageUrl.isNotEmpty()) {
                Glide.with(binding.root.context).load(report.imageUrl).placeholder(R.drawable.ic_image_placeholder).centerCrop().into(binding.ivItemImage)
            } else {
                binding.ivItemImage.setImageResource(R.drawable.ic_image_placeholder)
            }

            binding.root.setOnClickListener { onItemClick(report) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReportViewHolder {
        val binding = ItemReportBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ReportViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ReportViewHolder, position: Int) = holder.bind(reports[position])
    override fun getItemCount() = reports.size

    fun updateData(newReports: List<Report>) {
        reports.clear()
        reports.addAll(newReports)
        notifyDataSetChanged()
    }
}