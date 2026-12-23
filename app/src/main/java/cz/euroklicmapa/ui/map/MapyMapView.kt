package cz.euroklicmapa.ui.map

import android.content.Context
import android.graphics.drawable.Drawable
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.ExpirableBitmapDrawable
import org.osmdroid.tileprovider.MapTileProviderArray
import org.osmdroid.tileprovider.MapTileRequestState
import org.osmdroid.tileprovider.modules.INetworkAvailablityCheck
import org.osmdroid.tileprovider.modules.MapTileDownloader
import org.osmdroid.tileprovider.modules.MapTileModuleProviderBase
import org.osmdroid.tileprovider.modules.NetworkAvailabliltyCheck
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver
import org.osmdroid.views.MapView
import java.io.File

/**
 * The only way to create a map in this app. The Mapy.com terms (4.6.2) forbid storing or caching their
 * tiles, so this skips osmdroid's default provider, which writes every tile to an SQLite file: tiles go from the
 * network straight to memory and are gone with the map. Do not use `MapView(context)` directly.
 */
fun mapyMapView(context: Context): MapView {
    Configuration.getInstance().apply {
        load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        userAgentValue = context.packageName
        tileDownloadThreads = 8
    }
    val source = MapyCzTileSource()
    val provider = MapTileProviderArray(
        source,
        SimpleRegisterReceiver(context),
        arrayOf<MapTileModuleProviderBase>(MemoryTileDownloader(source, NetworkAvailabliltyCheck(context))),
    )
    return MapView(context, provider).apply {
        // Every screen calls onDetach() when it goes away. By default osmdroid also does it as soon as the view leaves
        // the window, and a pan callback that is still waiting then crashes on the destroyed map.
        setDestroyMode(false)
    }
}

/**
 * osmdroid's downloader throws the finished tile away and waits for the tile file to be read instead. Without
 * a file the map would stay empty and ask for the same tile forever, so this one hands the tile over directly.
 */
private class MemoryTileDownloader(source: ITileSource, network: INetworkAvailablityCheck) :
    MapTileDownloader(source, null, network) { // null = no tile writer

    override fun getTileLoader(): TileLoader = object : TileLoader() {
        override fun tileLoaded(state: MapTileRequestState, drawable: Drawable) {
            removeTileFromQueues(state.mapTile)
            ExpirableBitmapDrawable.setState(drawable, ExpirableBitmapDrawable.UP_TO_DATE)
            state.callback.mapTileRequestCompleted(state, drawable)
        }
    }
}

/** Deletes the tiles that versions up to 1.7.5 / 2.0.0-beta.2 kept on the phone. Call off the main thread. */
fun deleteStoredTiles(context: Context) {
    listOfNotNull(context.filesDir, context.cacheDir, context.getExternalFilesDir(null))
        .forEach { deleteStoredTilesIn(it) }
}

internal fun deleteStoredTilesIn(dir: File) {
    File(dir, "osmdroid").deleteRecursively()
}
