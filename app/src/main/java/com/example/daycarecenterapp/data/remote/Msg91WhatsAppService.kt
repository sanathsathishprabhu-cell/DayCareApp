package com.example.daycarecenterapp.data.remote

import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

class Msg91WhatsAppService(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance()
) {
    suspend fun sendTemplate(
        toE164: String,
        templateName: String,
        language: String,
        components: List<Map<String, Any>>,
        kidId: String? = null,
        clientLogId: String? = null,
        previewText: String? = null,
        usedInst: String
    ) {
        val data = buildMap<String, Any> {
            put("mode", "template")
            put("to", toE164)
            put("templateName", templateName)
            put("language", language)
            put("components", components)
            kidId?.let { put("kidId", it) }
            clientLogId?.let { put("clientLogId", it) }
            previewText?.let { put("previewText", it) }
        }
        functions.getHttpsCallable("sendWa").call(data).await()
    }

    suspend fun sendButtons(
        toE164: String,
        body: String,
        buttons: List<Map<String, String>>,
        kidId: String? = null,
        clientLogId: String? = null,
        previewText: String? = null,
        usedInst: String
    ) {
        val data = buildMap<String, Any> {
            put("mode", "buttons")
            put("to", toE164)
            put("body", body)
            put("buttons", buttons)
            kidId?.let { put("kidId", it) }
            clientLogId?.let { put("clientLogId", it) }
            previewText?.let { put("previewText", it) }
        }
        functions.getHttpsCallable("sendWa").call(data).await()
    }

    suspend fun sendMedia(
        toE164: String,
        url: String,
        mimeType: String,
        caption: String? = null,
        kidId: String? = null,
        clientLogId: String? = null,
        previewText: String? = null,
        usedInst: String
    ) {
        val data = buildMap<String, Any> {
            put("mode", "media")
            put("to", toE164)
            put("url", url)
            put("mimeType", mimeType)
            caption?.let { put("caption", it) }
            kidId?.let { put("kidId", it) }
            clientLogId?.let { put("clientLogId", it) }
            previewText?.let { put("previewText", it) }
        }
        functions.getHttpsCallable("sendWa").call(data).await()
    }
}
