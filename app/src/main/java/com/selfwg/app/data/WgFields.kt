package com.selfwg.app.data

/**
 * Wandelt zwischen WireGuard-Config-Text und einzelnen Feldern hin und her,
 * damit der Editor beschriftete Felder statt eines Rohtext-Blocks zeigen kann.
 *
 * Der Originaltext bleibt in [Fields.raw] erhalten: Beim Speichern werden nur
 * die Werte der bekannten Felder IM ORIGINALTEXT ersetzt (erster [Interface]-
 * bzw. [Peer]-Block). Alle weiteren [Peer]-Bloecke, unbekannte Sektionen und
 * Kommentare bleiben unveraendert erhalten. Angezeigt/bearbeitet wird der
 * erste Block (bei Multi-Peer-Configs zuvor der letzte — das war der Bug).
 */
object WgFields {

    data class Fields(
        // [Interface]
        val privateKey: String = "",
        val address: String = "",
        val dns: String = "",
        val mtu: String = "",
        // [Peer]
        val publicKey: String = "",
        val presharedKey: String = "",
        val endpoint: String = "",
        val allowedIps: String = "",
        val keepalive: String = "",
        // Original-Config-Text; bleibt beim Speichern unveraendert erhalten.
        val raw: String = ""
    )

    fun parse(conf: String): Fields {
        var section = ""
        val iface = HashMap<String, String>()
        val peer = HashMap<String, String>()
        for (rawLine in conf.lines()) {
            val line = rawLine.substringBefore('#').trim()
            if (line.isEmpty()) continue
            if (line.startsWith("[") && line.endsWith("]")) {
                section = line.lowercase()
                continue
            }
            val idx = line.indexOf('=')
            if (idx <= 0) continue
            val key = line.substring(0, idx).trim().lowercase()
            val value = line.substring(idx + 1).trim()
            when (section) {
                // Erster Wert wins: bei mehreren [Peer]-Bloeckn wird der erste
                // Peer angezeigt/bearbeitet (nicht mehr der letzte).
                "[interface]" -> if (key !in iface) iface[key] = value
                "[peer]" -> if (key !in peer) peer[key] = value
            }
        }
        return Fields(
            privateKey = iface["privatekey"] ?: "",
            address = iface["address"] ?: "",
            dns = iface["dns"] ?: "",
            mtu = iface["mtu"] ?: "",
            publicKey = peer["publickey"] ?: "",
            presharedKey = peer["presharedkey"] ?: "",
            endpoint = peer["endpoint"] ?: "",
            allowedIps = peer["allowedips"] ?: "",
            keepalive = peer["persistentkeepalive"] ?: "",
            raw = conf
        )
    }

