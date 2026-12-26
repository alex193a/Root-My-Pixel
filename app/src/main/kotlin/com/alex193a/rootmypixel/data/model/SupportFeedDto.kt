package com.alex193a.rootmypixel.data.model

import com.alex193a.rootmypixel.domain.model.PayloadKind
import kotlinx.serialization.Serializable

/**
 * JSON schema for the bundled profiles feed (profiles.json in assets).
 */
@Serializable
data class BundledProfilesFeed(
    val profiles: List<BundledProfileDto>,
)

@Serializable
data class BundledProfileDto(
    val profileId: String,
    val codename: String,
    val kernelRelease: String,
    val buildDisplay: String,
    val exploitAsset: String,
    val kmi: String,
    val cve: String = "CVE-2026-43499",
    val payloadKind: PayloadKind = PayloadKind.APP_PAYLOAD,
)
