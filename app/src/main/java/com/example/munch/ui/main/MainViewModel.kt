package com.example.munch.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.munch.di.AppContainer
import com.example.munch.domain.model.Account
import com.example.munch.domain.usecase.GetSignedInAccountUseCase
import com.example.munch.domain.usecase.LogoutUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Placeholder home screen state; food tracking intentionally is not implemented. */
sealed interface MainUiState {
    data object Loading : MainUiState
    data class Content(val account: Account) : MainUiState
    data object Failed : MainUiState
}

enum class MainEvent { RETURN_TO_AUTH }

class MainViewModel(
    private val signedInAccount: GetSignedInAccountUseCase,
    private val logoutUseCase: LogoutUseCase
) : ViewModel() {
    private val mutableState = MutableStateFlow<MainUiState>(MainUiState.Loading)
    val state = mutableState.asStateFlow()
    private val eventChannel = Channel<MainEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    /** MainActivity must verify both DataStore and Intent user ID before displaying data. */
    fun load(requestedUserId: Long) = viewModelScope.launch {
        try {
            val account = signedInAccount()
            if (account == null || account.userId != requestedUserId) {
                mutableState.value = MainUiState.Failed
                eventChannel.send(MainEvent.RETURN_TO_AUTH)
            } else mutableState.value = MainUiState.Content(account)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            mutableState.value = MainUiState.Failed
            eventChannel.send(MainEvent.RETURN_TO_AUTH)
        }
    }

    fun logout() = viewModelScope.launch {
        try {
            logoutUseCase()
            eventChannel.send(MainEvent.RETURN_TO_AUTH)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            mutableState.value = MainUiState.Failed
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(MainViewModel::class.java))
            return MainViewModel(
                container.getSignedInAccountUseCase,
                container.logoutUseCase
            ) as T
        }
    }
}
