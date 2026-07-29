package com.example.cursorcontrol;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;

import androidx.annotation.Nullable;

/**
 * Hosts two overlay views:
 *  - the small white "physical mouse" icon, which the user drags like a trackpad
 *  - the actual on-screen cursor, whose position is driven by relative deltas
 *    from the physical icon (scaled by the speed setting), not by the icon's
 *    absolute position - this is what lets the icon stay in a comfortable
 *    spot while the cursor reaches anywhere on screen.
 *
 * Tapping the physical icon fires a click (via CursorAccessibilityService) at
 * the cursor's current position. Two taps within ~180ms fire a long-press
 * (right-click equivalent) instead of two separate clicks.
 */
public class CursorOverlayService extends Service {

    private static final String CHANNEL_ID = "cursor_overlay_channel";
    private static final int NOTIFICATION_ID = 2;
    private static final long DOUBLE_TAP_WINDOW_MS = 180;

    private static volatile boolean running = false;

    public static boolean isRunning() {
        return running;
    }

    private WindowManager windowManager;
    private StorageManager storage;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private View mouseIconView;
    private WindowManager.LayoutParams mouseIconParams;

    private ImageView cursorView;
    private WindowManager.LayoutParams cursorParams;

    private int screenWidth, screenHeight;
    private float speedMultiplier = 2.0f; // e.g. 200% -> 2.0
    private int cursorSizePx;

    private long lastTapTime = 0;
    private boolean pendingSingleTap = false;
    private final Runnable singleTapRunnable = this::fireLeftClick;

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        storage = new StorageManager(this);

        DisplayMetrics metrics = getResources().getDisplayMetrics();
        screenWidth = metrics.widthPixels;
        screenHeight = metrics.heightPixels;

        speedMultiplier = storage.getSpeedPercent() / 100f;
        cursorSizePx = dpToPx(storage.getSizeDp());

        startForegroundWithNotification();
        addCursorView();
        addMouseIconView();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        handler.removeCallbacks(singleTapRunnable);
        if (mouseIconView != null) {
            try {
                windowManager.removeView(mouseIconView);
            } catch (Exception ignored) {
            }
        }
        if (cursorView != null) {
            try {
                windowManager.removeView(cursorView);
            } catch (Exception ignored) {
            }
        }
        super.onDestroy();
    }

    private void startForegroundWithNotification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Cursor Overlay", NotificationManager.IMPORTANCE_MIN);
        nm.createNotificationChannel(channel);

        Notification notification = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Cursor Control")
                .setContentText("Cursor overlay is running")
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setOngoing(true)
                .build();
        startForeground(NOTIFICATION_ID, notification);
    }

    // ---------------- Cursor (the actual pointer on screen) ----------------

    private void addCursorView() {
        cursorView = new ImageView(this);
        String customUri = storage.getCursorImageUri();
        if (customUri != null) {
            try {
                cursorView.setImageURI(Uri.parse(customUri));
            } catch (Exception e) {
                cursorView.setImageResource(R.drawable.default_cursor);
            }
        } else {
            cursorView.setImageResource(R.drawable.default_cursor);
        }

        cursorParams = new WindowManager.LayoutParams(
                cursorSizePx, cursorSizePx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        cursorParams.gravity = Gravity.TOP | Gravity.START;
        // Start roughly centered.
        cursorParams.x = screenWidth / 2;
        cursorParams.y = screenHeight / 2;

        windowManager.addView(cursorView, cursorParams);
    }

    private void moveCursorBy(float dx, float dy) {
        cursorParams.x = clamp((int) (cursorParams.x + dx * speedMultiplier), 0, screenWidth - cursorSizePx);
        cursorParams.y = clamp((int) (cursorParams.y + dy * speedMultiplier), 0, screenHeight - cursorSizePx);
        windowManager.updateViewLayout(cursorView, cursorParams);
    }

    private float cursorCenterX() {
        return cursorParams.x + cursorSizePx / 2f;
    }

    private float cursorCenterY() {
        return cursorParams.y + cursorSizePx / 2f;
    }

    // ---------------- Physical mouse icon (draggable trackpad surface) ----------------

    private void addMouseIconView() {
        mouseIconView = new View(this);
        mouseIconView.setBackgroundResource(R.drawable.mouse_icon_shape);

        int iconSizePx = dpToPx(40);
        mouseIconParams = new WindowManager.LayoutParams(
                iconSizePx, iconSizePx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        mouseIconParams.gravity = Gravity.TOP | Gravity.START;
        mouseIconParams.x = 40;
        mouseIconParams.y = screenHeight - 300;

        final int iconSize = iconSizePx;

        mouseIconView.setOnTouchListener(new View.OnTouchListener() {
            private float lastRawX, lastRawY;
            private boolean moved = false;
            private static final int TAP_THRESHOLD = 14;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        lastRawX = event.getRawX();
                        lastRawY = event.getRawY();
                        moved = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - lastRawX;
                        float dy = event.getRawY() - lastRawY;
                        if (Math.abs(dx) > TAP_THRESHOLD || Math.abs(dy) > TAP_THRESHOLD) {
                            moved = true;
                        }
                        // Move the icon itself (clamped to screen).
                        mouseIconParams.x = clamp((int) (mouseIconParams.x + dx), 0, screenWidth - iconSize);
                        mouseIconParams.y = clamp((int) (mouseIconParams.y + dy), 0, screenHeight - iconSize);
                        windowManager.updateViewLayout(mouseIconView, mouseIconParams);

                        // Move the cursor by the same raw delta, scaled by speed.
                        moveCursorBy(dx, dy);

                        lastRawX = event.getRawX();
                        lastRawY = event.getRawY();
                        return true;

                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (!moved) {
                            handleTap();
                        }
                        return true;
                }
                return false;
            }
        });

        windowManager.addView(mouseIconView, mouseIconParams);
    }

    // ---------------- Tap / double-tap-for-right-click logic ----------------

    private void handleTap() {
        long now = System.currentTimeMillis();
        if (pendingSingleTap && (now - lastTapTime) <= DOUBLE_TAP_WINDOW_MS) {
            // Second tap arrived in time -> cancel the pending left click, fire right-click instead.
            handler.removeCallbacks(singleTapRunnable);
            pendingSingleTap = false;
            fireRightClick();
        } else {
            // First tap -> wait to see if a second tap follows.
            pendingSingleTap = true;
            lastTapTime = now;
            handler.postDelayed(singleTapRunnable, DOUBLE_TAP_WINDOW_MS);
        }
    }

    private void fireLeftClick() {
        pendingSingleTap = false;
        CursorAccessibilityService.performClick(cursorCenterX(), cursorCenterY());
    }

    private void fireRightClick() {
        CursorAccessibilityService.performLongPress(cursorCenterX(), cursorCenterY());
    }

    // ---------------- Helpers ----------------

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}
