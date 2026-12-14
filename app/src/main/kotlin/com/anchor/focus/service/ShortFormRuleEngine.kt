package com.anchor.focus.service

import android.content.Context
import android.view.accessibility.AccessibilityNodeInfo

class ShortFormRuleEngine(context: Context) {

    private val config: ShortFormRulesConfig

    init {
        val jsonText = context.assets.open("short_form_rules.json")
            .bufferedReader()
            .use { it.readText() }
        config = ShortFormMatcher.parseConfig(jsonText)
    }

    fun isShortFormWatchlistPackage(packageName: String): Boolean {
        return config.rulesByPackage.containsKey(packageName)
    }

    fun isWholeAppRule(packageName: String): Boolean {
        return config.rulesByPackage[packageName]?.matchWholeApp == true
    }

    fun isSettingsPackage(packageName: String): Boolean {
        return config.settingsPackages.contains(packageName)
    }

    fun inspectForShortForm(
        packageName: String,
        rootNode: AccessibilityNodeInfo?,
        collectInspectorIds: Boolean,
        allowWholeAppBlock: Boolean = true
    ): NodeInspectionResult {
        val rule = config.rulesByPackage[packageName] ?: return NodeInspectionResult(false)

        if (rule.matchWholeApp) {
            return NodeInspectionResult(
                isShortFormDetected = allowWholeAppBlock,
                matchedRuleLabel = if (allowWholeAppBlock) rule.label else null
            )
        }

        if (rootNode == null) {
            return NodeInspectionResult(false)
        }

        val capturedIds = if (collectInspectorIds) LinkedHashSet<String>() else null
        var matched = false

        val queue = ArrayDeque<AccessibilityNodeInfo>(48)
        queue.add(rootNode)
        var visited = 0
        val maxNodes = 160

        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            // Skip hidden/off-screen subtrees so hidden drawers do not exhaust the node budget
            if (!node.isVisibleToUser) continue
            visited++

            val resId = node.viewIdResourceName
            if (!resId.isNullOrBlank()) {
                if (capturedIds != null && capturedIds.size < 20) {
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
        val queue = ArrayDeque<AccessibilityNodeInfo>(32)
        queue.add(rootNode)
        var visited = 0
        val maxNodes = 120
        val texts = ArrayList<String>(24)

        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            if (!node.isVisibleToUser) continue
            visited++

            node.text?.toString()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
            node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                queue.add(child)
            }
        }

        return ShortFormMatcher.isProtectedSettingsText(texts, config.settingsProtectedKeywords)
    }
}
