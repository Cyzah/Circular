package com.cyzah.circular.domain.settings

import com.cyzah.circular.core.graphics.TechnologyText

/** 当前支持制式列表与 technology_text 规则串之间的迁移和序列化。  */
object TechnologyTextMapping {
    /** 把旧规则里能匹配 [labels] 的精确项迁移到编辑框；通配和未列出的键不迁移。  */
    @JvmStatic fun restore(spec: String?, labels: List<String>): Map<String, String> {
        val restored = LinkedHashMap<String, String>()
        val rules = TechnologyText.parse(spec)
        for (label in labels) {
            val value = rules.explicitReplacement(label)
            if (!value.isNullOrEmpty()) {
                restored[label] = value
            }
        }
        return restored
    }

    /** 只保留 [labels] 中非空的自定义项，按列表顺序生成规则串。  */
    @JvmStatic fun serialize(labels: List<String>, edits: Map<String, String>): String {
        val rules = LinkedHashMap<String, String>()
        for (label in labels) {
            val value = edits[label]?.trim { it <= ' ' }.orEmpty()
            if (value.isNotEmpty()) {
                rules[label] = value
            }
        }
        return TechnologyText.sanitize(TechnologyText.encode(rules))
    }
}