package com.example.service

internal data class HidPanelState<H : Any>(
    val hosts: Map<H, String> = emptyMap(),
    val phase: HidSession.Phase? = null,
    val selected: H? = null,
    val active: H? = null
) {
    val retry: H? get() = selected?.takeIf { phase == HidSession.Phase.FAILED && it in hosts }
    val busy get() = phase == HidSession.Phase.CONNECTING || phase == HidSession.Phase.RELEASING
}

/** Null means permission was lost. Never publish a partially enumerated list. */
internal fun <H : Any> readBondedHosts(
    devices: () -> Set<H>,
    name: (H) -> String?
): Map<H, String>? = try {
    val labels = devices().associateWith { name(it)?.takeIf(String::isNotBlank) ?: "Unnamed device" }
    val duplicates = labels.values.groupingBy { it }.eachCount()
    val seen = mutableMapOf<String, Int>()
    labels.mapValues { (_, label) ->
        if (duplicates[label] == 1) label else {
            val number = seen.getOrDefault(label, 0) + 1
            seen[label] = number
            "$label ($number)"
        }
    }
} catch (_: SecurityException) {
    null
}
