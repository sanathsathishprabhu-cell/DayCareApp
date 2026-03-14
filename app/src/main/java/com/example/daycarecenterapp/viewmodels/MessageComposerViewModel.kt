package com.example.daycarecenterapp.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.daycarecenterapp.data.MessagingRepository
import kotlinx.coroutines.launch

sealed interface SendState {
    data object Idle : SendState
    data object Sending : SendState
    data object Sent : SendState
    data class Error(val message: String) : SendState
}

class MessageComposerViewModel(
    private val repo: MessagingRepository = MessagingRepository()
) : ViewModel() {

    companion object {
        const val DEFAULT_INST_ID = "kidzeeyeyyadi"
    }

    private val _state = kotlinx.coroutines.flow.MutableStateFlow<SendState>(SendState.Idle)
    val state: kotlinx.coroutines.flow.StateFlow<SendState> = _state

    fun sendAttendanceTemplate(
        toPhoneRaw: String,
        templateName: String,
        language: String,
        childName: String,
        dateIso: String,
        kidId: String? = null,
        clientLogId: String? = null,
        previewText: String? = null,
        instId: String? = null
    ) {
        val toE164 = normalizeToE164(toPhoneRaw)
        val usedInst = instId ?: DEFAULT_INST_ID
        _state.value = SendState.Sending
        viewModelScope.launch {
            try {
                repo.sendTemplate(
                    toE164 = toE164,
                    templateName = templateName,
                    language = language,
                    bodyVariables = listOf(childName, dateIso),
                    headerVariables = emptyList(),
                    kidId = kidId,
                    clientLogId = clientLogId,
                    previewText = previewText,
                    instId = usedInst
                )
                _state.value = SendState.Sent
            } catch (e: Exception) {
                _state.value = SendState.Error(e.message ?: "Send failed")
            }
        }
    }

    fun sendQuickConfirm(
        toPhoneRaw: String,
        question: String = "Confirm pickup?",
        kidId: String? = null,
        clientLogId: String? = null,
        previewText: String? = null,
        instId: String? = null
    ) {
        val toE164 = normalizeToE164(toPhoneRaw)
        val usedInst = instId ?: DEFAULT_INST_ID
        _state.value = SendState.Sending
        viewModelScope.launch {
            try {
                repo.sendButtons(
                    toE164 = toE164,
                    body = question,
                    buttons = listOf("yes" to "Yes", "no" to "No"),
                    kidId = kidId,
                    clientLogId = clientLogId,
                    previewText = previewText,
                    instId = usedInst
                )
                _state.value = SendState.Sent
            } catch (e: Exception) {
                _state.value = SendState.Error(e.message ?: "Send failed")
            }
        }
    }

    fun sendPhoto(
        toPhoneRaw: String,
        imageUrl: String,
        caption: String? = null,
        kidId: String? = null,
        clientLogId: String? = null,
        previewText: String? = null,
        instId: String? = null
    ) {
        val toE164 = normalizeToE164(toPhoneRaw)
        val usedInst = instId ?: DEFAULT_INST_ID
        _state.value = SendState.Sending
        viewModelScope.launch {
            try {
                repo.sendMedia(
                    toE164 = toE164,
                    url = imageUrl,
                    mimeType = "image/jpeg",
                    caption = caption,
                    kidId = kidId,
                    clientLogId = clientLogId,
                    previewText = previewText,
                    instId = usedInst
                )
                _state.value = SendState.Sent
            } catch (e: Exception) {
                _state.value = SendState.Error(e.message ?: "Send failed")
            }
        }
    }

    /**
     * Bulk send wrapper: sends to multiple recipients sequentially.
     * recipients: map of kidId -> phone
     * bodyVarsPerKid: map of kidId -> list of body vars
     */
    fun sendBulkTemplate(
        templateName: String,
        language: String,
        recipients: Map<String, String>,
        bodyVarsPerKid: Map<String, List<String>>,
        instId: String? = null
    ) {
        val usedInst = instId ?: DEFAULT_INST_ID
        _state.value = SendState.Sending
        viewModelScope.launch {
            var failed = 0
            var success = 0
            for ((kidId, phone) in recipients) {
                try {
                    val toE164 = normalizeToE164(phone)
                    val vars = bodyVarsPerKid[kidId] ?: emptyList()
                    repo.sendTemplate(
                        toE164 = toE164,
                        templateName = templateName,
                        language = language,
                        bodyVariables = vars,
                        headerVariables = emptyList(),
                        kidId = kidId,
                        clientLogId = null,
                        previewText = "Template $templateName",
                        instId = usedInst
                    )
                    success++
                } catch (e: Exception) {
                    failed++
                }
            }
            if (failed == 0) {
                _state.value = SendState.Sent
            } else {
                _state.value = SendState.Error("Bulk send completed: $success succeeded, $failed failed")
            }
        }
    }

    fun reset() { _state.value = SendState.Idle }

    private fun normalizeToE164(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("91") -> digits
            digits.length == 10 -> "91$digits"
            raw.startsWith("+") -> raw.drop(1)
            else -> digits
        }
    }
}
