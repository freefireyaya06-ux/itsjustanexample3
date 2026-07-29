package com.example.cursorcontrol;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.view.accessibility.AccessibilityEvent;

/**
 * The only non-root way to inject a real tap/click into whatever app is
 * currently on screen: dispatchGesture(). This service does not read screen
 * content (canRetrieveWindowContent is false in its config) - it only
 * dispatches gestures that CursorOverlayService asks for.
 */
public class CursorAccessibilityService extends AccessibilityService {

    private static CursorAccessibilityService activeInstance;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        activeInstance = this;
    }

    @Override
    public void onDestroy() {
        if (activeInstance == this) {
            activeInstance = null;
        }
        super.onDestroy();
    }

    public static boolean isReady() {
        return activeInstance != null;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Not used - this service only dispatches gestures, it doesn't react to events.
    }

    @Override
    public void onInterrupt() {
    }

    /** Performs a single tap (left click) at the given screen coordinates. */
    public static void performClick(float x, float y) {
        if (activeInstance == null) return;
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(path, 0, 50);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(stroke)
                .build();
        activeInstance.dispatchGesture(gesture, null, null);
    }

    /**
     * Performs a long-press at the given screen coordinates - used as the
     * closest touch-based equivalent to a "right click".
     */
    public static void performLongPress(float x, float y) {
        if (activeInstance == null) return;
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(path, 0, 500);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(stroke)
                .build();
        activeInstance.dispatchGesture(gesture, null, null);
    }
}
