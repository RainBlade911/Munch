package com.example.munch.di

import android.content.Context
import androidx.room.Room
import com.example.munch.data.local.MunchDatabase
import com.example.munch.data.repository.FoodDiaryRepository
import com.example.munch.data.repository.RoomAuthRepository
import com.example.munch.data.repository.RoomBarcodeScanRepository
import com.example.munch.data.repository.DataStoreSessionRepository
import com.example.munch.data.security.Pbkdf2PasswordHasher
import com.example.munch.domain.repository.AuthRepository
import com.example.munch.domain.repository.BarcodeScanRepository
import com.example.munch.domain.repository.SessionRepository
import com.example.munch.domain.usecase.GetSignedInAccountUseCase
import com.example.munch.domain.usecase.LoginUseCase
import com.example.munch.domain.usecase.LogoutUseCase
import com.example.munch.domain.usecase.ObserveRecentBarcodeScansUseCase
import com.example.munch.domain.usecase.RecordBarcodeScanUseCase
import com.example.munch.domain.usecase.RegisterUseCase

/**
 * Manual dependency injection, isolated to a single root so Hilt can replace it later.
 * UI and use cases depend on interfaces, never Room or DataStore implementations.
 */
class AppContainer(context: Context) {
    private val database: MunchDatabase = Room.databaseBuilder(
        context,
        MunchDatabase::class.java,
        "munch.db"
    ).addMigrations(MunchDatabase.MIGRATION_1_2).build()

    val foodDiaryRepository = FoodDiaryRepository(context, database)
    val updateNutritionProfile = database.accountDao()::updateNutritionProfile

    val authRepository: AuthRepository = RoomAuthRepository(
        database.accountDao(), Pbkdf2PasswordHasher()
    )
    val sessionRepository: SessionRepository = DataStoreSessionRepository(context)
    val barcodeScanRepository: BarcodeScanRepository =
        RoomBarcodeScanRepository(database.barcodeScanDao())

    val loginUseCase = LoginUseCase(authRepository, sessionRepository)
    val registerUseCase = RegisterUseCase(authRepository, sessionRepository)
    val getSignedInAccountUseCase = GetSignedInAccountUseCase(authRepository, sessionRepository)
    val logoutUseCase = LogoutUseCase(sessionRepository)
    val recordBarcodeScanUseCase = RecordBarcodeScanUseCase(barcodeScanRepository)
    val observeRecentBarcodeScansUseCase =
        ObserveRecentBarcodeScansUseCase(barcodeScanRepository)
}
