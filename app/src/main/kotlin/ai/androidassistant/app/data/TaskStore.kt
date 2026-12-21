package ai.androidassistant.app.data

import android.content.Context

/** Durable Room-backed storage for queued, active, and completed assistant tasks. */
class TaskStore(context: Context) {
    private val dao = AppDatabase.get(context).tasks()

    suspend fun load(): List<TaskEntity> = dao.all()

    suspend fun upsert(task: TaskEntity) {
        dao.upsert(task)
    }

    suspend fun clearFinished() {
        dao.clearFinished()
    }

    suspend fun clearAll() {
        dao.clearAll()
    }
}
