package com.lithiofactor.launcher
import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
class IslandAccessibilityService: AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Metadata-only hook. No window text or node tree inspection.
    }
    override fun onInterrupt() = Unit
}
