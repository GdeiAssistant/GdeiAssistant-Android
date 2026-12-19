package cn.gdeiassistant.di

import android.content.Context
import cn.gdeiassistant.data.SessionManager
import cn.gdeiassistant.scheduleimport.LocalModeRepository
import cn.gdeiassistant.scheduleimport.LocalTimetableStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ImportIo

@Module
@InstallIn(SingletonComponent::class)
object ScheduleImportModule {
    @Provides @ImportIo
    fun io(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    fun clock(): Clock = Clock.systemUTC()

    @Provides @Singleton
    fun localMode(
        @ApplicationContext context: Context,
        @ImportIo io: CoroutineDispatcher,
        session: SessionManager,
    ) = LocalModeRepository(
        LocalTimetableStore(context.noBackupFilesDir.resolve("local-timetable.json")),
        io, session::hasActiveSession,
    )
}
