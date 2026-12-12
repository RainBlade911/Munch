package com.example.munch.ui.main

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.munch.MunchApplication
import com.example.munch.R
import com.example.munch.databinding.ActivityMainBinding
import com.example.munch.domain.model.Account
import com.example.munch.domain.model.ActivityLevel
import com.example.munch.domain.model.CalorieEstimate
import com.example.munch.domain.model.Goal
import com.example.munch.domain.model.Sex
import com.example.munch.domain.measurement.WeightConverter
import com.example.munch.ui.auth.AuthActivity
import com.example.munch.ui.nutrition.FoodDiaryActivity
import com.example.munch.ui.scanner.BarcodeScannerActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as MunchApplication).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val contentPadding = (24 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(
                contentPadding + bars.left, contentPadding + bars.top,
                contentPadding + bars.right, contentPadding + bars.bottom
            )
            insets
        }
        binding.buttonLogout.setOnClickListener { viewModel.logout() }
        binding.buttonFoodDiary.setOnClickListener {
            startActivity(Intent(this, FoodDiaryActivity::class.java))
        }
        binding.buttonScanBarcode.setOnClickListener {
            startActivity(
                Intent(this, BarcodeScannerActivity::class.java)
                    .putExtra(EXTRA_USER_ID, intent.getLongExtra(EXTRA_USER_ID, -1L))
            )
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.state.collect { state ->
                        binding.progressMain.visibility = if (state is MainUiState.Loading) View.VISIBLE else View.GONE
                        binding.cardProfile.visibility = if (state is MainUiState.Content) View.VISIBLE else View.GONE
                        if (state is MainUiState.Content) render(state)
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            MainEvent.RETURN_TO_AUTH -> openAuth()
                            MainEvent.PROFILE_SAVE_FAILED -> Toast.makeText(
                                this@MainActivity, R.string.profile_save_error, Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }
        }
        // Run even after process recreation; stored user ID is always revalidated.
        viewModel.load(intent.getLongExtra(EXTRA_USER_ID, -1))
    }

    private fun render(state: MainUiState.Content) {
        val account = state.account
        val transferredName = intent.getStringExtra(EXTRA_FIRST_NAME)
        val greetingName = transferredName?.takeIf { it == account.username } ?: account.username
        binding.textGreeting.text = getString(R.string.welcome_user, greetingName)
        binding.textUsernameValue.text = getString(R.string.profile_username, account.username)
        binding.textAgeValue.text = getString(R.string.profile_age, account.age)
        val sexLabel = getString(when (account.sex) {
            Sex.MALE -> R.string.sex_male
            Sex.FEMALE -> R.string.sex_female
            Sex.OTHER -> R.string.sex_other
            Sex.PREFER_NOT_TO_SAY -> R.string.sex_skip
        })
        binding.textSexValue.text = getString(R.string.profile_sex, sexLabel)
        // Convert persisted metric weight only for display; never round the stored value.
        binding.textWeightValue.text = getString(
            R.string.profile_weight, WeightConverter.kilogramsToPounds(account.weightKg)
        )
        val goalLabel = getString(when (account.goal) {
            Goal.STAY_HEALTHY -> R.string.goal_stay_healthy
            Goal.GAIN_MUSCLE -> R.string.goal_gain_muscle
            Goal.LOSE_WEIGHT -> R.string.goal_lose_weight
        })
        binding.textGoalValue.text = getString(R.string.profile_goal, goalLabel)
        binding.textHeightValue.text = account.heightCm?.let {
            getString(R.string.profile_height_value, it)
        } ?: getString(R.string.profile_height_missing)
        val estimate = CalorieEstimate.forAccount(account)
        binding.textEstimatedIntake.text = when {
            estimate == null -> getString(R.string.profile_estimate_unavailable)
            account.heightCm == null -> getString(
                R.string.profile_estimate_assumed, estimate, CalorieEstimate.ASSUMED_HEIGHT_CM
            )
            else -> getString(R.string.profile_estimate_value, estimate)
        }
        binding.buttonEditNutritionProfile.setOnClickListener { editNutritionProfile(account) }
    }

    private fun editNutritionProfile(account: Account) {
        val height = EditText(this).apply {
            setHint(R.string.profile_height_input)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(account.heightCm?.toBigDecimal()?.stripTrailingZeros()?.toPlainString())
        }
        val activity = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                resources.getStringArray(R.array.profile_activity_levels)
            )
            contentDescription = getString(R.string.profile_activity_label)
            setSelection(account.activityLevel.ordinal)
        }
        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padding = (24 * resources.displayMetrics.density).toInt()
            setPadding(padding, 0, padding, 0)
            addView(height)
            addView(activity)
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.profile_edit_nutrition)
            .setView(fields)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.nutrition_save, null)
            .show()
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val raw = height.text.toString().trim()
            val cm = raw.replace(',', '.').toDoubleOrNull()
            if (raw.isNotEmpty() && (cm == null || cm !in 100.0..250.0)) {
                height.error = getString(R.string.profile_height_error)
            } else {
                viewModel.saveNutritionProfile(cm, ActivityLevel.entries[activity.selectedItemPosition])
                dialog.dismiss()
            }
        }
    }

    private fun openAuth() {
        startActivity(Intent(this, AuthActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    }

    companion object {
        const val EXTRA_USER_ID = "com.example.munch.EXTRA_USER_ID"
        // Username serves as the greeting name until a separate display name is collected.
        const val EXTRA_FIRST_NAME = "com.example.munch.EXTRA_FIRST_NAME"
    }
}
