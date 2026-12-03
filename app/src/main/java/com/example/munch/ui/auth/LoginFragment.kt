package com.example.munch.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.munch.R
import com.example.munch.databinding.FragmentLoginBinding
import kotlinx.coroutines.launch

/** Renders login state and forwards user actions to AuthViewModel. */
class LoginFragment : Fragment() {
    private var _binding: FragmentLoginBinding? = null
    private val binding get() = requireNotNull(_binding)
    private val viewModel get() = (requireActivity() as AuthActivity).viewModel

    override fun onCreateView(inflater: LayoutInflater, parent: ViewGroup?, state: Bundle?): View {
        _binding = FragmentLoginBinding.inflate(inflater, parent, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.buttonLogin.setOnClickListener {
            binding.inputUsername.error = null
            binding.inputPassword.error = null
            viewModel.login(
                binding.editUsername.text?.toString().orEmpty(),
                binding.editPassword.text?.toString().orEmpty()
            )
        }
        binding.buttonOpenRegister.setOnClickListener {
            viewModel.clearErrors()
            findNavController().navigate(R.id.action_login_to_register)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { ui ->
                    _binding?.let { current ->
                        current.buttonLogin.isEnabled = !ui.busy
                        current.buttonOpenRegister.isEnabled = !ui.busy
                        current.progressLogin.visibility = if (ui.busy) View.VISIBLE else View.GONE
                        val error = when (ui.message) {
                            AuthMessage.INVALID_CREDENTIALS -> R.string.error_invalid_credentials
                            AuthMessage.UNKNOWN_ERROR -> R.string.error_generic
                            AuthMessage.USERNAME_TAKEN -> R.string.error_username_taken
                            null -> null
                        }
                        current.textLoginError.visibility = if (error == null) View.GONE else View.VISIBLE
                        if (error != null) current.textLoginError.setText(error)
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
