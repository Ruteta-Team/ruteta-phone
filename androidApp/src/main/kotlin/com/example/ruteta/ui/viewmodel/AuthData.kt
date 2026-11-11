package com.example.ruteta.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.example.ruteta.data.AuthData
import com.example.ruteta.data.UserProfile

class AuthViewModel : ViewModel() {
    val currentUser: UserProfile?
        get() = AuthData.currentUser

    fun loginOrRegister(email: String, username: String = "ruteta") {
        AuthData.login(email = email, username = username)
    }

    fun logout() {
        AuthData.logout()
    }
}
