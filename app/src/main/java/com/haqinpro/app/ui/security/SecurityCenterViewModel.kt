package com.haqinpro.app.ui.security

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haqinpro.security.ScanReason
import com.haqinpro.security.SecuritySuite
import com.haqinpro.security.log.SecurityEvent
import com.haqinpro.security.log.SecurityLog
import com.haqinpro.security.model.SecurityReport
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class SecurityCenterViewModel @Inject constructor(
    private val suite: SecuritySuite,
    private val log: SecurityLog,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val report: StateFlow<SecurityReport> = suite.engine.state

    val events: StateFlow<List<SecurityEvent>> = log.observe(EVENT_LIMIT)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun rescan() {
        if (_scanning.value) return
        viewModelScope.launch {
            _scanning.value = true
            runCatching { suite.engine.scan(ScanReason.MANUAL) }
            _scanning.value = false
        }
    }

    fun clearLog() = viewModelScope.launch {
        runCatching { log.clear() }
    }

    fun consumeMessage() {
        _message.value = null
    }

    /**
     * A plain-text report the user can hand to support: verdict, layer results and the recorded
     * events. Nothing identifying is included — no account, no device id, no file names.
     */
    fun buildReportFile(): File {
        val current = report.value
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        val file = File(context.cacheDir, "security-report-$stamp.txt")
        val text = buildString {
            appendLine("HaqinPro security report")
            appendLine("engine ${current.engineVersion} · scanned ${formatTime(current.scannedAt)}")
            appendLine("verdict ${current.verdict} · score ${current.score} · ${current.durationMs} ms")
            appendLine("sensitive work allowed: ${current.sensitiveWorkAllowed}")
            appendLine()
            current.layers.forEach { layer ->
                val findings = current.findingsFor(layer)
                appendLine("[${layer.name}] ${if (findings.isEmpty()) "clear" else ""}")
                findings.forEach { finding ->
                    appendLine("  ${finding.severity} ${finding.id} ${finding.evidence ?: ""}")
                }
            }
            appendLine()
            appendLine("events:")
            events.value.forEach { event ->
                appendLine("  ${formatTime(event.at)} ${event.severity} ${event.threatId} ${event.evidence ?: ""}")
            }
        }
        file.writeText(text)
        return file
    }

    fun noteShared() {
        _message.value = "shared"
    }

    fun noteShareFailed() {
        _message.value = "failed"
    }

    private fun formatTime(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(millis))

    private companion object {
        const val EVENT_LIMIT = 80
    }
}
