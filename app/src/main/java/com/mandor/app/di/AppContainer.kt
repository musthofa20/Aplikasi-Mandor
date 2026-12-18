package com.mandor.app.di

import android.content.Context
import com.mandor.app.data.local.MandorDatabase
import com.mandor.app.data.preferences.UserPreferencesRepository
import com.mandor.app.data.repository.DashboardRepository

interface AppContainer {
    val database: MandorDatabase
    val userPreferencesRepository: UserPreferencesRepository
    val dashboardRepository: DashboardRepository
}

class DefaultAppContainer(
    private val context: Context,
) : AppContainer {
    override val database: MandorDatabase by lazy {
        MandorDatabase.create(context)
    }

    override val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(context)
    }

    override val dashboardRepository: DashboardRepository by lazy {
        DashboardRepository(
            employeeDao = database.employeeDao(),
            attendanceDao = database.attendanceDao(),
            fuelTransactionDao = database.fuelTransactionDao(),
        )
    }
}
