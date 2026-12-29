package com.cxd.godmorning

import android.accounts.Account
import android.content.Context
import android.util.AtomicFile
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.Scopes
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.UUID
import java.util.concurrent.TimeUnit

internal fun driveAuthorization(email: String? = null, selectAccount: Boolean = false): AuthorizationRequest =
    AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(Scopes.DRIVE_APPFOLDER)))
        .setOptOutIncludingGrantedScopes(true)
        .apply {
            if (selectAccount) setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT)
            else if (!email.isNullOrBlank()) setAccount(Account(email, "com.google"))
        }.build()

internal object ReadingCloudSync {
    private const val NOW = "reading-drive-sync"
    private const val PERIODIC = "reading-drive-periodic-sync"
    private val ownerKey = stringPreferencesKey("readingDriveOwner")
    private val emailKey = stringPreferencesKey("readingDriveEmail")
    private val enabledKey = booleanPreferencesKey("readingDriveEnabled")
    private val lastSyncKey = longPreferencesKey("readingDriveLastSync")
    private val statusKey = stringPreferencesKey("readingDriveStatus")
    private val automaticRequests = Channel<Context>(Channel.CONFLATED)

    init {
        CoroutineScope(Dispatchers.Default).launch {
            for (context in automaticRequests) {
                try {
                    syncNow(context)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.w("ReadingCloudSync", "Automatic Drive sync failed", error)
                }
            }
        }
    }

    fun requestAutomaticSync(context: Context) {
        // Keep one pending pass if more changes arrive while a snapshot is being synced.
        automaticRequests.trySend(context.applicationContext)
    }

    data class Settings(
        val owner: String? = null,
        val email: String? = null,
        val enabled: Boolean = false,
        val lastSync: Long? = null,
        val status: String? = null
    )

    fun settings(context: Context) = context.dataStore.data.map {
        Settings(it[ownerKey], it[emailKey], it[enabledKey] == true, it[lastSyncKey],
            it[statusKey]?.takeUnless { status -> status == "正在同步…" })
    }

    suspend fun enable(context: Context, account: DriveAccount): Boolean {
        val uid = account.id
        val saved = context.dataStore.edit {
            if (it[ownerKey] == null || it[ownerKey] == uid) {
                it[ownerKey] = uid
                account.email?.let { email -> it[emailKey] = email }
                it[enabledKey] = true
                it.remove(statusKey)
            }
        }
        if (saved[ownerKey] != uid) return false
        WorkManager.getInstance(context).apply {
            cancelUniqueWork("reading-cloud-sync")
            cancelUniqueWork("reading-cloud-periodic-sync")
        }
        return true
    }

    suspend fun disable(context: Context) {
        context.dataStore.edit {
            it[enabledKey] = false
            it.remove(statusKey)
        }
        WorkManager.getInstance(context).apply {
            cancelUniqueWork(NOW)
            cancelUniqueWork(PERIODIC)
        }
    }

    private suspend fun scheduleRetry(context: Context) {
        val settings = settings(context).first()
        if (!settings.enabled || settings.owner == null) return
        WorkManager.getInstance(context).apply {
            schedulePeriodic(this)
            enqueueUniqueWork(
                NOW, ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<ReadingCloudWorker>().setConstraints(networkConstraints).build()
            )
        }
    }

    suspend fun syncNow(context: Context, authorizedToken: String? = null) {
        var retry = true
        try {
            retry = ReadingDriveSync.run(context, authorizedToken) == DriveSyncOutcome.RETRY
        } finally {
            withContext(NonCancellable) {
                if (retry) scheduleRetry(context)
                else if (settings(context).first().enabled) schedulePeriodic(WorkManager.getInstance(context))
            }
        }
    }

    private val networkConstraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    private fun schedulePeriodic(workManager: WorkManager) {
        workManager.enqueueUniquePeriodicWork(
            PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReadingCloudWorker>(30, TimeUnit.MINUTES)
                .setInitialDelay(30, TimeUnit.MINUTES).setConstraints(networkConstraints).build()
        )
    }

    suspend fun report(context: Context, uid: String, status: String, success: Boolean = false) {
        context.dataStore.edit {
            if (it[enabledKey] == true && it[ownerKey] == uid) {
                it[statusKey] = status
                if (success) it[lastSyncKey] = System.currentTimeMillis()
            }
        }
    }

    suspend fun isActive(context: Context, uid: String): Boolean {
        val state = settings(context).first()
        return state.enabled && state.owner == uid
    }
}

class ReadingCloudWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = when (ReadingDriveSync.run(applicationContext)) {
        DriveSyncOutcome.SUCCESS -> Result.success()
        DriveSyncOutcome.RETRY -> Result.retry()
        DriveSyncOutcome.FAILURE -> Result.failure()
    }
}

internal enum class DriveSyncOutcome { SUCCESS, RETRY, FAILURE }

internal object ReadingDriveSync {
    private val syncLock = Mutex()
    private val phase = MutableStateFlow<String?>(null)
    val runningPhase = phase.asStateFlow()

