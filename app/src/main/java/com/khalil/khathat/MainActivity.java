package com.khalil.khathat;

import android.content.Intent;
import android.net.Uri;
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
import java.io.FileOutputStream;
import java.io.InputStream;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_COOKIES = 1001;

    private EditText etUrl;
    private RadioButton rbVideo;
    private Button btnDownload, btnUpdate, btnCookies;
    private ProgressBar progressBar;
    private TextView tvLog;
    private boolean initialized = false;
    private File cookiesFile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etUrl = findViewById(R.id.etUrl);
        rbVideo = findViewById(R.id.rbVideo);
        btnDownload = findViewById(R.id.btnDownload);
        btnUpdate = findViewById(R.id.btnUpdate);
        btnCookies = findViewById(R.id.btnCookies);
        progressBar = findViewById(R.id.progressBar);
        tvLog = findViewById(R.id.tvLog);

        cookiesFile = new File(getFilesDir(), "cookies.txt");
        if (cookiesFile.exists()) {
            btnCookies.setText("COOKIES AKTIF");
        }

        // Pasang listener lebih dulu supaya tombol selalu merespons
        btnDownload.setOnClickListener(v -> startDownload());
        btnUpdate.setOnClickListener(v -> updateEngine());
        btnCookies.setOnClickListener(v -> pickCookiesFile());

        tvLog.setText("Memuat mesin yt-dlp + ffmpeg...");
        new Thread(() -> {
            try {
                YoutubeDL.getInstance().init(getApplicationContext());
                FFmpeg.getInstance().init(getApplicationContext());
                initialized = true;
                runOnUiThread(() -> tvLog.setText("Siap! Mesin yt-dlp + ffmpeg aktif."
                        + (cookiesFile.exists() ? "\nCookies: AKTIF" : "\nCookies: Belum dipasang")));
            } catch (Exception e) {
                runOnUiThread(() -> tvLog.setText("Gagal init: " + e.getMessage()));
            }
        }).start();

        Intent intent = getIntent();
        if (Intent.ACTION_SEND.equals(intent.getAction()) && "text/plain".equals(intent.getType())) {
            String shared = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (shared != null) etUrl.setText(shared.trim());
        }
    }

    private void pickCookiesFile() {
        tvLog.setText("Membuka pemilih file cookies.txt...");
        Toast.makeText(this, "Membuka pemilih file...", Toast.LENGTH_SHORT).show();
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, REQ_COOKIES);
        } catch (Exception e1) {
            try {
                Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
                fallback.addCategory(Intent.CATEGORY_OPENABLE);
                fallback.setType("*/*");
                startActivityForResult(fallback, REQ_COOKIES);
            } catch (Exception e2) {
                tvLog.setText("Gagal membuka pemilih file: " + e2.getMessage());
                Toast.makeText(this, "Gagal: " + e2.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_COOKIES) {
            if (resultCode != RESULT_OK || data == null || data.getData() == null) {
                tvLog.setText("Pemilihan cookies dibatalkan.");
                return;
            }
            Uri uri = data.getData();
            try (InputStream in = getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(cookiesFile)) {
                byte[] buffer = new byte[4096];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
                btnCookies.setText("COOKIES AKTIF");
                tvLog.setText("Cookies berhasil disimpan!\nUkuran: " + cookiesFile.length() + " byte");
                Toast.makeText(this, "Cookies aktif!", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                tvLog.setText("Gagal memuat cookies: " + e.getMessage());
                Toast.makeText(this, "Gagal memuat cookies", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void updateEngine() {
        tvLog.setText("Memulai update engine yt-dlp...\nMohon tunggu...");
        Toast.makeText(this, "Memperbarui yt-dlp...", Toast.LENGTH_SHORT).show();
        btnUpdate.setEnabled(false);

        new Thread(() -> {
            try {
                if (!initialized) {
                    YoutubeDL.getInstance().init(getApplicationContext());
                    FFmpeg.getInstance().init(getApplicationContext());
                    initialized = true;
                }
                YoutubeDL.UpdateStatus status = YoutubeDL.getInstance()
                        .updateYoutubeDL(getApplicationContext(), YoutubeDL.UpdateChannel._STABLE);
                runOnUiThread(() -> {
                    btnUpdate.setEnabled(true);
                    String msg = (status == YoutubeDL.UpdateStatus.DONE)
                            ? "UPDATE BERHASIL! yt-dlp sudah versi terbaru."
                            : "yt-dlp sudah versi terbaru (status: " + status + ").";
                    tvLog.setText(msg);
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    btnUpdate.setEnabled(true);
                    tvLog.setText("Gagal update engine:\n" + e.getMessage());
                    Toast.makeText(this, "Gagal update: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void startDownload() {
        if (!initialized) {
            Toast.makeText(this, "Mesin masih memuat, tunggu sebentar...", Toast.LENGTH_SHORT).show();
            tvLog.setText("Mesin masih memuat, coba lagi beberapa detik...");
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
        if (cookiesFile.exists()) {
            request.addOption("--cookies", cookiesFile.getAbsolutePath());
        }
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
