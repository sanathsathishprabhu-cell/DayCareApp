package com.example.daycarecenterapp.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.daycarecenterapp.repository.AuthRepository

class LoginViewModelFactory(
    private val authRepository: AuthRepository,
    private val appContext: Context
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LoginViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return LoginViewModel(authRepository, appContext) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}