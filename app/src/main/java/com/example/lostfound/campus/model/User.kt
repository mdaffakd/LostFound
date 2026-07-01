package com.example.lostfound.campus.model

data class User(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val npm: String = "",
    val phone: String = "",
    val faculty: String = "",
    val photoUrl: String = "",
    val role: String = "user"
)