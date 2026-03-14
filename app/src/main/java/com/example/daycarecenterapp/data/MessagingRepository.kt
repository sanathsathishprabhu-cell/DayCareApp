package com.example.daycarecenterapp.data

import com.example.daycarecenterapp.data.remote.Msg91WhatsAppService

class MessagingRepository(
    private val wa: Msg91WhatsAppService = Msg91WhatsAppService()
) {

    companion object {
        const val DEFAULT_INST_ID = "kidzeeyeyyadi"
    }

    suspend fun sendTemplate(
        toE164: String,
        templateName: String,
        language: String,
        bodyVariables: List<String>,
        headerVariables: List<String> = emptyList(),
        kidId: String? = null,
        clientLogId: String? = null,
        previewText: String? = null,
        instId: String? = null
    ) {
        val usedInst = instId ?: DEFAULT_INST_ID
        val components = buildWaComponents(bodyVariables, headerVariables)
        // Forward instId to service so backend/Cloud Function can use tenant info
        wa.sendTemplate(toE164, templateName, language, components, kidId, clientLogId, previewText, usedInst)
    }

    suspend fun sendButtons(
        toE164: String,
        body: String,
        buttons: List<Pair<String, String>>,
        kidId: String? = null,
        clientLogId: String? = null,
        previewText: String? = null,
        instId: String? = null
    ) {
        val usedInst = instId ?: DEFAULT_INST_ID
        val jsonButtons = buttons.map { (id, title) -> mapOf("id" to id, "title" to title) }
        wa.sendButtons(toE164, body, jsonButtons, kidId, clientLogId, previewText, usedInst)
    }

    suspend fun sendMedia(
        toE164: String,
        url: String,
        mimeType: String,
        caption: String? = null,
        kidId: String? = null,
        clientLogId: String? = null,
        previewText: String? = null,
        instId: String? = null
    ) {
        val usedInst = instId ?: DEFAULT_INST_ID
        wa.sendMedia(toE164, url, mimeType, caption, kidId, clientLogId, previewText, usedInst)
    }

    private fun buildWaComponents(
        bodyVariables: List<String>,
        headerVariables: List<String> = emptyList()
    ): List<Map<String, Any>> {
        val list = mutableListOf<Map<String, Any>>()
        if (headerVariables.isNotEmpty()) {
            list.add(
                mapOf(
                    "type" to "header",
                    "parameters" to headerVariables.map { mapOf("type" to "text", "text" to it) }
                )
            )
        }
        if (bodyVariables.isNotEmpty()) {
            list.add(
                mapOf(
                    "type" to "body",
                    "parameters" to bodyVariables.map { mapOf("type" to "text", "text" to it) }
                )
            )
        }
        return list
    }
}
