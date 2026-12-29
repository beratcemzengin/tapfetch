package app.tapfetch

import android.app.Application
import app.tapfetch.data.DefaultMediaResolverRepository
import app.tapfetch.data.DownloadHistory
import app.tapfetch.data.HttpLinkProbe
import app.tapfetch.data.HttpResolverApi
import app.tapfetch.data.MediaDownloader
import app.tapfetch.data.MediaResolverRepository
import app.tapfetch.data.ResolverApi
import app.tapfetch.data.SettingsStore

/** Uygulama genelindeki bağımlılıkların tek kurulum noktası. */
class App : Application() {
    val settings by lazy { SettingsStore(this) }
    val api: ResolverApi by lazy { HttpResolverApi() }
    val resolver: MediaResolverRepository by lazy {
        DefaultMediaResolverRepository(settings, api, HttpLinkProbe())
    }
    val downloader by lazy { MediaDownloader(this) }
    val history by lazy { DownloadHistory(this) }
}
