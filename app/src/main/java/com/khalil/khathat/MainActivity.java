package com.khalil.khathat;

import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.yausername.ffmpeg.FFmpeg;
import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLRequest;

import java.io.File;

public class MainActivity extends AppCompatActivity {
    private EditText etUrl;
    private RadioButton rbVideo;
    private Button btnDownload;
    private ProgressBar progressBar;
    private TextView tvLog;
    private boolean initialized = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etUrl = findViewById(R.id.etUrl);
        rbVideo = findViewById(R.id.rbVideo);
        btnDownload = findViewById(R.id.btnDownload);
        progressBar = findViewById(R.id.progressBar);
        tvLog = findViewById(R.id.tvLog);

        new Thread(() -> {
            try {
                YoutubeDL.getInstance().init(getApplicationContext());
                FFmpeg.getInstance().init(getApplicationContext());
                initialized = true;
                runOnUiThread(() -> tvLog.setText("Siap! Mesin yt-dlp + ffmpeg aktif di dalam APK."));
            } catch (Exception e) {
                runOnUiThread(() -> tvLog.setText("Gagal init: " + e.getMessage()));
            }
        }).start();

        Intent intent = getIntent();
        if (Intent.ACTION_SEND.equals(intent.getAction()) && "text/plain".equals(intent.getType())) {
            String shared = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (shared != null) etUrl.setText(shared.trim());
        }

        btnDownload.setOnClickListener(v -> startDownload());
    }

    private void startDownload() {
        if (!initialized) {
            Toast.makeText(this, "Mesin masih memuat, tunggu sebentar...", Toast.LENGTH_SHORT).show();
            return;
        }
        String url = etUrl.getText().toString().trim();
        if (url.isEmpty()) {
            Toast.makeText(this, "Tempel URL terlebih dahulu", Toast.LENGTH_SHORT).show();
            return;
        }

        File outDir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "KHATHAT");
        if (!outDir.exists()) outDir.mkdirs();

        boolean isVideo = rbVideo.isChecked();
        YoutubeDLRequest request = new YoutubeDLRequest(url);
        request.addOption("--no-playlist");
        request.addOption("-o", outDir.getAbsolutePath() + "/%(title).80s.%(ext)s");
        if (isVideo) {
            request.addOption("-f", "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best");
            request.addOption("--merge-output-format", "mp4");
        } else {
            request.addOption("-x");
            request.addOption("--audio-format", "mp3");
        }

        btnDownload.setEnabled(false);
        tvLog.setText("Memulai unduhan...\n");
        progressBar.setProgress(0);

        new Thread(() -> {
            try {
                YoutubeDL.getInstance().execute(request, null, (progress, eta, line) -> {
                    runOnUiThread(() -> {
                        if (progress >= 0) progressBar.setProgress(progress.intValue());
                        tvLog.setText(line);
                    });
                    return null;
                });
                runOnUiThread(() -> {
                    btnDownload.setEnabled(true);
                    tvLog.setText("SELESAI! Tersimpan di: Download/KHATHAT/");
                    Toast.makeText(this, "Unduhan selesai!", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    btnDownload.setEnabled(true);
                    tvLog.setText("Gagal: " + e.getMessage());
                });
            }
        }).start();
    }
}
