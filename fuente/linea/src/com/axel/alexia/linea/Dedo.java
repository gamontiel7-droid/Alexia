package com.axel.alexia.linea;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.view.accessibility.AccessibilityEvent;

/** Arrastra despacio la linea de en medio, como lo haria un dedo. No pide ver nada de la pantalla. */
public final class Dedo extends AccessibilityService {
    static volatile Dedo actual;
    @Override protected void onServiceConnected() { actual = this; }
    @Override public boolean onUnbind(android.content.Intent i) { actual = null; return false; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }

    void arrastrar(int x1, int x2, int y) {
        Path p = new Path();
        p.moveTo(x1, y);
        p.lineTo(x2, y);
        // Despacio: si fuera rapido, Android lo toma como cerrar una de las dos mitades.
        long ms = Math.max(900, Math.min(8000, Math.abs(x2 - x1) * 8L));
        dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p, 0, ms)).build(), null, null);
    }
}
