package com.tumar.musicapp;

import android.Manifest;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.util.ArrayList;

public class MainActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 101;

    private TextView txtSongName;
    private ListView listOnline, listOffline;
    private Button btnPlay, btnPause, btnNext, btnDownload;
    private EditText editUrl;

    // Demo Songs
    private final ArrayList<String> onlineSongTitles = new ArrayList<>();
    private final ArrayList<String> onlineSongUrls = new ArrayList<>();
    private int currentOnlineIndex = 0;

    // Offline Songs
    private final ArrayList<String> offlineSongTitles = new ArrayList<>();
    private final ArrayList<String> offlineSongPaths = new ArrayList<>();
    private ArrayAdapter<String> offlineAdapter;

    private final BroadcastReceiver downloadCompleteReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            long downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
            if (downloadId != -1) {
                Toast.makeText(context, "Download Finished! Saved to /Music/MusicApp/", Toast.LENGTH_SHORT).show();
                loadOfflineMusic();
            }
        }
    };

    private final BroadcastReceiver musicServiceReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String title = intent.getStringExtra("SONG_TITLE");
            if (title != null) {
                txtSongName.setText("Playing: " + title);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        checkAndRequestPermissions();
        setupOnlineSongs();
        loadOfflineMusic();
        setupListeners();
    }

    private void initViews() {
        txtSongName = findViewById(R.id.txtSongName);
        listOnline = findViewById(R.id.listOnline);
        listOffline = findViewById(R.id.listOffline);
        btnPlay = findViewById(R.id.btnPlay);
        btnPause = findViewById(R.id.btnPause);
        btnNext = findViewById(R.id.btnNext);
        editUrl = findViewById(R.id.editUrl);
        btnDownload = findViewById(R.id.btnDownload);
    }

    private void setupOnlineSongs() {
        onlineSongTitles.add("Demo 1: SoundHelix Song 1 (Pop/Rock)");
        onlineSongUrls.add("https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3");

        onlineSongTitles.add("Demo 2: SoundHelix Song 2 (Chill Groove)");
        onlineSongUrls.add("https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3");

        ArrayAdapter<String> onlineAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                onlineSongTitles
        );
        listOnline.setAdapter(onlineAdapter);
        editUrl.setText(onlineSongUrls.get(0));
    }

    private void setupListeners() {
        listOnline.setOnItemClickListener((parent, view, position, id) -> {
            currentOnlineIndex = position;
            String songTitle = onlineSongTitles.get(position);
            String songUrl = onlineSongUrls.get(position);
            startMusicService(songUrl, songTitle, MusicService.ACTION_PLAY);
            txtSongName.setText("Playing: " + songTitle);
        });

        listOffline.setOnItemClickListener((parent, view, position, id) -> {
            if (position < offlineSongPaths.size()) {
                String songTitle = offlineSongTitles.get(position);
                String filePath = offlineSongPaths.get(position);
                startMusicService(filePath, songTitle, MusicService.ACTION_PLAY);
                txtSongName.setText("Playing (Offline): " + songTitle);
            }
        });

        btnPlay.setOnClickListener(v -> {
            if (!onlineSongUrls.isEmpty()) {
                String currentTitle = onlineSongTitles.get(currentOnlineIndex);
                String currentUrl = onlineSongUrls.get(currentOnlineIndex);
                startMusicService(currentUrl, currentTitle, MusicService.ACTION_PLAY);
                txtSongName.setText("Playing: " + currentTitle);
            }
        });

        btnPause.setOnClickListener(v -> {
            startMusicService("", "", MusicService.ACTION_PAUSE);
            txtSongName.setText("Paused");
        });

        btnNext.setOnClickListener(v -> {
            if (!onlineSongUrls.isEmpty()) {
                currentOnlineIndex = (currentOnlineIndex + 1) % onlineSongUrls.size();
                String nextTitle = onlineSongTitles.get(currentOnlineIndex);
                String nextUrl = onlineSongUrls.get(currentOnlineIndex);
                startMusicService(nextUrl, nextTitle, MusicService.ACTION_PLAY);
                txtSongName.setText("Playing: " + nextTitle);
            }
        });

        btnDownload.setOnClickListener(v -> {
            String downloadUrl = editUrl.getText().toString().trim();
            if (downloadUrl.isEmpty()) {
                Toast.makeText(MainActivity.this, "Please enter a valid MP3 URL", Toast.LENGTH_SHORT).show();
                return;
            }
            downloadMp3File(downloadUrl);
        });
    }

    private void startMusicService(String songPathOrUrl, String songTitle, String action) {
        Intent serviceIntent = new Intent(this, MusicService.class);
        serviceIntent.setAction(action);
        serviceIntent.putExtra("SONG_URL", songPathOrUrl);
        serviceIntent.putExtra("SONG_TITLE", songTitle);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent);
        } else {
            startService(serviceIntent);
        }
    }

    private void downloadMp3File(String url) {
        try {
            Uri uri = Uri.parse(url);
            String fileName = "Song_" + System.currentTimeMillis() + ".mp3";

            String lastPath = uri.getLastPathSegment();
            if (lastPath != null && lastPath.endsWith(".mp3")) {
                fileName = lastPath;
            }

            DownloadManager.Request request = new DownloadManager.Request(uri);
            request.setTitle("Downloading: " + fileName);
            request.setDescription("Saving to /Music/MusicApp/");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_MUSIC, "MusicApp/" + fileName);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(true);

            DownloadManager downloadManager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            if (downloadManager != null) {
                downloadManager.enqueue(request);
                Toast.makeText(this, "Download started! Check notification bar.", Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Download error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    public void loadOfflineMusic() {
        offlineSongTitles.clear();
        offlineSongPaths.clear();

        File musicDir = new File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                "MusicApp"
        );

        if (!musicDir.exists()) {
            musicDir.mkdirs();
        }

        File[] files = musicDir.listFiles();
        if (files != null && files.length > 0) {
            for (File file : files) {
                if (file.isFile() && file.getName().toLowerCase().endsWith(".mp3")) {
                    offlineSongTitles.add(file.getName());
                    offlineSongPaths.add(file.getAbsolutePath());
                }
            }
        }

        if (offlineSongTitles.isEmpty()) {
            offlineSongTitles.add("No offline MP3 files in /Music/MusicApp/");
        }

        if (offlineAdapter == null) {
            offlineAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, offlineSongTitles);
            listOffline.setAdapter(offlineAdapter);
        } else {
            offlineAdapter.notifyDataSetChanged();
        }
    }

    private void checkAndRequestPermissions() {
        ArrayList<String> permissions = new ArrayList<>();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.POST_NOTIFICATIONS);
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.READ_MEDIA_AUDIO);
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            }
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                    permissions.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
                }
            }
        }

        if (!permissions.isEmpty()) {
            ActivityCompat.requestPermissions(
                    this,
                    permissions.toArray(new String[0]),
                    PERMISSION_REQUEST_CODE
            );
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            loadOfflineMusic();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(downloadCompleteReceiver, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), Context.RECEIVER_EXPORTED);
            registerReceiver(musicServiceReceiver, new IntentFilter("com.tumar.musicapp.MUSIC_UPDATE"), Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(downloadCompleteReceiver, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));
            registerReceiver(musicServiceReceiver, new IntentFilter("com.tumar.musicapp.MUSIC_UPDATE"));
        }
        loadOfflineMusic();
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            unregisterReceiver(downloadCompleteReceiver);
            unregisterReceiver(musicServiceReceiver);
        } catch (Exception ignored) {}
    }
}
