package com.example.munch.ui.auth

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.munch.MunchApplication
import com.example.munch.databinding.ActivityAuthBinding
import com.example.munch.ui.main.MainActivity
import kotlinx.coroutines.launch

/** Launcher for sign-in and registration. It never performs SQL or password hashing. */
class AuthActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAuthBinding
    private val factory by lazy {
        AuthViewModel.Factory((application as MunchApplication).container)
    }
    val viewModel: AuthViewModel by viewModels { factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)
        // API 35+ targets draw edge-to-edge: keep the auth NavHost outside system bars.
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            insets
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is AuthEvent.SignedIn -> openMain(event.account.userId, event.account.username)
                    }
                }
            }
        }
        // Also restores after process death; shared ViewModel ignores simultaneous requests.
        viewModel.restoreSession()
    }

    private fun openMain(userId: Long, username: String) {
        val intent = Intent(this, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_USER_ID, userId)
            .putExtra(MainActivity.EXTRA_FIRST_NAME, username)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
    }
}
