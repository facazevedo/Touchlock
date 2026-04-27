package com.fredware.touchlock;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

public class OverlayService extends Service {
    public static final String ACTION_START = "com.fredware.touchlock.action.START";
    public static final String ACTION_UNLOCK = "com.fredware.touchlock.action.UNLOCK";
    public static final String ACTION_STOP = "com.fredware.touchlock.action.STOP";

    private static final int NOTIFICATION_ID = 4201;
    private static final String CHANNEL_ID = "overlay_control";

    private WindowManager windowManager;
    private View floatingButton;
    private View touchLockView;
    private View trashTarget;
    private Handler handler;

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        handler = new Handler(Looper.getMainLooper());
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startOverlayForeground();

        String action = intent != null ? intent.getAction() : null;
        if (ACTION_UNLOCK.equals(action)) {
            unlockTouches(true);
            return START_STICKY;
        }
        if (ACTION_STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }

        showFloatingButton();
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        unlockTouches(false);
        removeView(floatingButton);
        removeView(trashTarget);
        floatingButton = null;
        trashTarget = null;
        super.onDestroy();
    }

    private void showFloatingButton() {
        if (floatingButton != null) {
            return;
        }

        TextView button = new TextView(this);
        button.setBackgroundResource(R.drawable.floating_button_bg);
        button.setContentDescription("TouchLock floating lock button");
        button.setElevation(dp(8));

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                dp(56),
                dp(56),
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = dp(16);
        params.y = dp(160);

        button.setOnTouchListener(new DragToMoveTouchListener(params));
        floatingButton = button;
        windowManager.addView(floatingButton, params);
    }

    private void lockTouches() {
        if (touchLockView != null) {
            return;
        }

        hideTrashTarget();
        removeView(floatingButton);
        floatingButton = null;

        TouchLockView view = new TouchLockView(this);
        view.setFocusable(true);
        view.setFocusableInTouchMode(true);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayType(),
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_FULLSCREEN
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.START;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.setFitInsetsTypes(0);
        }
        params.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
        view.setSystemUiVisibility(params.systemUiVisibility);
        view.setOnSystemUiVisibilityChangeListener(visibility ->
                view.setSystemUiVisibility(params.systemUiVisibility));
        touchLockView = view;
        windowManager.addView(touchLockView, params);
        touchLockView.requestFocus();
    }

    private void unlockTouches() {
        unlockTouches(true);
    }

    private void unlockTouches(boolean restoreButton) {
        removeView(touchLockView);
        touchLockView = null;
        if (restoreButton) {
            showFloatingButton();
        }
    }

    private void removeView(View view) {
        if (view == null || view.getWindowToken() == null) {
            return;
        }
        try {
            windowManager.removeView(view);
        } catch (IllegalArgumentException ignored) {
            // WindowManager can report a stale token during rapid service shutdown.
        }
    }

    private void showTrashTarget() {
        if (trashTarget != null) {
            return;
        }

        FrameLayout container = new FrameLayout(this);
        container.setBackgroundColor(0xCC111111);

        TextView icon = new TextView(this);
        icon.setText("X");
        icon.setTextColor(0xFFFFFFFF);
        icon.setTextSize(30);
        icon.setGravity(Gravity.CENTER);
        icon.setBackgroundResource(R.drawable.trash_target_bg);

        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(dp(72), dp(72));
        iconParams.gravity = Gravity.CENTER;
        container.addView(icon, iconParams);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                dp(132),
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.BOTTOM | Gravity.START;
        trashTarget = container;
        windowManager.addView(trashTarget, params);
    }

    private void hideTrashTarget() {
        removeView(trashTarget);
        trashTarget = null;
    }

    private boolean isOverTrashTarget(float rawY) {
        return rawY >= getResources().getDisplayMetrics().heightPixels - dp(160);
    }

    private void shutdownFromTrash() {
        unlockTouches(false);
        hideTrashTarget();
        removeView(floatingButton);
        floatingButton = null;
        stopSelf();
    }

    private int overlayType() {
        return WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
    }

    private Notification buildNotification() {
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                MainActivity.launchIntent(this),
                PendingIntent.FLAG_UPDATE_CURRENT | immutableFlag()
        );
        PendingIntent unlockIntent = PendingIntent.getService(
                this,
                1,
                new Intent(this, OverlayService.class).setAction(ACTION_UNLOCK),
                PendingIntent.FLAG_UPDATE_CURRENT | immutableFlag()
        );
        PendingIntent stopIntent = PendingIntent.getService(
                this,
                2,
                new Intent(this, OverlayService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | immutableFlag()
        );

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        return builder
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(R.string.notification_title))
                .setContentText(getString(R.string.notification_text))
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .addAction(R.drawable.ic_notification, "Unlock", unlockIntent)
                .addAction(R.drawable.ic_notification, "Stop", stopIntent)
                .build();
    }

    private void startOverlayForeground() {
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            );
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private int immutableFlag() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
        );
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(channel);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class DragToMoveTouchListener implements View.OnTouchListener {
        private final WindowManager.LayoutParams params;
        private final int touchSlop;
        private int startX;
        private int startY;
        private float touchStartX;
        private float touchStartY;
        private boolean dragging;

        DragToMoveTouchListener(WindowManager.LayoutParams params) {
            this.params = params;
            this.touchSlop = ViewConfiguration.get(OverlayService.this).getScaledTouchSlop();
        }

        @Override
        public boolean onTouch(View view, MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startX = params.x;
                    startY = params.y;
                    touchStartX = event.getRawX();
                    touchStartY = event.getRawY();
                    dragging = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    int dx = Math.round(event.getRawX() - touchStartX);
                    int dy = Math.round(event.getRawY() - touchStartY);
                    if (!dragging && Math.hypot(dx, dy) > touchSlop) {
                        dragging = true;
                        showTrashTarget();
                    }
                    if (dragging) {
                        params.x = startX + dx;
                        params.y = startY + dy;
                        windowManager.updateViewLayout(view, params);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (dragging && isOverTrashTarget(event.getRawY())) {
                        shutdownFromTrash();
                    } else if (!dragging) {
                        lockTouches();
                    } else {
                        hideTrashTarget();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    hideTrashTarget();
                    return true;
                default:
                    return false;
            }
        }
    }

    private final class TouchLockView extends View {
        private float downX;
        private float downY;
        private long downTime;
        private long lastTapUpTime;
        private boolean longPressArmed;
        private boolean movedTooFar;
        private final Runnable longPressDismiss = this::dismiss;

        TouchLockView(Context context) {
            super(context);
            setBackgroundColor(0x01000000);
            setClickable(true);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downY = event.getY();
                    downTime = event.getEventTime();
                    longPressArmed = true;
                    movedTooFar = false;
                    handler.postDelayed(longPressDismiss, ViewConfiguration.getLongPressTimeout());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (longPressArmed && distance(event.getX(), event.getY(), downX, downY) > dp(24)) {
                        longPressArmed = false;
                        movedTooFar = true;
                        handler.removeCallbacks(longPressDismiss);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    longPressArmed = false;
                    handler.removeCallbacks(longPressDismiss);
                    if (isShortTap(event)) {
                        long tapUpTime = event.getEventTime();
                        if (tapUpTime - lastTapUpTime <= ViewConfiguration.getDoubleTapTimeout()) {
                            lastTapUpTime = 0;
                            dismiss();
                        } else {
                            lastTapUpTime = tapUpTime;
                        }
                    } else {
                        lastTapUpTime = 0;
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    longPressArmed = false;
                    handler.removeCallbacks(longPressDismiss);
                    lastTapUpTime = 0;
                    return true;
                default:
                    return false;
            }
        }

        private float distance(float x1, float y1, float x2, float y2) {
            return (float) Math.hypot(x1 - x2, y1 - y2);
        }

        private boolean isShortTap(MotionEvent event) {
            return !movedTooFar
                    && distance(event.getX(), event.getY(), downX, downY) <= dp(24)
                    && event.getEventTime() - downTime < ViewConfiguration.getLongPressTimeout();
        }

        private void dismiss() {
            handler.removeCallbacks(longPressDismiss);
            unlockTouches();
        }
    }
}
