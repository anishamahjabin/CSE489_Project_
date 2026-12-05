package com.campusconnect.app.ui.auth

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.campusconnect.app.databinding.ActivityAuthBinding
import com.campusconnect.app.util.applySystemBarInsets

/** Hosts the signed-out screens: Login (start), Register and Forgot password. */
class AuthActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemBarInsets(binding.root)
    }
}
