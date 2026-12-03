package com.example.munch.domain.usecase

import com.example.munch.domain.model.BarcodeScan
import com.example.munch.domain.repository.BarcodeScanRepository

class RecordBarcodeScanUseCase(private val repository: BarcodeScanRepository) {
    suspend operator fun invoke(userId: Long, barcode: String, format: String): BarcodeScan {
        require(userId > 0L) { "A signed-in user is required to save a barcode." }
        val normalizedBarcode = barcode.trim()
        require(normalizedBarcode.isNotEmpty()) { "The barcode is empty." }
        require(normalizedBarcode.length <= 128) { "The barcode is too long." }
        require(format.isNotBlank()) { "The barcode format is missing." }
        return repository.recordBarcode(userId, normalizedBarcode, format)
    }
}
