package np.stream.kick

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class KickPlugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(KickProvider())
    }
}
