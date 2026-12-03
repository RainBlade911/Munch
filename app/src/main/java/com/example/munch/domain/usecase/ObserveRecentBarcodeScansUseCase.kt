package com.example.munch.domain.usecase

import com.example.munch.domain.model.BarcodeScan
import com.example.munch.domain.repository.BarcodeScanRepository
import kotlinx.coroutines.flow.Flow

class ObserveRecentBarcodeScansUseCase(private val repository: BarcodeScanRepository) {
    operator fun invoke(userId: Long): Flow<List<BarcodeScan>> {
        require(userId > 0L) { "A signed-in user is required to view barcode history." }
        return repository.observeRecentScans(userId)
    }
}
