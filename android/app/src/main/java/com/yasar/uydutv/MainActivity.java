package com.yasar.uydutv;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    static {
        System.loadLibrary("uydutv");
    }

    private static native String openTuner(int fd, int vid, int pid, String directory);
    private static native boolean tune(int frequency, int symbolRate, boolean horizontal);
    private static native byte[] scan(int seconds);
    private static native void setChannel(int service, int pmt, int video, int audio);

    private static final String ACTION_USB = "com.yasar.uydutv.USB_PERMISSION";
    private static final int VENDOR_ID = 0x048D;
    private static final int PRODUCT_ID = 0xF036;

    // Aramanin basladigi frekans (ATV, yatay)
    private static final int START_FREQUENCY = 12207;
    private static final int START_SYMBOL_RATE = 27500;

    // Uygulama acik kaldikca baglanti da acik kalmali
    private static UsbDeviceConnection connection;

    private UsbManager usbManager;
    private TextView status;
    private Button scanButton;
    // Tuner isleri sirayla tek bir is parcaciginda yapilir
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile boolean scanning;
    private volatile boolean stopRequested;
    private int playRequest;
    private LinearLayout channelList;
    private ExoPlayer player;
    private boolean ready;
    private LinearLayout root;
    private ScrollView scroll;
    private boolean fullScreen;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                start();
            } else {
                status.setText("USB izni verilmedi.");
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        usbManager = (UsbManager) getSystemService(Context.USB_SERVICE);

        // Tabletin cozemedigi MP2 sesini FFmpeg cozucusu cozer
        DefaultRenderersFactory renderers = new DefaultRenderersFactory(this)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON);
        player = new ExoPlayer.Builder(this, renderers).build();
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(PlaybackException error) {
                status.setText("Oynatma hatası: " + error.getErrorCodeName());
            }
        });
        PlayerView playerView = new PlayerView(this);
        playerView.setPlayer(player);
        playerView.setUseController(false);
        // Goruntuye dokununca tam ekran, tekrar dokununca liste
        playerView.setOnClickListener(v -> setFullScreen(!fullScreen));

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(40, 20, 40, 40);

        Button button = new Button(this);
        button.setText("Tuner'ı Hazırla");
        button.setOnClickListener(v -> start());

        scanButton = new Button(this);
        scanButton.setText("Tüm Kanalları Ara");
        scanButton.setOnClickListener(v -> {
            if (scanning) {
                stopRequested = true;
                status.setText("Durduruluyor...");
            } else {
                scanAll();
            }
        });

        status = new TextView(this);
        status.setTextSize(16);
        status.setText("Tuner'ı takıp düğmeye bas.");

        channelList = new LinearLayout(this);
        channelList.setOrientation(LinearLayout.VERTICAL);

        controls.addView(button);
        controls.addView(scanButton);
        controls.addView(status);
        controls.addView(channelList);

        scroll = new ScrollView(this);
        scroll.addView(controls);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, 80, 0, 0);
        root.addView(playerView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        showChannels();

        IntentFilter filter = new IntentFilter(ACTION_USB);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(receiver, filter);
        }
    }

    private void start() {
        if (connection != null) {
            status.setText("Tuner zaten açıldı. Tekrar denemek için uygulamayı tamamen kapat.");
            return;
        }

        UsbDevice tuner = null;
        for (UsbDevice device : usbManager.getDeviceList().values()) {
            if (device.getVendorId() == VENDOR_ID && device.getProductId() == PRODUCT_ID) {
                tuner = device;
            }
        }

        if (tuner == null) {
            status.setText("Tuner görünmüyor. 12V adaptörü ve OTG'yi kontrol et.");
            return;
        }

        if (!usbManager.hasPermission(tuner)) {
            Intent intent = new Intent(ACTION_USB).setPackage(getPackageName());
            int flags = Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
            usbManager.requestPermission(tuner,
                    PendingIntent.getBroadcast(this, 0, intent, flags));
            status.setText("İzin isteniyor...");
            return;
        }

        try {
            copyFirmware("hiremco-it9303.fw");
            copyFirmware("hiremco-avl62x1.fw");
        } catch (IOException e) {
            status.setText("Firmware kopyalanamadı: " + e.getMessage());
            return;
        }

        connection = usbManager.openDevice(tuner);
        if (connection == null) {
            status.setText("Tuner açılamadı.");
            return;
        }

        status.setText("Tuner hazırlanıyor, bekle...");
        int fd = connection.getFileDescriptor();
        String directory = getFilesDir().getAbsolutePath();

        new Thread(() -> {
            String result = openTuner(fd, VENDOR_ID, PRODUCT_ID, directory);
            runOnUiThread(() -> {
                ready = result.contains("TUNER HAZIR");
                status.setText(ready
                        ? "TUNER HAZIR! Kanala bas ya da 'Tüm Kanalları Ara'."
                        : result);
            });
        }).start();
    }

    private void scanAll() {
        if (!ready) {
            status.setText("Önce 'Tuner'ı Hazırla' düğmesine bas ve bitmesini bekle.");
            return;
        }

        scanning = true;
        stopRequested = false;
        playRequest++;
        player.stop();
        scanButton.setText("Aramayı Durdur");
        status.setText("Frekans listesi okunuyor, 20 saniye bekle...");

        worker.execute(() -> {
            // anahtar: servis ve isim, ayni kanal iki kez eklenmesin
            Map<String, String> found = new LinkedHashMap<>();
            Map<Integer, Integer> transponders = new LinkedHashMap<>();

            if (!tune(START_FREQUENCY, START_SYMBOL_RATE, true)) {
                finishScan(found, "Sinyal yok. Çanak kablosunu kontrol et.");
                return;
            }
            readScan(scan(15), START_FREQUENCY, START_SYMBOL_RATE, found, transponders);
            transponders.remove(START_FREQUENCY);

            int total = transponders.size();
            if (total == 0) {
                finishScan(found, "Frekans listesi okunamadı, sadece ilk frekans tarandı.");
                return;
            }

            int index = 0;
            for (Map.Entry<Integer, Integer> tp : transponders.entrySet()) {
                if (stopRequested) {
                    break;
                }
                index++;
                int frequency = tp.getKey();
                int symbolRate = tp.getValue();
                String progress = "Aranıyor " + index + "/" + total
                        + " (" + frequency + " H), " + found.size() + " kanal";
                runOnUiThread(() -> status.setText(progress));

                if (tune(frequency, symbolRate, true)) {
                    readScan(scan(4), frequency, symbolRate, found, null);
                }
            }
            finishScan(found, null);
        });
    }

    // Arama sonucunu okur; sadece yatay (H) frekanslar alinir
    private void readScan(byte[] data, int frequency, int symbolRate,
            Map<String, String> found, Map<Integer, Integer> transponders) {
        for (String line : new String(data, StandardCharsets.UTF_8).split("\n")) {
            String[] part = line.split("\\|", 6);
            if (part.length == 4 && part[0].equals("T")) {
                if (transponders != null && part[3].equals("H")) {
                    transponders.put(Integer.parseInt(part[1]), Integer.parseInt(part[2]));
                }
            } else if (part.length == 6 && part[0].equals("C")) {
                String name = part[5].isEmpty() ? "Kanal " + part[1] : part[5];
                // frekans|sembol|servis|pmt|video|ses|isim
                found.put(part[1] + "|" + name, frequency + "|" + symbolRate + "|"
                        + part[1] + "|" + part[2] + "|" + part[3] + "|" + part[4]
                        + "|" + name);
            }
        }
    }

    private void finishScan(Map<String, String> found, String message) {
        List<String> lines = new ArrayList<>(found.values());
        Collator collator = Collator.getInstance(new Locale("tr", "TR"));
        lines.sort((a, b) -> collator.compare(
                a.substring(a.lastIndexOf('|') + 1),
                b.substring(b.lastIndexOf('|') + 1)));

        runOnUiThread(() -> {
            scanning = false;
            scanButton.setText("Tüm Kanalları Ara");
            if (!lines.isEmpty()) {
                preferences().edit()
                        .putString("channels", String.join("\n", lines))
                        .apply();
                showChannels();
            }
            if (message != null) {
                status.setText(message);
            }
        });
    }

    private SharedPreferences preferences() {
        return getSharedPreferences("uydutv", Context.MODE_PRIVATE);
    }

    // Kayitli kanal listesini gosterir
    private void showChannels() {
        channelList.removeAllViews();
        int count = 0;
        for (String line : preferences().getString("channels", "").split("\n")) {
            String[] part = line.split("\\|", 7);
            if (part.length < 7) {
                continue;
            }
            int frequency = Integer.parseInt(part[0]);
            int symbolRate = Integer.parseInt(part[1]);
            int service = Integer.parseInt(part[2]);
            int pmt = Integer.parseInt(part[3]);
            int video = Integer.parseInt(part[4]);
            int audio = Integer.parseInt(part[5]);
            String name = part[6];

            Button button = new Button(this);
            button.setText(name);
            button.setOnClickListener(v ->
                    play(name, frequency, symbolRate, service, pmt, video, audio));
            channelList.addView(button);
            count++;
        }
        if (count > 0) {
            status.setText(count + " kanal. İzlemek için birine bas.");
        }
    }

    private void play(String name, int frequency, int symbolRate,
            int service, int pmt, int video, int audio) {
        if (!ready) {
            status.setText("Önce 'Tuner'ı Hazırla' düğmesine bas ve bitmesini bekle.");
            return;
        }
        if (scanning) {
            status.setText("Arama sürüyor. Bitmesini bekle ya da durdur.");
            return;
        }

        int request = ++playRequest;
        player.stop();
        status.setText("Açılıyor: " + name);

        worker.execute(() -> {
            boolean locked = tune(frequency, symbolRate, true);
            if (locked) {
                setChannel(service, pmt, video, audio);
            }
            runOnUiThread(() -> {
                // bu arada baska kanala basildiysa vazgec
                if (request != playRequest) {
                    return;
                }
                if (!locked) {
                    status.setText("Sinyal yok: " + name);
                    return;
                }
                player.setMediaItem(new MediaItem.Builder()
                        .setUri("udp://127.0.0.1:5560")
                        .setMimeType(MimeTypes.VIDEO_MP2T)
                        .build());
                player.prepare();
                player.play();
                status.setText(name);
            });
        });
    }

    private void setFullScreen(boolean full) {
        fullScreen = full;
        scroll.setVisibility(full ? View.GONE : View.VISIBLE);
        root.setPadding(0, full ? 0 : 80, 0, 0);
        root.setBackgroundColor(full ? Color.BLACK : Color.TRANSPARENT);

        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController bars = getWindow().getInsetsController();
            if (full) {
                bars.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                bars.hide(WindowInsets.Type.systemBars());
            } else {
                bars.show(WindowInsets.Type.systemBars());
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(full
                    ? View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    : View.SYSTEM_UI_FLAG_VISIBLE);
        }
    }

    @Override
    public void onBackPressed() {
        if (fullScreen) {
            setFullScreen(false);
        } else {
            super.onBackPressed();
        }
    }

    private void copyFirmware(String name) throws IOException {
        File folder = new File(getFilesDir(), "firmware");
        folder.mkdirs();
        try (InputStream in = getAssets().open(name);
             OutputStream out = new FileOutputStream(new File(folder, name))) {
            byte[] buffer = new byte[4096];
            int length;
            while ((length = in.read(buffer)) > 0) {
                out.write(buffer, 0, length);
            }
        }
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(receiver);
        stopRequested = true;
        worker.shutdown();
        player.release();
        super.onDestroy();
    }
}
