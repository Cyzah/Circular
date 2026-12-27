package com.cyzah.circular.core.graphics

import java.util.ArrayList

/**
 * 移动网络制式文本自定义规则。
 *
 * 规则串形如 `5G=5G+;LTE=4G;*=5G`：
 *
 *  * `原文本=新文本`：完全匹配（忽略大小写）时替换；
 *  * `*=新文本`：任何未被上面命中的文本都替换成它（等价于固定显示）；
 *  * `原文本=`：把该文本隐藏（替换成空串）；
 *  * 多条之间用半角或全角分号、逗号或换行分隔；
 *  * 文本中的分隔符、等号和反斜杠以反斜杠转义。
 */
class TechnologyText private constructor() {
    private val keys: MutableList<String?> = ArrayList<String?>()
    private val values: MutableList<String?> = ArrayList<String?>()

    val isEmpty: Boolean
        get() = this.keys.isEmpty()

    fun apply(str: String?): String? {
        if (str == null) {
            return ""
        }
        for (i in this.keys.indices) {
            if (this.keys.get(i).equals(str, ignoreCase = true)) {
                return this.values.get(i)
            }
        }
        for (i in this.keys.indices) {
            if (ANY == this.keys.get(i)) {
                return this.values.get(i)
            }
        }
        return str
    }

    /** 仅查找针对 [label] 的精确规则，不参与通配规则。  */
    fun explicitReplacement(label: String?): String? {
        if (label == null) {
            return null
        }
        for (i in this.keys.indices) {
            val key = this.keys.get(i)
            if (ANY != key && key.equals(label, ignoreCase = true)) {
                return this.values.get(i)
            }
        }
        return null
    }

    fun spec(): String {
        if (this.keys.isEmpty()) {
            return ""
        }
        val sb = StringBuilder()
        for (i in this.keys.indices) {
            if (i > 0) {
                sb.append(';')
            }
            sb.append(this.keys.get(i)).append('=').append(this.values.get(i))
        }
        return sb.toString()
    }

    companion object {
        const val MAX_LENGTH: Int = 400
        private const val ANY = "*"

        @JvmStatic fun parse(str: String?): TechnologyText {
            val technologyText = TechnologyText()
            if (str == null) {
                return technologyText
            }
            val token = StringBuilder()
            var index = 0
            while (index <= str.length) {
                if (index == str.length || isRuleSeparator(str[index])) {
                    appendToken(technologyText, token.toString())
                    token.setLength(0)
                } else if (str[index] == '\\' && index + 1 < str.length) {
                    token.append(str[index]).append(str[index + 1])
                    index++
                } else {
                    token.append(str[index])
                }
                index++
            }
            return technologyText
        }

        @JvmStatic fun encode(rules: Map<String, String>?): String {
            if (rules == null) {
                return ""
            }
            val sb = StringBuilder()
            for ((rawKey, rawValue) in rules) {
                val key = rawKey.trim { it <= ' ' }
                if (key.isEmpty() || ANY == key) {
                    continue
                }
                if (sb.isNotEmpty()) {
                    sb.append(';')
                }
                sb.append(escapeRuleText(key)).append('=').append(escapeRuleText(rawValue))
            }
            return sb.toString()
        }

        @JvmStatic fun sanitize(str: String?): String {
            if (str == null) {
                return ""
            }
            val strTrim = str.trim { it <= ' ' }
            return if (strTrim.length > MAX_LENGTH) strTrim.substring(0, MAX_LENGTH) else strTrim
        }

        @JvmStatic @JvmOverloads
        fun suffixWidthScale(base: String?, suffix: String?, compressFiveGa: Boolean = false): Float {
            return if (compressFiveGa && isFiveGa(base, suffix)) 0.8f else 1.0f
        }

        @JvmStatic @JvmOverloads
        fun baseWidthScale(base: String?, suffix: String?, compressFiveGa: Boolean = false): Float {
            return if (compressFiveGa && isFiveGa(base, suffix)) 0.8f else 1.0f
        }

        @JvmStatic fun isFiveGa(base: String?, suffix: String?): Boolean {
            return "5G" == base && "A" == suffix
        }

        private fun isRuleSeparator(c: Char): Boolean {
            return c == ';' || c == ',' || c == '；' || c == '，' || c == '\n' || c == '\r'
        }

        private fun appendToken(out: TechnologyText, raw: String) {
            val token = raw.trim { it <= ' ' }
            if (token.isEmpty()) {
                return
            }
            val equals = unescapedEquals(token)
            if (equals < 0) {
                // 只写了一个词：当成「任何制式都显示它」
                out.keys.add(ANY)
                out.values.add(unescape(token))
                return
            }
            val key = unescape(token.substring(0, equals).trim { it <= ' ' })
            val value = unescape(token.substring(equals + 1).trim { it <= ' ' })
            if (key.isEmpty()) {
                return
            }
            out.keys.add(key)
            out.values.add(value)
        }

        private fun unescapedEquals(token: String): Int {
            var index = 0
            while (index < token.length) {
                val c = token[index]
                if (c == '\\' && index + 1 < token.length) {
                    index += 2
                    continue
                }
                if (c == '=') {
                    return index
                }
                index++
            }
            return -1
        }

        private fun unescape(raw: String): String {
            val sb = StringBuilder(raw.length)
            var index = 0
            while (index < raw.length) {
                val c = raw[index]
                if (c == '\\' && index + 1 < raw.length) {
                    when (val next = raw[index + 1]) {
                        '\\' -> sb.append('\\')
                        ';' -> sb.append(';')
                        ',' -> sb.append(',')
                        '；' -> sb.append('；')
                        '，' -> sb.append('，')
                        '=' -> sb.append('=')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        else -> sb.append('\\').append(next)
                    }
                    index += 2
                } else {
                    sb.append(c)
                    index++
                }
            }
            return sb.toString()
        }

        private fun escapeRuleText(text: String): String {
            val sb = StringBuilder(text.length + 8)
            for (c in text) {
                when (c) {
                    '\\' -> sb.append("\\\\")
                    ';' -> sb.append("\\;")
                    ',' -> sb.append("\\,")
                    '；' -> sb.append("\\；")
                    '，' -> sb.append("\\，")
                    '=' -> sb.append("\\=")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    else -> sb.append(c)
                }
            }
            return sb.toString()
        }
    }
}