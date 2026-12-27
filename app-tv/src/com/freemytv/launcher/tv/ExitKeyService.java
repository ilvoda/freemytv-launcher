package com.freemytv.launcher.tv;

import android.accessibilityservice.AccessibilityService;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

// Makes the remote's Exit button work as Back in every app. On the Elektra
// remote with Galatec firmware, Exit arrives as KEYCODE_INFO. Reads no screen
// content; only this one key is touched.
public class ExitKeyService extends AccessibilityService {
    @Override
    protected boolean onKeyEvent(KeyEvent e) {
        if (e.getKeyCode() != KeyEvent.KEYCODE_INFO) return false;
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0)
            performGlobalAction(GLOBAL_ACTION_BACK);
        return true;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }
}
