package cn.gdeiassistant.di

import android.content.Context
import cn.gdeiassistant.scheduleimport.ImportCatalogLoader
import cn.gdeiassistant.scheduleimport.warehouseSnapshot
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object ReleaseImportModule {
    @Provides
    fun loader(@ApplicationContext context: Context) = ImportCatalogLoader { warehouseSnapshot(context) }
}
