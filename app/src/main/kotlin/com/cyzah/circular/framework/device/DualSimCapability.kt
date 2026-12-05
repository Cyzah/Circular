package com.cyzah.circular.framework.device

import android.content.Context
import android.os.Bundle
import com.cyzah.circular.data.settings.ConfigProvider

/** Reads the topology published by the privileged SystemUI network source. */
object DualSimCapability {
    @JvmStatic
    fun published(context: Context): Boolean? = runCatching {
        val result = context.contentResolver.call(
            ConfigProvider.URI,
            "get_dual_sim",
            null,
            null
        ) ?: return null
        PublishedDualSim.decode(result.getInt("value", PublishedDualSim.UNKNOWN))
    }.getOrNull()
}
