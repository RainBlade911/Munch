package com.example.munch.data.repository

import com.example.munch.data.local.dao.BarcodeScanDao
import com.example.munch.data.local.entity.BarcodeScanEntity
import com.example.munch.domain.model.BarcodeScan
import com.example.munch.domain.repository.BarcodeScanRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomBarcodeScanRepository(private val dao: BarcodeScanDao) : BarcodeScanRepository {
    override suspend fun recordBarcode(
        userId: Long,
        barcode: String,
        format: String
    ): BarcodeScan = withContext(Dispatchers.IO) {
        val timestamp = System.currentTimeMillis()
        val id = dao.insert(
            BarcodeScanEntity(
                userId = userId,
                barcode = barcode,
                format = format,
                scannedAt = timestamp
            )
        )
        BarcodeScan(id = id, barcode = barcode, format = format, scannedAt = timestamp)
    }

    override fun observeRecentScans(userId: Long): Flow<List<BarcodeScan>> =
        dao.observeRecentScans(userId).map { scans ->
            scans.map { BarcodeScan(it.id, it.barcode, it.format, it.scannedAt) }
        }
}
