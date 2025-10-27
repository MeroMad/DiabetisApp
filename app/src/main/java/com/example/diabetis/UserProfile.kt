package com.example.diabetis

import com.google.firebase.Timestamp

data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val createdAt: Timestamp? = null // lo llenará el servidor
)