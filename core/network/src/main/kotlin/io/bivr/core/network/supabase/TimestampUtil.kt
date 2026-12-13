package io.bivr.core.network.supabase

import java.time.OffsetDateTime

/**
 * Parse a Postgres `timestamptz` string (e.g. `2026-06-14T17:48:31.929605+00:00`)
 * into epoch milliseconds on the **server** clock. Returns 0 for null/unparseable —
 * a card with no parseable stamp simply never looks "freshly updated".
 */
internal fun parseServerStampMs(iso: String?): Long {
    if (iso.isNullOrBlank()) return 0L
    return runCatching { OffsetDateTime.parse(iso).toInstant().toEpochMilli() }.getOrDefault(0L)
}
