package com.example.lostfound.campus.model

import com.google.firebase.Timestamp

data class Report(
    var id: String = "",
    val type: String = "",
    val itemName: String = "",
    val description: String = "",
    val category: String = "",
    val location: String = "",
    val imageUrl: String = "",
    val userId: String = "",
    val userName: String = "",
    val userPhone: String = "",
    val timestamp: Timestamp = Timestamp.now(),
    val status: String = "OPEN"
)