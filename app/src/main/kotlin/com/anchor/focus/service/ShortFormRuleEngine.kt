package com.anchor.focus.service

import android.content.Context
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONObject

data class ShortFormAppRule(
    val packageName: String,
    val label: String,
    val matchWholeApp: Boolean,
    val viewIdContains: List<String>,
    val contentDescContains: List<String>
)

data class NodeInspectionResult(
    val isShortFormDetected: Boolean,
    val matchedRuleLabel: String? = null,
    val inspectedViewIds: List<String> = emptyList()
)

class ShortFormRuleEngine(context: Context) {

    private val rulesByPackage: Map<String, ShortFormAppRule>
    private val settingsPackage: String
    private val settingsProtectedKeywords: List<String>

    init {
        val jsonText = context.assets.open("short_form_rules.json")
            .bufferedReader()
            .use { it.readText() }
        val root = JSONObject(jsonText)

        val appsArray = root.getJSONArray("shortFormApps")
        val map = mutableMapOf<String, ShortFormAppRule>()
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
        rulesByPackage = map

        val settingsObj = root.getJSONObject("settingsGuard")
        settingsPackage = settingsObj.getString("packageName")
        settingsProtectedKeywords = settingsObj.optJSONArray("protectedKeywords")?.toStringList().orEmpty()
    }

    fun isShortFormWatchlistPackage(packageName: String): Boolean {
        return rulesByPackage.containsKey(packageName)
    }

    fun isSettingsPackage(packageName: String): Boolean {
        return packageName == settingsPackage
    }

    fun inspectForShortForm(
        packageName: String,
        rootNode: AccessibilityNodeInfo?,
        collectInspectorIds: Boolean
    ): NodeInspectionResult {
        val rule = rulesByPackage[packageName] ?: return NodeInspectionResult(false)

        if (rule.matchWholeApp) {
            return NodeInspectionResult(
                isShortFormDetected = true,
                matchedRuleLabel = rule.label
            )
        }

        if (rootNode == null) {
            return NodeInspectionResult(false)
        }

        val capturedIds = if (collectInspectorIds) LinkedHashSet<String>() else null
        var matched = false

        val queue = ArrayDeque<AccessibilityNodeInfo>(32)
        queue.add(rootNode)
        var visited = 0
        val maxNodes = 70

        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++

            val resId = node.viewIdResourceName
            if (!resId.isNullOrBlank()) {
                if (capturedIds != null && capturedIds.size < 18) {
                    capturedIds.add(resId.substringAfter(":id/", resId))
                }
                if (!matched && rule.viewIdContains.any { resId.contains(it, ignoreCase = true) }) {
                    matched = true
                    if (!collectInspectorIds) break
                }
            }

            if (!matched && rule.contentDescContains.isNotEmpty()) {
                val desc = node.contentDescription?.toString()
                if (!desc.isNullOrBlank() && rule.contentDescContains.any { desc.contains(it, ignoreCase = true) }) {
                    matched = true
                    if (!collectInspectorIds) break
                }
            }

            val childCount = node.childCount
            for (i in 0 until childCount) {
                val child = node.getChild(i) ?: continue
                queue.add(child)
            }
        }

        return NodeInspectionResult(
            isShortFormDetected = matched,
            matchedRuleLabel = if (matched) rule.label else null,
            inspectedViewIds = capturedIds?.toList().orEmpty()
        )
    }

    fun isProtectedSettingsScreen(rootNode: AccessibilityNodeInfo?): Boolean {
        if (rootNode == null) return false
        val queue = ArrayDeque<AccessibilityNodeInfo>(24)
        queue.add(rootNode)
        var visited = 0
        val maxNodes = 80

        var hasAnchorOrAccessibility = false
        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++

            val text = node.text?.toString()
            if (!text.isNullOrBlank()) {
                if (settingsProtectedKeywords.any { text.contains(it, ignoreCase = true) }) {
                    // Require either "Anchor" specifically or Accessibility/Force stop context
                    if (text.contains("Anchor", ignoreCase = true) ||
                        text.contains("Accessibility", ignoreCase = true) ||
                        text.contains("Force stop", ignoreCase = true)
                    ) {
                        hasAnchorOrAccessibility = true
                        break
                    }
                }
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                queue.add(child)
            }
        }
        return hasAnchorOrAccessibility
    }

    private fun org.json.JSONArray.toStringList(): List<String> {
        val list = ArrayList<String>(length())
        for (i in 0 until length()) {
            list.add(getString(i))
        }
        return list
    }
}
