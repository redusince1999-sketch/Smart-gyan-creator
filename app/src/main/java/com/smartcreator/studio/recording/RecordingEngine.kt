package com.smartcreator.studio.recording

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class RecordingPhase {
    IDLE,
    COUNTDOWN,
    RECORDING,
    PAUSED
}

data class RecordingSessionState(
    val phase: RecordingPhase = RecordingPhase.IDLE,
    val countdownValue: Int = 0,
    val elapsedMillis: Long = 0L,
    val outputFilePath: String? = null
)

class RecordingEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(RecordingSessionState())
    val state: StateFlow<RecordingSessionState> = _state.asStateFlow()

    private var timerJob: Job? = null

    fun startRecordingWithCountdown(countdownSeconds: Int, onReadyToLaunch: (File) -> Unit) {
        if (_state.value.phase != RecordingPhase.IDLE) return
        timerJob?.cancel()

        val outFile = createOutputFile()
        _state.value = RecordingSessionState(
            phase = RecordingPhase.COUNTDOWN,
            countdownValue = countdownSeconds.coerceAtLeast(0),
            elapsedMillis = 0L,
            outputFilePath = outFile.absolutePath
        )

        timerJob = scope.launch {
            for (sec in countdownSeconds downTo 1) {
                _state.value = _state.value.copy(countdownValue = sec)
                delay(1000L)
            }
            _state.value = _state.value.copy(
                phase = RecordingPhase.RECORDING,
                countdownValue = 0
            )
            onReadyToLaunch(outFile)
            runRecordingClock()
        }
    }

    fun togglePauseResume() {
        when (_state.value.phase) {
            RecordingPhase.RECORDING -> {
                timerJob?.cancel()
                _state.value = _state.value.copy(phase = RecordingPhase.PAUSED)
            }
            RecordingPhase.PAUSED -> {
                _state.value = _state.value.copy(phase = RecordingPhase.RECORDING)
                timerJob?.cancel()
                timerJob = scope.launch { runRecordingClock() }
            }
            else -> Unit
        }
    }

    fun stopRecording(onStopped: (String?) -> Unit) {
        timerJob?.cancel()
        timerJob = null
        val path = _state.value.outputFilePath
        _state.value = RecordingSessionState(
            phase = RecordingPhase.IDLE,
            countdownValue = 0,
            elapsedMillis = 0L,
            outputFilePath = path
        )
        onStopped(path)
    }

    private suspend fun runRecordingClock() {
        val tickMs = 250L
        while (scope.isActive && _state.value.phase == RecordingPhase.RECORDING) {
            delay(tickMs)
            if (_state.value.phase == RecordingPhase.RECORDING) {
                _state.value = _state.value.copy(elapsedMillis = _state.value.elapsedMillis + tickMs)
            }
        }
    }

    private fun createOutputFile(): File {
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir, "recordings")
            .apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return File(dir, "SCS_Short_$stamp.mp4")
    }
}
