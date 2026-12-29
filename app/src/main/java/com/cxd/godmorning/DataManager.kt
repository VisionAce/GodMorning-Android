package com.cxd.godmorning

import android.content.Context
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

class DataManager(context: Context) {
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val readDataDao = AppDatabase.getDatabase(context).readDataDao()
    private val settings = SettingsManager(context)

    suspend fun syncDataFromFirebase() = syncLock.withLock {
        val metadata = db.collection(FirebaseKeys.STG_METADATA)
            .document(FirebaseKeys.METADATA).get(Source.SERVER).await()
        val remoteVersion = metadata.getString("version")?.toIntOrNull()
            ?.takeIf { it >= 0 } ?: error("Invalid reading catalog version")
        val localVersion = settings.syncedCatalogVersion.first()
        if (localVersion != null && localVersion >= remoteVersion) return@withLock

        val collection = db.collection(FirebaseKeys.STG_DATA)
        // The first sync after upgrading backfills week and message IDs. Historical IDs can
        // have gaps because the publisher has removed individual documents.
        val documents = if (localVersion == null) {
            collection.get(Source.SERVER).await().documents.filter {
                it.id.toIntOrNull()?.let { version -> version in 1..remoteVersion } == true
            }
        } else {
            ((localVersion + 1)..remoteVersion).map { version ->
                collection.document(version.toString()).get(Source.SERVER).await()
            }.filter { it.exists() }
        }
        check(remoteVersion == 0 || documents.any { it.id == remoteVersion.toString() }) {
            "Latest reading is missing"
        }

        readDataDao.upsertAll(documents.map { it.toReading() })
        settings.saveSyncedCatalogVersion(remoteVersion)
    }

    suspend fun resetCache() = syncLock.withLock {
        settings.clearSyncedCatalogVersion()
        readDataDao.deleteAllReadData()
    }

    private fun DocumentSnapshot.toReading(): ReadData_v2 {
        val read = checkNotNull(toObject(Stgdata_v1::class.java))
        return ReadData_v2(
            id = id,
            created_day = read.created_day,
            ended_day = read.ended_day,
            section_name = read.section_name,
            section_number = read.section_number,
            started_day = read.started_day,
            training_name = read.training_name,
            training_topic = read.training_topic,
            training_year = read.training_year,
            type = read.type,
            day_messages = read.day_messages,
            outline = read.outline,
            readingWeek = get("readingWeek") as? String,
            noteMessageID = getString("message_id")?.takeIf { it.isNotEmpty() }
        )
    }

    private companion object {
        val syncLock = Mutex()
    }
}
