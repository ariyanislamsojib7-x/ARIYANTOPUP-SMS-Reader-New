package com.ariyantopup.smsreader

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

/** KeyAuth API 1.3 client. Credentials are never persisted by this class. */
class KeyAuthClient(
    private val appName: String,
    private val ownerId: String,
    private val appVersion: String,
    private val hwid: String
) {
    companion object {
        private const val API = "https://keyauth.win/api/1.3/"
    }

    private var sessionId: String = ""

    private fun request(params: Map<String, String>): JSONObject {
        val query = params.entries.joinToString("&") {
            "${enc(it.key)}=${enc(it.value)}"
        }
        val connection = (URL(API + "?" + query).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "AriyanTopup-SMSReader-Android")
        }
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (body.isBlank()) throw IllegalStateException("KeyAuth সার্ভার থেকে খালি উত্তর এসেছে (HTTP $status)")
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    fun initialize(): String {
        val json = request(mapOf(
            "type" to "init",
            "ver" to appVersion,
            "name" to appName,
            "ownerid" to ownerId
        ))
        if (!json.optBoolean("success", false)) {
            throw IllegalStateException(json.optString("message", "KeyAuth initialization failed"))
        }
        sessionId = json.optString("sessionid")
        if (sessionId.isBlank()) throw IllegalStateException("KeyAuth session তৈরি হয়নি")
        return json.optString("message", "Connected")
    }

    fun login(username: String, password: String): String {
        if (sessionId.isBlank()) initialize()
        val json = request(mapOf(
            "type" to "login",
            "username" to username,
            "pass" to password,
            "sessionid" to sessionId,
            "name" to appName,
            "ownerid" to ownerId,
            "hwid" to hwid
        ))
        if (!json.optBoolean("success", false)) {
            throw IllegalStateException(json.optString("message", "Username বা Password সঠিক নয়"))
        }
        return json.optJSONObject("info")?.optString("username")?.takeIf { it.isNotBlank() } ?: username
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
