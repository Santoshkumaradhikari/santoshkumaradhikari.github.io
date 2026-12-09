package np.stream.nepaliradio

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class NepaliRadioPlugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(NepaliRadioProvider())
    }
}