    /**
     * Setzt die Feldwerte in den Originaltext zurueck: nur die bekannten
     * Schluessel im ersten [Interface]/[Peer]-Block werden ersetzt (fehlende
     * werden dort eingefuegt; leer = Zeile entfaellt). Alles andere — weitere
     * [Peer]-Bloecke, unbekannte Sektionen, Kommentare, Reihenfolge — bleibt
     * exakt wie im Original.
     */
    fun build(f: Fields): String {
        if (f.raw.isBlank()) return fallback(f)

        val ifaceEdits = linkedMapOf(
            "PrivateKey" to f.privateKey.trim(),
            "Address" to f.address.trim(),
            "DNS" to f.dns.trim(),
            "MTU" to f.mtu.trim(),
        )
        val peerEdits = linkedMapOf(
            "PublicKey" to f.publicKey.trim(),
            "PresharedKey" to f.presharedKey.trim(),
            "Endpoint" to f.endpoint.trim(),
            "AllowedIPs" to f.allowedIps.trim(),
            "PersistentKeepalive" to f.keepalive.trim(),
        )

        val out = ArrayList<String>()
        var section = ""
        var inFirstIface = false
        var inFirstPeer = false
        var seenIface = false
        var seenPeer = false
        val hitIface = mutableSetOf<String>()
        val hitPeer = mutableSetOf<String>()

        for (rawLine in f.raw.lines()) {
            val trimmed = rawLine.substringBefore('#').trim()
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                val name = trimmed.lowercase()
                section = name
                inFirstIface = name == "[interface]" && !seenIface
                inFirstPeer = name == "[peer]" && !seenPeer
                if (name == "[interface]") seenIface = true
                if (name == "[peer]") seenPeer = true
                out.add(rawLine)
                continue
            }
            val idx = trimmed.indexOf('=')
            if (idx <= 0) {
                out.add(rawLine)
                continue
            }
            val key = trimmed.substring(0, idx).trim()
            val edits: Map<String, String>? =
                if (inFirstIface) ifaceEdits else if (inFirstPeer) peerEdits else null
            if (edits == null) {
                out.add(rawLine)
                continue
            }
            val match = edits.keys.firstOrNull { it.equals(key, ignoreCase = true) }
            if (match == null) {
                out.add(rawLine)
                continue
            }
            val value = edits.getValue(match)
            if (inFirstIface) hitIface.add(match) else hitPeer.add(match)
            if (value.isNotEmpty()) {
                // Wert HINTER dem Original-Schluessel ersetzen — die Schreibweise
                // des Schluessels bleibt exakt wie im Original (keine Normalisierung).
                // 'key' ist der Key so wie er in der Originalzeile steht (z. B. "privateKey"),
                // 'match' ist der kanonische Name aus der Edit-Liste (z. B. "PrivateKey").
                // Wir wollen 'key' schreiben, nicht 'match'.
                val keyStart = rawLine.indexOf(key, trimmed.length - key.length)
                val prefix = if (keyStart >= 0) rawLine.substring(0, keyStart) else ""
                out.add("$prefix$key = $value")
            }
            // Leerer Wert: die Zeile faellt bewusst weg (Feld geloescht).
        }

        insertAfterHeader(out, "[Interface]", missing(ifaceEdits, hitIface))
        insertAfterHeader(out, "[Peer]", missing(peerEdits, hitPeer))

        return out.joinToString("\n").trim()
    }

    private fun missing(edits: Map<String, String>, hits: Set<String>): Map<String, String> =
        edits.filter { (key, value) -> key !in hits && value.isNotEmpty() }

    private fun insertAfterHeader(out: ArrayList<String>, header: String, missing: Map<String, String>) {
        if (missing.isEmpty()) return
        val lines = missing.map { (key, value) -> "$key = $value" }
        val idx = out.indexOfFirst { it.substringBefore('#').trim().equals(header, ignoreCase = true) }
        if (idx >= 0) {
            out.addAll(idx + 1, lines)
        } else {
            // Sektion fehlt komplett (ungueltige Config) — unten anhaengen;
            // TunnelStore.parse() warp sie dann zurueck.
            out.add(header)
            out.addAll(lines)
        }
    }

    /** Fallback fuer leeren Originaltext (ueber die UI kommt das nie vor). */
    private fun fallback(f: Fields): String {
        val sb = StringBuilder()
        sb.appendLine("[Interface]")
        sb.appendLine("PrivateKey = ${f.privateKey.trim()}")
        if (f.address.isNotBlank()) sb.appendLine("Address = ${f.address.trim()}")
        if (f.dns.isNotBlank()) sb.appendLine("DNS = ${f.dns.trim()}")
        if (f.mtu.isNotBlank()) sb.appendLine("MTU = ${f.mtu.trim()}")
        sb.appendLine()
        sb.appendLine("[Peer]")
        sb.appendLine("PublicKey = ${f.publicKey.trim()}")
        if (f.presharedKey.isNotBlank()) sb.appendLine("PresharedKey = ${f.presharedKey.trim()}")
        if (f.endpoint.isNotBlank()) sb.appendLine("Endpoint = ${f.endpoint.trim()}")
        if (f.allowedIps.isNotBlank()) sb.appendLine("AllowedIPs = ${f.allowedIps.trim()}")
        if (f.keepalive.isNotBlank()) sb.appendLine("PersistentKeepalive = ${f.keepalive.trim()}")
        return sb.toString().trim()
    }
}
