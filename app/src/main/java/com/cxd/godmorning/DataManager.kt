package com.cxd.godmorning

import android.content.Context
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class DataManager(context: Context) {
    private val db = FirebaseFirestore.getInstance()
    private val readDataDao = AppDatabase.getDatabase(context).readDataDao()
    private val settingsManager = SettingsManager(context)
    private val dmtag = "DataManager"

    /**
     * 從 Firebase 同步資料
     */
    suspend fun syncDataFromFirebase(currentLocalVersion: Int) {
        try {
            // 🌟 這裡換成了 FirebaseKeys.STG_METADATA 與 FirebaseKeys.METADATA
            val metadataSnapshot = db.collection(FirebaseKeys.STG_METADATA)
                .document(FirebaseKeys.METADATA)
                .get()
                .await()

            val remoteVersionStr = metadataSnapshot.getString("version") ?: "0"
            val remoteVersion = remoteVersionStr.toInt()

            Log.d(dmtag, "Local version: $currentLocalVersion, Remote version: $remoteVersion")

            // 比對版本
            if (currentLocalVersion < remoteVersion) {
                // 迴圈抓取缺失的版本
                for (version in (currentLocalVersion + 1)..remoteVersion) {
                    Log.d(dmtag, "準備抓取 Version: $version")
                    // 🌟 這裡換成了 FirebaseKeys.STG_DATA
                    saveDataWithVersion(FirebaseKeys.STG_DATA, version.toString())
                }

                // 更新本地儲存的版本號
                settingsManager.saveLocalVersion(remoteVersion)
                Log.d(dmtag, "🎉 所有資料同步完成，目前本地版本升級為: $remoteVersion")
            } else {
                Log.d(dmtag, "資料已是最新，無需同步。")
            }

        } catch (e: Exception) {
            Log.e(dmtag, "同步過程發生錯誤", e)
        }
    }

    /**
     * 抓取單筆特定版本資料並寫入 Room
     */
    private suspend fun saveDataWithVersion(collection: String, documentId: String) {
        try {
            val document = db.collection(collection).document(documentId).get().await()
            if (document != null && document.exists()) {
                val words = document.toObject(Stgdata_v1::class.java)

                words?.let {
                    val stgData = ReadData_v2(
                        id = it.id,
                        created_day = it.created_day,
                        ended_day = it.ended_day,
                        section_name = it.section_name,
                        section_number = it.section_number,
                        started_day = it.started_day,
                        training_name = it.training_name,
                        training_topic = it.training_topic,
                        training_year = it.training_year,
                        type = it.type,
                        day_messages = it.day_messages,
                        outline = it.outline
                    )

                    // 寫入本地資料庫
                    readDataDao.insertReadData(stgData)
                    Log.d(dmtag, "✅ 成功存入: ${stgData.section_name}")
                }
            }
        } catch (e: Exception) {
            Log.e(dmtag, "抓取單筆資料失敗: $documentId", e)
        }
    }
}