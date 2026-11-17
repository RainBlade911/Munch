package com.example.munch.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.munch.di.AppContainer
import com.example.munch.domain.model.Account
import com.example.munch.domain.model.AuthResult
import com.example.munch.domain.model.RegistrationError
import com.example.munch.domain.model.RegistrationInput
import com.example.munch.domain.usecase.GetSignedInAccountUseCase
import com.example.munch.domain.usecase.LoginUseCase
import com.example.munch.domain.usecase.RegisterUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** One immutable state for both auth fragments (TDD Sections 3 and 8). */
data class AuthUiState(
    val busy: Boolean = false,
    val errors: Set<RegistrationError> = emptySet(),
    val message: AuthMessage? = null
)

enum class AuthMessage { INVALID_CREDENTIALS, USERNAME_TAKEN, UNKNOWN_ERROR }
sealed interface AuthEvent {
    data class SignedIn(val account: Account) : AuthEvent
}

/** Domain-facing ViewModel: it knows nothing about Room, DataStore, or XML views. */
class AuthViewModel(
    private val loginUseCase: LoginUseCase,
    private val registerUseCase: RegisterUseCase,
    private val getSignedInAccount: GetSignedInAccountUseCase
) : ViewModel() {
    private val mutableState = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = mutableState.asStateFlow()

    private val eventChannel = Channel<AuthEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    /** The launcher checks DataStore rather than trusting a cached view or Intent. */
    fun restoreSession() = viewModelScope.launch {
        performRequest {
            getSignedInAccount()?.let { eventChannel.send(AuthEvent.SignedIn(it)) }
        }
    }

    fun login(username: String, password: String) = viewModelScope.launch {
        performRequest {
            consume(loginUseCase(username, password))
        }
    }

    fun register(input: RegistrationInput) = viewModelScope.launch {
        performRequest {
            consume(registerUseCase(input))
        }
    }

    fun clearErrors() {
        mutableState.value = mutableState.value.copy(errors = emptySet(), message = null)
    }

    private suspend fun consume(result: AuthResult) {
        when (result) {
            is AuthResult.Success -> eventChannel.send(AuthEvent.SignedIn(result.account))
            is AuthResult.InvalidInput -> mutableState.value = mutableState.value.copy(errors = result.errors)
            AuthResult.UsernameTaken -> mutableState.value = mutableState.value.copy(message = AuthMessage.USERNAME_TAKEN)
            AuthResult.InvalidCredentials -> mutableState.value = mutableState.value.copy(message = AuthMessage.INVALID_CREDENTIALS)
        }
    }

    private suspend fun performRequest(work: suspend () -> Unit) {
        if (mutableState.value.busy) return
        mutableState.value = AuthUiState(busy = true)
        try {
            work()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Never place exception messages, credentials or profile values in logs.
            mutableState.value = mutableState.value.copy(message = AuthMessage.UNKNOWN_ERROR)
        } finally {
            mutableState.value = mutableState.value.copy(busy = false)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(AuthViewModel::class.java))
            return AuthViewModel(
                container.loginUseCase,
                container.registerUseCase,
                container.getSignedInAccountUseCase
            ) as T
        }
    }
}
