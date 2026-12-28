package com.example.data.repository

import com.example.model.CloudMacro
import com.example.model.SavedPcProfile

internal fun decodeMacro(id: String, fields: Map<String, Any?>): CloudMacro? {
    val label = fields["label"] as? String ?: return null
    val keys = when (val raw = fields["shortcutKeys"]) {
        null -> emptyList()
        is List<*> -> raw.map { it as? String ?: return null }
        else -> return null
    }
    return CloudMacro(
        id = id,
        label = label,
        description = fields["description"] as? String ?: "",
        shortcutKeys = keys,
        actionType = fields["actionType"] as? String ?: "KEYBOARD",
        targetPayload = fields["targetPayload"] as? String ?: "",
        sortOrder = (fields["sortOrder"] as? Number)?.toInt() ?: 0
    )
}

internal fun decodeProfile(id: String, fields: Map<String, Any?>): SavedPcProfile? {
    val name = fields["name"] as? String ?: return null
    val ipAddress = fields["ipAddress"] as? String ?: return null
    return SavedPcProfile(
        id = id,
        name = name,
        ipAddress = ipAddress,
        port = (fields["port"] as? Number)?.toInt() ?: 8889,
        macAddress = fields["macAddress"] as? String ?: "",
        isDefault = fields["isDefault"] as? Boolean ?: false,
        pointerSensitivity = (fields["pointerSensitivity"] as? Number)?.toDouble() ?: 1.25,
        accelerationMultiplier = (fields["accelerationMultiplier"] as? Number)?.toDouble() ?: 1.20,
        accelerationProfile = fields["accelerationProfile"] as? String ?: "DYNAMIC"
    )
}
