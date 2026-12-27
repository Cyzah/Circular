package com.cyzah.circular.core.network

import android.content.Context

/**
 * 读取 SystemUI 状态栏实际使用的制式文本数组，按首次出现顺序去重并忽略空项。
 * 读取失败时退回当前 HyperOS 版本的默认结果。
 */
object SystemUiTechnologyLabels {
    const val SYSTEM_UI_PACKAGE: String = "com.android.systemui"
    const val VALUE_ARRAY_NAME: String = "data_type_name_default_value"
    private val FALLBACK = arrayOf("G", "E", "3G", "H", "H+", "4G", "4G+", "LTE", "5G", "5G+", "5GA")

    @JvmStatic fun parse(values: Array<out String?>?): List<String> {
        val labels = LinkedHashSet<String>()
        if (values != null) {
            for (value in values) {
                val label = value?.trim { it <= ' ' }.orEmpty()
                if (label.isNotEmpty()) {
                    labels.add(label)
                }
            }
        }
        return ArrayList(labels)
    }

    @JvmStatic fun read(context: Context): List<String> {
        val app = context.applicationContext ?: context
        val resources = try {
            app.packageManager.getResourcesForApplication(SYSTEM_UI_PACKAGE)
        } catch (error: Throwable) {
            try {
                app.createPackageContext(SYSTEM_UI_PACKAGE, Context.CONTEXT_IGNORE_SECURITY).resources
            } catch (ignored: Throwable) {
                null
            }
        }
        if (resources != null) {
            try {
                val id = resources.getIdentifier(VALUE_ARRAY_NAME, "array", SYSTEM_UI_PACKAGE)
                if (id != 0) {
                    val parsed = parse(resources.getStringArray(id))
                    if (parsed.isNotEmpty()) {
                        return parsed
                    }
                }
            } catch (ignored: Throwable) {
            }
        }
        return fallback()
    }

    @JvmStatic fun fallback(): List<String> {
        return FALLBACK.toList()
    }
}