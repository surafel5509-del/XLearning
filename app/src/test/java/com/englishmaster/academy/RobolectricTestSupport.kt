package com.englishmaster.academy

import android.content.Context
import androidx.room.Room
import com.englishmaster.academy.core.common.ClockProvider
import com.englishmaster.academy.core.common.DispatcherProvider
import com.englishmaster.academy.core.common.FixedClockProvider
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.di.AppContainer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.ZoneId

object RobolectricTestSupport {
    object TestDispatchers : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
        override val unconfined: CoroutineDispatcher = Dispatchers.Unconfined
    }

    // 2026-12-06T09:00:00Z
    const val BASE_MILLIS = 1_795_007_400_000L

    fun inMemoryDb(context: Context): AcademyDatabase =
        Room.inMemoryDatabaseBuilder(context, AcademyDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    fun container(
        context: Context,
        db: AcademyDatabase = inMemoryDb(context),
        clock: ClockProvider = FixedClockProvider(BASE_MILLIS, ZoneId.of("UTC"))
    ): AppContainer = AppContainer(
        appContext = context,
        clock = clock,
        dispatchers = TestDispatchers,
        database = db
    )
}
