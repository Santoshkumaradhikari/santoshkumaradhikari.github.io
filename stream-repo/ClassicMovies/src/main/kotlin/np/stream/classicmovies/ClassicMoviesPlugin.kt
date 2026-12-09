package np.stream.classicmovies

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class ClassicMoviesPlugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(ClassicMoviesProvider())
    }
}
