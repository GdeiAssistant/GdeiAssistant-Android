package cn.gdeiassistant.di

import android.content.Context
import cn.gdeiassistant.scheduleimport.CatalogSnapshot
import cn.gdeiassistant.scheduleimport.DebugImportSource
import cn.gdeiassistant.scheduleimport.ImportCatalogLoader
import cn.gdeiassistant.scheduleimport.SourceImportCatalog
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object DebugImportModule {
    @Provides
    fun loader(@ApplicationContext context: Context) = ImportCatalogLoader {
        CatalogSnapshot(SourceImportCatalog(DebugImportSource(context.assets)), "0".repeat(40))
    }
}
