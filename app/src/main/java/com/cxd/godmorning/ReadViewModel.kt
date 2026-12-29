package com.cxd.godmorning

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReadViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val annotations = database.readingAnnotationDao()
    val notes = annotations.observeNotes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val highlights = annotations.observeHighlights().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _annotationError = MutableStateFlow(false)
    val annotationError = _annotationError.asStateFlow()

    fun clearAnnotationError() { _annotationError.value = false }
    fun saveNote(note: ReadingNote) = changeAnnotation {
        val current = annotations.note(note.id)
        // An edit opened before a synchronized deletion must not recreate the deleted note.
        if (current == null && annotations.deletion(noteKey(note.id)) != null) return@changeAnnotation
        val edited = current?.let { note.copy(modifiedAt = nextAnnotationTimestamp(it.modifiedAt)) } ?: note
        annotations.saveNote(edited)
    }

    fun deleteNote(id: String) = changeAnnotation {
        val note = annotations.note(id) ?: return@changeAnnotation
        annotations.saveDeletion(ReadingDeletion(noteKey(id), nextAnnotationTimestamp(note.modifiedAt)))
        annotations.deleteNote(id)
    }

    fun saveHighlight(mark: ReadingHighlight) = changeAnnotation { annotations.saveHighlight(mark) }

    fun deleteHighlights(ids: List<String>) = changeAnnotation {
        for (highlight in annotations.highlights(ids)) {
            annotations.saveDeletion(ReadingDeletion(highlightKey(highlight.id), nextAnnotationTimestamp(highlight.modifiedAt)))
        }
        annotations.deleteHighlights(ids)
    }

    private fun changeAnnotation(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                database.withTransaction { action() }
                ReadingCloudSync.requestAutomaticSync(getApplication())
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("ReadViewModel", "Annotation change failed", error)
                _annotationError.value = true
            }
        }
    }

    private val dataManager = DataManager(application)

    val allReads = database.readDataDao().getAllReadData()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing = _isSyncing.asStateFlow()
    private val _syncFailed = MutableStateFlow(false)
    val syncFailed = _syncFailed.asStateFlow()

    init {
        refreshData()
    }

    fun refreshData() {
        if (!_isSyncing.compareAndSet(expect = false, update = true)) return
        _syncFailed.value = false
        viewModelScope.launch {
            try {
                dataManager.syncDataFromFirebase()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("ReadViewModel", "Reading sync failed", error)
                _syncFailed.value = true
            } finally {
                _isSyncing.value = false
            }
        }
    }
}
