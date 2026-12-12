package com.example.munch.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.munch.R
import com.example.munch.databinding.FragmentRegisterBinding
import com.example.munch.domain.model.Goal
import com.example.munch.domain.model.RegistrationError
import com.example.munch.domain.model.RegistrationInput
import com.example.munch.domain.model.Sex
import com.example.munch.domain.measurement.WeightConverter
import kotlinx.coroutines.launch

class RegisterFragment : Fragment() {
    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = requireNotNull(_binding)
    private val viewModel get() = (requireActivity() as AuthActivity).viewModel

    override fun onCreateView(inflater: LayoutInflater, parent: ViewGroup?, state: Bundle?): View {
        _binding = FragmentRegisterBinding.inflate(inflater, parent, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val sexLabels = resources.getStringArray(R.array.sex_labels)
        val goalLabels = resources.getStringArray(R.array.goal_labels)
        binding.editSex.setAdapter(ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, sexLabels))
        binding.editGoal.setAdapter(ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, goalLabels))

        binding.buttonCreateAccount.setOnClickListener {
            viewModel.register(
                RegistrationInput(
                    username = binding.editUsername.text?.toString().orEmpty(),
                    password = binding.editPassword.text?.toString().orEmpty(),
                    age = binding.editAge.text?.toString()?.toIntOrNull(),
                    sex = Sex.entries.getOrNull(sexLabels.indexOf(binding.editSex.text.toString())),
                    // The form accepts pounds; the domain and Room continue to receive kilograms.
                    weightKg = binding.editWeight.text?.toString()?.toDoubleOrNull()
                        ?.let(WeightConverter::poundsToKilograms),
                    goal = Goal.entries.getOrNull(goalLabels.indexOf(binding.editGoal.text.toString())),
                    heightCm = binding.editHeight.text.toString().trim().takeIf { it.isNotEmpty() }
                        ?.let { it.replace(',', '.').toDoubleOrNull() ?: Double.NaN }
                )
            )
        }
        binding.buttonBackToLogin.setOnClickListener {
            viewModel.clearErrors()
            findNavController().navigateUp()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { ui ->
                    _binding?.let { current ->
                        current.buttonCreateAccount.isEnabled = !ui.busy
                        current.buttonBackToLogin.isEnabled = !ui.busy
                        current.progressRegister.visibility = if (ui.busy) View.VISIBLE else View.GONE
                        current.inputUsername.error = if (RegistrationError.USERNAME in ui.errors)
                            getString(R.string.error_username_format) else null
                        current.inputPassword.error = if (RegistrationError.PASSWORD in ui.errors)
                            getString(R.string.error_password_length) else null
                        current.inputAge.error = if (RegistrationError.AGE in ui.errors)
                            getString(R.string.error_age_range) else null
                        current.inputSex.error = if (RegistrationError.SEX in ui.errors)
                            getString(R.string.error_select_sex) else null
                        current.inputWeight.error = if (RegistrationError.WEIGHT in ui.errors)
                            getString(R.string.error_weight_range) else null
                        current.inputHeight.error = if (RegistrationError.HEIGHT in ui.errors)
                            getString(R.string.profile_height_error) else null
                        current.inputGoal.error = if (RegistrationError.GOAL in ui.errors)
                            getString(R.string.error_select_goal) else null
                        val error = when (ui.message) {
                            AuthMessage.USERNAME_TAKEN -> R.string.error_username_taken
                            AuthMessage.UNKNOWN_ERROR -> R.string.error_generic
                            AuthMessage.INVALID_CREDENTIALS -> R.string.error_invalid_credentials
                            null -> null
                        }
                        current.textRegistrationError.visibility = if (error == null) View.GONE else View.VISIBLE
                        if (error != null) current.textRegistrationError.setText(error)
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
