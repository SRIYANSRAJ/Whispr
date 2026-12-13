package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

class WhisprAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        _isConnected.value = true
        Log.d(TAG, "WhisprAccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Focus and selection queries are performed on demand during dictation/paste.
    }

    override fun onInterrupt() {
        // No continuous speech feedback to interrupt.
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        _isConnected.value = false
    }

    fun getSelectedText(): String {
        val node = findFocusedEditableNode() ?: return ""
        val text = node.text?.toString() ?: return ""
        val start = node.textSelectionStart
        val end = node.textSelectionEnd
        if (start in 0 until end && end <= text.length) {
            return text.substring(start, end)
        }
        return ""
    }

    fun injectText(text: String, replaceSelection: Boolean, pressEnter: Boolean): Boolean {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Whispr Dictation", text))

        val node = findFocusedEditableNode() ?: return false
        var pasted = false

        if (node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_PASTE }) {
            pasted = node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }

        if (!pasted && node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_SET_TEXT }) {
            val existing = node.text?.toString().orEmpty()
            val start = node.textSelectionStart.takeIf { it in 0..existing.length } ?: existing.length
            val end = node.textSelectionEnd.takeIf { it in start..existing.length } ?: start
            val updated = if (replaceSelection || start < end) {
                existing.substring(0, start) + text + existing.substring(end)
            } else {
                existing.substring(0, start) + text + existing.substring(start)
            }
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, updated)
            }
            pasted = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            if (pasted) {
                val cursor = (start + text.length).coerceAtMost(updated.length)
                val selArgs = Bundle().apply {
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, cursor)
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, cursor)
                }
                node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs)
            }
        }

        if (pasted && pressEnter && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        }

        return pasted
    }

    private fun findFocusedEditableNode(): AccessibilityNodeInfo? {
        val activeFocus = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (activeFocus != null && activeFocus.isEditable) {
            return activeFocus
        }
        for (window in windows) {
            val root = window.root ?: continue
            val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (focused != null && focused.isEditable) {
                return focused
            }
        }
        return activeFocus
    }

    companion object {
        private const val TAG = "WhisprAccessibility"
        private var instanceRef: WeakReference<WhisprAccessibilityService>? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun current(): WhisprAccessibilityService? = instanceRef?.get()
    }
}
