package com.example.munch.domain.repository

import com.example.munch.domain.model.BarcodeScan
import kotlinx.coroutines.flow.Flow

interface BarcodeScanRepository {
    suspend fun recordBarcode(userId: Long, barcode: String, format: String): BarcodeScan
    fun observeRecentScans(userId: Long): Flow<List<BarcodeScan>>
}
