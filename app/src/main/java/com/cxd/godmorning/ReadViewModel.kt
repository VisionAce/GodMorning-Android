package com.cxd.godmorning

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReadViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val readDataDao = database.readDataDao()

    private val dataManager = DataManager(application)
    private val settingsManager = SettingsManager(application)

    // 控制全螢幕畫面上是否要顯示三個點點動畫
    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // 🌟 升級修正：改用 StateFlow，讓 UI 也能監聽「後台是否正在同步網路」，
    // 既能當作防連點的鎖，又能用來阻斷 MessageView 的文字閃爍！
    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    // 對應 iOS 的 @Query：監控本地資料庫
    val allReads: StateFlow<List<ReadData_v2>> = readDataDao.getAllReadData()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        // 主動監聽本地資料庫發射的訊號
        viewModelScope.launch {
            readDataDao.getAllReadData().collect { reads ->
                // 只要本地有資料，就秒關 loading 動畫
                if (reads.isNotEmpty()) {
                    _isLoading.value = false
                }
            }
        }

        // 開機自動執行遠端同步
        refreshData()
    }

    /**
     * 檢查遠端更新並同步資料 (提供給 UI 的重新連線按鈕使用)
     */
    fun refreshData() {
        // 🌟 修正：防止重複連點。如果正在抓取網路資料，就不要重複執行
        if (_isSyncing.value) return

        // 🌟 標記：鎖上鎖頭，表示網路開始同步，並通知 UI
        _isSyncing.value = true

        viewModelScope.launch {
            // 如果畫面真的是空的，才啟動 Loading 動畫（避免使用者有資料時點擊刷新畫面閃爍）
            if (allReads.value.isEmpty()) {
                _isLoading.value = true
            }

            try {
                // 1. 從 SettingsManager 取得目前本地儲存的資料版本號
                val currentVersion = settingsManager.localVersionFlow.first()

                // 2. 呼叫 DataManager 開始執行 Firebase 同步邏輯
                dataManager.syncDataFromFirebase(currentVersion)

            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                // 🌟 不論網路同步是成功還是斷網失敗，結束後解開防點鎖，並關閉 UI Loading
                _isSyncing.value = false
                _isLoading.value = false
            }
        }
    }
}