    suspend fun run(context: Context, authorizedToken: String? = null): DriveSyncOutcome = syncLock.withLock {
        val settings = ReadingCloudSync.settings(context).first()
        val owner = settings.owner ?: return@withLock DriveSyncOutcome.SUCCESS
        if (!settings.enabled) return@withLock DriveSyncOutcome.SUCCESS

        try {
            val token = authorizedToken ?: run {
                phase.value = "正在取得 Google Drive 授權…"
                val authorization = withTimeoutOrNull(30_000) {
                    Identity.getAuthorizationClient(context).authorize(driveAuthorization(settings.email)).await()
                }
                if (authorization == null) {
                    ReadingCloudSync.report(context, owner, "Google Drive 授權逾時，稍後會重試。")
                    return@withLock DriveSyncOutcome.RETRY
                }
                val accessToken = authorization.accessToken
                if (authorization.hasResolution() || accessToken.isNullOrBlank()) {
                    ReadingCloudSync.report(context, owner, "請重新授權 Google Drive。")
                    return@withLock DriveSyncOutcome.FAILURE
                }
                accessToken
            }
            phase.value = "正在讀取並合併 Google Drive 備份…"
            val client = ReadingDriveClient(token)
            val database = AppDatabase.getDatabase(context)
            val local = database.readSyncRecords()

            val merged = withContext(Dispatchers.IO) {
                // Check the identity returned by Drive before reading or writing any snapshots.
                if (client.account().id != owner) return@withContext null
                val deviceFile = "${ReadingDriveClient.NAME_PREFIX}${deviceId(context)}.json"
                synchronizeDrive(client, deviceFile, local) {
                    ensureActive()
                    ReadingCloudSync.isActive(context, owner)
                }
            }
            if (!ReadingCloudSync.isActive(context, owner)) return@withLock DriveSyncOutcome.SUCCESS
            if (merged == null) {
                ReadingCloudSync.report(context, owner, "請授權原本連結的 Google 帳號。")
                return@withLock DriveSyncOutcome.FAILURE
            }
            if (ReadingCloudSync.isActive(context, owner)) {
                database.mergeSyncRecords(merged.values.filter { record -> record != local[record.key] })
                val status = if (settings.lastSync == null && local.isEmpty()) {
                    val notes = merged.values.count { it is ReadingSyncRecord.Note }
                    val highlights = merged.values.count { it is ReadingSyncRecord.Highlight }
                    if (notes == 0 && highlights == 0) "已同步，雲端沒有可還原的筆記或畫重點。"
                    else "已同步，已還原 ${notes} 則筆記與 ${highlights} 筆畫重點。"
                } else {
                    "已同步"
                }
                ReadingCloudSync.report(context, owner, status, success = true)
            }
            DriveSyncOutcome.SUCCESS
        } catch (error: CancellationException) {
            throw error
        } catch (error: DriveRequestException) {
            val retry = error.status == 429 || error.status >= 500 ||
                error.reason in setOf("rateLimitExceeded", "userRateLimitExceeded")
            val status = when {
                retry -> "暫時無法同步，稍後會重試。"
                error.status == 401 -> "請重新授權 Google Drive。"
                error.reason == "storageQuotaExceeded" -> "Google Drive 空間不足，已保留本機資料。"
                else -> "Google Drive 拒絕同步，請確認授權與 Drive API 設定。"
            }
            ReadingCloudSync.report(context, owner, status)
            if (retry) DriveSyncOutcome.RETRY else DriveSyncOutcome.FAILURE
        } catch (error: ApiException) {
            val retry = error.statusCode == CommonStatusCodes.NETWORK_ERROR
            ReadingCloudSync.report(context, owner,
                if (retry) "連線中斷，稍後會重試。" else "無法取得 Google 授權，請確認帳號和 App 設定。")
            if (retry) DriveSyncOutcome.RETRY else DriveSyncOutcome.FAILURE
        } catch (_: SocketTimeoutException) {
            ReadingCloudSync.report(context, owner, "Google Drive 連線逾時，稍後會重試。")
            DriveSyncOutcome.RETRY
        } catch (error: IOException) {
            ReadingCloudSync.report(context, owner, "暫時無法連線至 Google Drive，稍後會重試。")
            DriveSyncOutcome.RETRY
        } catch (error: Exception) {
            Log.w("ReadingCloudWorker", "Annotation sync failed", error)
            ReadingCloudSync.report(context, owner, "無法同步，已保留本機資料。")
            DriveSyncOutcome.FAILURE
        } finally {
            phase.value = null
        }
    }

    private fun deviceId(context: Context): String {
        val file = AtomicFile(File(context.noBackupFilesDir, "reading-drive-device-id"))
        if (file.baseFile.exists()) return UUID.fromString(file.readFully().decodeToString()).toString()
        val id = UUID.randomUUID().toString()
        val stream = file.startWrite()
        try {
            stream.write(id.toByteArray())
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
        return id
    }
}

internal suspend fun synchronizeDrive(
    client: ReadingDriveClient,
    deviceFile: String,
    local: Map<String, ReadingSyncRecord>,
    isActive: suspend () -> Boolean
): Map<String, ReadingSyncRecord>? {
    val files = client.snapshots()
    val cloud = mutableMapOf<String, ReadingSyncRecord>()
    val superseded = mutableListOf<DriveSnapshotFile>()
    for (file in files) {
        if (!isActive()) return null
        try {
            cloud.mergeDriveRecords(client.download(file.id))
            if (file.name == deviceFile) superseded.add(file)
        } catch (error: DriveRequestException) {
            // The originating device can replace a snapshot between listing and downloading.
            // Retry the complete list before publishing or applying a potentially incomplete merge.
            if (error.status == 404) throw IOException("Drive snapshot was replaced", error)
            throw error
        }
    }
    val merged = cloud.toMutableMap().apply { mergeDriveRecords(local.values) }
    if (!isActive()) return null
    if (merged != cloud) {
        client.upload(deviceFile, ReadingDriveSnapshot.encode(merged.values))
        // Publish a complete immutable snapshot before removing this device's older files.
        for (file in superseded) {
            if (!isActive()) break
            runCatching { client.delete(file.id) }.onFailure {
                Log.w("ReadingCloudWorker", "Unable to remove an older Drive snapshot")
            }
        }
    }
    return merged
}
