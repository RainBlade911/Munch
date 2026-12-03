package com.example.munch.ui.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.munch.di.AppContainer
import com.example.munch.domain.usecase.ObserveRecentBarcodeScansUseCase
import com.example.munch.domain.usecase.RecordBarcodeScanUseCase
import com.example.munch.domain.model.BarcodeScan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BarcodeScannerUiState(
    val isSaving: Boolean = false,
    val lastScan: BarcodeScan? = null,
    val recentScans: List<BarcodeScan> = emptyList(),
    val errorMessage: String? = null
)

/** Coordinates barcode history persistence and exposes observable screen state. */
class BarcodeScannerViewModel(
    private val userId: Long,
    private val recordBarcodeScan: RecordBarcodeScanUseCase,
    private val observeRecentScans: ObserveRecentBarcodeScansUseCase
) : ViewModel() {
    private val mutableState = MutableStateFlow(BarcodeScannerUiState())
    val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            observeRecentScans(userId).collect { scans ->
                mutableState.update { it.copy(recentScans = scans) }
            }
        }
    }

    fun saveBarcode(barcode: String, format: String) = viewModelScope.launch {
        if (mutableState.value.isSaving) return@launch
        mutableState.update { it.copy(isSaving = true, errorMessage = null) }
        try {
            val saved = recordBarcodeScan(userId, barcode, format)
            mutableState.update { it.copy(isSaving = false, lastScan = saved) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            mutableState.update {
                it.copy(isSaving = false, errorMessage = "The barcode could not be saved. Please try again.")
            }
        }
    }

    fun prepareForNextScan() {
        mutableState.update { it.copy(lastScan = null, errorMessage = null, isSaving = false) }
    }

    class Factory(
        private val container: AppContainer,
        private val userId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(BarcodeScannerViewModel::class.java))
            return BarcodeScannerViewModel(
                userId,
                container.recordBarcodeScanUseCase,
                container.observeRecentBarcodeScansUseCase
            ) as T
        }
    }
}
