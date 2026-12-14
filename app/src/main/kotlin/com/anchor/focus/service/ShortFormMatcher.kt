package com.anchor.focus.service

import org.json.JSONArray
import org.json.JSONObject

data class ShortFormAppRule(
    val packageName: String,
    val label: String,
    val matchWholeApp: Boolean,
    val viewIdContains: List<String>,
    val contentDescContains: List<String>
)

data class ShortFormRulesConfig(
    val rulesByPackage: Map<String, ShortFormAppRule>,
    val settingsPackages: Set<String>,
    val settingsProtectedKeywords: List<String>
)

data class NodeInspectionResult(
    val isShortFormDetected: Boolean,
    val matchedRuleLabel: String? = null,
    val inspectedViewIds: List<String> = emptyList()
)

/**
 * Pure-Kotlin rule parsing and matching logic for Anchor's AccessibilityService.
 * Kept free of Android framework dependencies so it can be thoroughly unit-tested on the JVM.
 */
object ShortFormMatcher {

    fun parseConfig(jsonText: String): ShortFormRulesConfig {
        val root = JSONObject(jsonText)

        val appsArray = root.getJSONArray("shortFormApps")
        val map = LinkedHashMap<String, ShortFormAppRule>(appsArray.length())
        for (i in 0 until appsArray.length()) {
            val obj = appsArray.getJSONObject(i)
            val pkg = obj.getString("packageName")
            map[pkg] = ShortFormAppRule(
                packageName = pkg,
                label = obj.getString("label"),
                matchWholeApp = obj.optBoolean("matchWholeApp", false),
                viewIdContains = obj.optJSONArray("viewIdContains")?.toStringList().orEmpty(),
                contentDescContains = obj.optJSONArray("contentDescContains")?.toStringList().orEmpty()
            )
        }

        val settingsObj = root.getJSONObject("settingsGuard")
        val packages = LinkedHashSet<String>()
        settingsObj.optString("packageName").takeIf { it.isNotBlank() }?.let { packages.add(it) }
        settingsObj.optJSONArray("packages")?.toStringList()?.forEach {
            if (it.isNotBlank()) packages.add(it)
        }
        val keywords = settingsObj.optJSONArray("protectedKeywords")?.toStringList().orEmpty()

        return ShortFormRulesConfig(
            rulesByPackage = map,
            settingsPackages = packages,
            settingsProtectedKeywords = keywords
        )
    }

    fun matchesRule(
        rule: ShortFormAppRule,
        viewIds: List<String>,
        contentDescriptions: List<String>,
        allowWholeAppBlock: Boolean = true
    ): Boolean {
        if (rule.matchWholeApp) {
            return allowWholeAppBlock
        }
        if (rule.viewIdContains.isNotEmpty()) {
            val matchedView = viewIds.any { id ->
                rule.viewIdContains.any { needle -> id.contains(needle, ignoreCase = true) }
            }
            if (matchedView) return true
        }
        if (rule.contentDescContains.isNotEmpty()) {
            val matchedDesc = contentDescriptions.any { desc ->
                rule.contentDescContains.any { needle -> desc.contains(needle, ignoreCase = true) }
            }
            if (matchedDesc) return true
        }
        return false
    }

    fun isProtectedSettingsText(
        texts: List<String>,
        protectedKeywords: List<String>
    ): Boolean {
        if (texts.isEmpty() || protectedKeywords.isEmpty()) return false
        return texts.any { text ->
            val matchesKeyword = protectedKeywords.any { kw -> text.contains(kw, ignoreCase = true) }
            if (!matchesKeyword) return@any false
            text.contains("Anchor", ignoreCase = true) ||
                text.contains("Accessibility", ignoreCase = true) ||
                text.contains("Force stop", ignoreCase = true) ||
                text.contains("Uninstall", ignoreCase = true)
        }
    }

    private fun JSONArray.toStringList(): List<String> {
        val list = ArrayList<String>(length())
        for (i in 0 until length()) {
            list.add(getString(i))
        }
        return list
    }
}
