package com.fodorico.turnos.data.remote

import com.fodorico.turnos.data.MorePanel
import com.fodorico.turnos.domain.MORE_SETTINGS
import com.fodorico.turnos.domain.SettingType
import org.json.JSONArray
import org.json.JSONObject

/** The server's side of [MorePanel]: the business's own JSON, one key per setting. */
class RemoteMore(private val api: ApiClient, private val token: String) : MorePanel {
    private fun read(json: JSONObject): Map<String, Any?> = MORE_SETTINGS.associate { spec ->
        val key = spec.key
        val value: Any? = if (!json.has(key) || json.isNull(key)) {
            spec.default
        } else {
            when (spec.type) {
                SettingType.BOOL -> json.getBoolean(key)
                SettingType.INT, SettingType.MONEY, SettingType.HOUR -> json.getLong(key)
                SettingType.DECIMAL -> json.getDouble(key)
                SettingType.TEXT, SettingType.LONGTEXT, SettingType.TIME_TEXT -> json.getString(key)
                SettingType.TIME_NULL -> json.getString(key).take(5)
                SettingType.LIST_TEXT, SettingType.METHODS -> json.getJSONArray(key).let { list -> (0 until list.length()).map { list.getString(it) } }
                SettingType.LIST_INT, SettingType.LIST_MONEY, SettingType.WEEKDAYS -> json.getJSONArray(key).let { list -> (0 until list.length()).map { list.getLong(it) } }
            }
        }
        key to value
    }

    override suspend fun moreSettings(): Map<String, Any?> = read(api.get("/api/business", token) as JSONObject)

    override suspend fun saveMoreSettings(changes: Map<String, Any?>): Map<String, Any?> {
        val body = JSONObject()
        changes.forEach { (key, value) ->
            body.put(
                key,
                when (value) {
                    null -> JSONObject.NULL
                    is List<*> -> JSONArray(value)
                    else -> value
                },
            )
        }
        return read(api.patch("/api/business", body, token) as JSONObject)
    }
}
