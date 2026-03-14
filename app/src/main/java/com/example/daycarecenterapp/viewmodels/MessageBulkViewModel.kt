package com.example.daycarecenterapp.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.daycarecenterapp.data.MessagingRepository
import com.example.daycarecenterapp.repository.FirebaseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

sealed class BulkSendState {
    object Idle : BulkSendState()
    object Sending : BulkSendState()
    data class Progress(val sent: Int, val total: Int) : BulkSendState()
    data class Done(val success: Int, val failed: Int) : BulkSendState()
    data class Error(val message: String) : BulkSendState()
}

class MessageBulkViewModel(
    private val repo: MessagingRepository = MessagingRepository()
) : ViewModel() {

    private val _state = MutableStateFlow<BulkSendState>(BulkSendState.Idle)
    val state: StateFlow<BulkSendState> = _state

    /**
     * recipients: map of kidId -> parentPhone (digits or +91...).
     * bodyVarsPerKid: map kidId -> list of body variables (strings) matching template order.
     * instId: tenant id where logs should be written (non-null if tenant-aware).
     */
    fun sendBulkTemplate(
        templateName: String,
        language: String,
        recipients: Map<String, String>,
        bodyVarsPerKid: Map<String, List<String>>,
        instId: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            if (instId.isBlank()) {
                _state.value = BulkSendState.Error("Missing institution id")
                return@launch
            }
            _state.value = BulkSendState.Sending
            val total = recipients.size
            var sent = 0
            var failed = 0

            recipients.entries.forEachIndexed { idx, (kidId, phoneRaw) ->
                _state.value = BulkSendState.Progress(sent = sent + failed, total = total)
                try {
                    // normalize phone digits to E.164-ish used by your backend
                    val digits = phoneRaw.filter { it.isDigit() }
                    val toDigits = when {
                        digits.startsWith("91") -> digits
                        digits.length == 10 -> "91$digits"
                        else -> digits
                    }

                    // create a client log in tenant-scoped path and get the clientLogId
                    val logged: Boolean
                    var clientLogId: String? = null
                    logged = suspendCoroutine { cont ->
                        FirebaseRepository.logMessageForKidWithId(
                            instId = instId,
                            kidId = kidId,
                            to = toDigits,
                            text = "Template $templateName", // preview text stored for reference
                            senderUid = com.google.firebase.auth.FirebaseAuth.getInstance().uid ?: "",
                            onComplete = { ok, docId ->
                                clientLogId = docId
                                cont.resume(ok)
                            }
                        )
                    }

                    if (!logged) {
                        failed++
                        return@forEachIndexed
                    }

                    val bodyVars = bodyVarsPerKid[kidId] ?: emptyList()

                    // call MessagingRepository to enqueue/send (make sure your MessagingRepository accepts instId param)
                    repo.sendTemplate(
                        toE164 = toDigits,
                        templateName = templateName,
                        language = language,
                        bodyVariables = bodyVars,
                        kidId = kidId,
                        clientLogId = clientLogId,
                        previewText = "Template $templateName for kid $kidId",
                        instId = instId
                    )

                    sent++
                } catch (e: Exception) {
                    failed++
                } finally {
                    _state.value = BulkSendState.Progress(sent = sent + failed, total = total)
                }
            }

            _state.value = BulkSendState.Done(success = sent, failed = failed)
        }
    }
}
