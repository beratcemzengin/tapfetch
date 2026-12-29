package app.tapfetch

import android.app.job.JobParameters
import android.app.job.JobService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Sayfa indirmeleri sürerken uygulama sürecini ayakta tutar; işi kendisi yapmaz. */
class KeepAliveJob : JobService() {
    private val scope = CoroutineScope(Dispatchers.Main)

    override fun onStartJob(params: JobParameters): Boolean {
        scope.launch {
            (application as App).pages.tasks.first { tasks -> tasks.none { it.isActive } }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = false

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
