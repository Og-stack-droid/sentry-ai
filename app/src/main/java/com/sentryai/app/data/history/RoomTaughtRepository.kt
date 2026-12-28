package com.sentryai.app.data.history

import com.sentryai.app.data.db.TaughtDao
import com.sentryai.app.data.db.TaughtEntity
import com.sentryai.app.domain.teach.TaughtRepository
import com.sentryai.app.domain.teach.TaughtSample
import java.nio.ByteBuffer
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomTaughtRepository @Inject constructor(private val dao: TaughtDao) : TaughtRepository {
    override val samples: Flow<List<TaughtSample>> = dao.all().map { rows ->
        rows.map { row ->
            val floats = ByteBuffer.wrap(row.vector).asFloatBuffer()
            TaughtSample(row.name, FloatArray(floats.remaining()).also { floats.get(it) })
        }
    }

    override suspend fun add(name: String, vector: FloatArray) {
        val bytes = ByteBuffer.allocate(vector.size * Float.SIZE_BYTES)
        bytes.asFloatBuffer().put(vector)
        dao.insert(TaughtEntity(name = name, vector = bytes.array()))
    }

    override suspend fun forget(name: String) = dao.delete(name)

    override suspend fun rename(name: String, newName: String) = dao.rename(name, newName)
}
