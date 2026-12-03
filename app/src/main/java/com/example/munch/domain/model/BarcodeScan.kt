package com.example.munch.domain.model

/** Domain representation of a barcode scanned and saved on this device. */
data class BarcodeScan(
    val id: Long,
    val barcode: String,
    val format: String,
    val scannedAt: Long
)
