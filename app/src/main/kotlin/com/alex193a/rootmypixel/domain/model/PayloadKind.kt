package com.alex193a.rootmypixel.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How the exploit binary is executed by the root helper. */
@Serializable
enum class PayloadKind {
    /** dlopen-able constructor payload executed through --run-payload. */
    @SerialName("app_payload")
    APP_PAYLOAD,

    /** Standalone executable payload executed through --run-standalone. */
    @SerialName("standalone")
    STANDALONE,
}
