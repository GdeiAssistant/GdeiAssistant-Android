package cn.gdeiassistant.scheduleimport

import android.content.res.AssetManager
import java.io.InputStream

class DebugImportSource(private val assets: AssetManager) : ImportCatalogSource {
    override val offline = true
    override fun open(path: String): InputStream = assets.open("schedule-import/$path")
}
