package com.example.munch.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.munch.data.local.entity.BarcodeScanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BarcodeScanDao {
    @Insert
    suspend fun insert(scan: BarcodeScanEntity): Long

    @Query("SELECT * FROM barcode_scans WHERE userId = :userId ORDER BY scannedAt DESC LIMIT 25")
    fun observeRecentScans(userId: Long): Flow<List<BarcodeScanEntity>>

    @Query("DELETE FROM barcode_scans WHERE userId = :userId")
    suspend fun clearHistory(userId: Long)
}
