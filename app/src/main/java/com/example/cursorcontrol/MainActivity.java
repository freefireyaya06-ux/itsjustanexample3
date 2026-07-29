package com.example.cursorcontrol;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private StorageManager storage;

    private TextView tvToggleStatus;
    private TextView btnToggle;
    private ImageView ivCursorPreview;
    private SeekBar sbSpeed, sbSize;
    private TextView tvSpeedValue, tvSizeValue;
    private TextView tvPermissionStatus;

    private ActivityResultLauncher<String[]> filePickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        storage = new StorageManager(this);

        tvToggleStatus = findViewById(R.id.tvToggleStatus);
        btnToggle = findViewById(R.id.btnToggle);
        ivCursorPreview = findViewById(R.id.ivCursorPreview);
        sbSpeed = findViewById(R.id.sbSpeed);
        sbSize = findViewById(R.id.sbSize);
        tvSpeedValue = findViewById(R.id.tvSpeedValue);
        tvSizeValue = findViewById(R.id.tvSizeValue);
        tvPermissionStatus = findViewById(R.id.tvPermissionStatus);

        filePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri == null) return;
                    try {
                        getContentResolver().takePersistableUriPermission(
                                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (SecurityException ignored) {
                    }
                    storage.setCursorImageUri(uri.toString());
                    ivCursorPreview.setImageURI(uri);
                });

        findViewById(R.id.btnUploadCursor).setOnClickListener(v ->
                filePickerLauncher.launch(new String[]{"image/*"}));

        findViewById(R.id.btnResetCursor).setOnClickListener(v -> {
            storage.clearCursorImageUri();
            ivCursorPreview.setImageResource(R.drawable.default_cursor);
        });

        btnToggle.setOnClickListener(v -> onToggleClicked());

        sbSpeed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int clamped = Math.max(50, progress);
                tvSpeedValue.setText(clamped + "%");
                if (fromUser) storage.setSpeedPercent(clamped);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        sbSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int clamped = Math.max(16, progress);
                tvSizeValue.setText(clamped + "dp");
                if (fromUser) storage.setSizeDp(clamped);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        loadCurrentSettings();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateToggleUi();
        updatePermissionStatusText();
    }

    private void loadCurrentSettings() {
        String uriString = storage.getCursorImageUri();
        if (uriString != null) {
            try {
                ivCursorPreview.setImageURI(Uri.parse(uriString));
            } catch (Exception e) {
                ivCursorPreview.setImageResource(R.drawable.default_cursor);
            }
        }
        int speed = storage.getSpeedPercent();
        sbSpeed.setProgress(speed);
        tvSpeedValue.setText(speed + "%");

        int size = storage.getSizeDp();
        sbSize.setProgress(size);
        tvSizeValue.setText(size + "dp");
    }

    private void updateToggleUi() {
        boolean running = CursorOverlayService.isRunning();
        tvToggleStatus.setText(running ? "Cursor is on" : "Cursor is off");
        btnToggle.setText(running ? "ON" : "OFF");
        btnToggle.setBackgroundResource(R.drawable.toggle_circle);
        btnToggle.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        getResources().getColor(running ? R.color.toggleOn : R.color.toggleOff, getTheme())));
    }

    private void updatePermissionStatusText() {
        boolean overlayOk = PermissionHelper.canDrawOverlays(this);
        boolean accessibilityOk = PermissionHelper.isAccessibilityServiceEnabled(this);
        if (overlayOk && accessibilityOk) {
            tvPermissionStatus.setText("Both required permissions are granted.");
        } else {
            StringBuilder sb = new StringBuilder("Missing: ");
            if (!overlayOk) sb.append("Draw over other apps. ");
            if (!accessibilityOk) sb.append("Accessibility service.");
            tvPermissionStatus.setText(sb.toString());
        }
    }

    private void onToggleClicked() {
        if (CursorOverlayService.isRunning()) {
            stopService(new Intent(this, CursorOverlayService.class));
            Toast.makeText(this, "Cursor disabled", Toast.LENGTH_SHORT).show();
            updateToggleUi();
            return;
        }

        if (!PermissionHelper.canDrawOverlays(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Overlay permission needed")
                    .setMessage("Cursor Control needs permission to draw over other apps so the cursor can appear on top of anything.")
                    .setPositiveButton("Open Settings", (d, w) -> PermissionHelper.requestOverlayPermission(this))
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }

        if (!PermissionHelper.isAccessibilityServiceEnabled(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Enable Cursor Control's Accessibility Service")
                    .setMessage("To actually click at the cursor's position in other apps, enable \"Cursor Control\" under Accessibility settings, then come back here.")
                    .setPositiveButton("Open Accessibility Settings", (d, w) -> PermissionHelper.openAccessibilitySettings(this))
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }

        startForegroundService(new Intent(this, CursorOverlayService.class));
        Toast.makeText(this, "Cursor enabled", Toast.LENGTH_SHORT).show();
        btnToggle.postDelayed(this::updateToggleUi, 300);
    }
}
