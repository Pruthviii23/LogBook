package app.logbook

import android.app.Application
import app.logbook.core.LogbookDb
import app.logbook.core.Seed
import app.logbook.feature.steps.StepsRepo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** App-wide singletons. Small enough that a DI framework would be more code than it saves. */
object Graph {
    lateinit var db: LogbookDb; private set
    lateinit var steps: StepsRepo; private set
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun init(app: Application) {
        db = LogbookDb.open(app)
        steps = StepsRepo(app, db)
    }
}

class LogbookApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        Graph.scope.launch { Seed.runOnce(this@LogbookApp, Graph.db) }
    }
}
