package com.yasar.uydutv;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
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

public class MainActivity extends Activity {

    static {
        System.loadLibrary("uydutv");
    }

    private static native String openTuner(int fd, int vid, int pid, String directory);
    private static native boolean tune(int frequency, int symbolRate, boolean horizontal);
    private static native byte[] scan();
    private static native void setChannel(int service, int pmt, int video, int audio);

    private static final String ACTION_USB = "com.yasar.uydutv.USB_PERMISSION";
    private static final int VENDOR_ID = 0x048D;
    private static final int PRODUCT_ID = 0xF036;

    // Uygulama acik kaldikca baglanti da acik kalmali
    private static UsbDeviceConnection connection;

    private UsbManager usbManager;
    private TextView status;
    private Button scanButton;
    private EditText frequencyInput;
    private EditText symbolRateInput;
    private CheckBox horizontalBox;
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

        frequencyInput = numberInput("12207", "Frekans");
        symbolRateInput = numberInput("27500", "Sembol oranı");
        horizontalBox = new CheckBox(this);
        horizontalBox.setText("Yatay (H). İşaretsiz = Dikey (V)");
        horizontalBox.setChecked(true);

        scanButton = new Button(this);
        scanButton.setText("Kanalları Bul");
        scanButton.setOnClickListener(v -> findChannels());

        status = new TextView(this);
        status.setTextSize(16);
        status.setText("Tuner'ı takıp düğmeye bas.");

        channelList = new LinearLayout(this);
        channelList.setOrientation(LinearLayout.VERTICAL);

        controls.addView(button);
        controls.addView(scanButton);
        controls.addView(status);
        controls.addView(channelList);
        controls.addView(label("Frekans (MHz)"));
        controls.addView(frequencyInput);
        controls.addView(label("Sembol oranı"));
        controls.addView(symbolRateInput);
        controls.addView(horizontalBox);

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
                        ? "TUNER HAZIR! Şimdi 'Kanalları Bul'a bas."
                        : result);
            });
        }).start();
    }

    private void findChannels() {
        if (!ready) {
            status.setText("Önce 'Tuner'ı Hazırla' düğmesine bas ve bitmesini bekle.");
            return;
        }

        int frequency;
        int symbolRate;
        try {
            frequency = Integer.parseInt(frequencyInput.getText().toString().trim());
            symbolRate = Integer.parseInt(symbolRateInput.getText().toString().trim());
        } catch (NumberFormatException e) {
            status.setText("Frekans ve sembol oranını sayı olarak yaz.");
            return;
        }
        boolean horizontal = horizontalBox.isChecked();

        player.stop();
        channelList.removeAllViews();
        scanButton.setEnabled(false);
        status.setText("Kanallar aranıyor, 10 saniye kadar bekle...");

        new Thread(() -> {
            boolean locked = tune(frequency, symbolRate, horizontal);
            String list = locked ? new String(scan(), StandardCharsets.UTF_8) : "";
            runOnUiThread(() -> {
                scanButton.setEnabled(true);
                if (!locked) {
                    status.setText("Sinyal yok.");
                    return;
                }
                showChannels(list);
            });
        }).start();
    }

    private void showChannels(String list) {
        int count = 0;
        for (String line : list.split("\n")) {
            String[] part = line.split("\\|", 5);
            if (part.length < 5) {
                continue;
            }
            int service = Integer.parseInt(part[0]);
            int pmt = Integer.parseInt(part[1]);
            int video = Integer.parseInt(part[2]);
            int audio = Integer.parseInt(part[3]);
            String name = part[4].isEmpty() ? "Kanal " + service : part[4];

            Button button = new Button(this);
            button.setText(name);
            button.setOnClickListener(v -> play(name, service, pmt, video, audio));
            channelList.addView(button);
            count++;
        }
        status.setText(count > 0
                ? count + " kanal bulundu. İzlemek için birine bas."
                : "Sinyal var ama kanal listesi okunamadı. Tekrar dene.");
    }

    private void play(String name, int service, int pmt, int video, int audio) {
        player.stop();
        setChannel(service, pmt, video, audio);
        player.setMediaItem(new MediaItem.Builder()
                .setUri("udp://127.0.0.1:5560")
                .setMimeType(MimeTypes.VIDEO_MP2T)
                .build());
        player.prepare();
        player.play();
        status.setText("Açılıyor: " + name);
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

    private EditText numberInput(String value, String hint) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint(hint);
        input.setText(value);
        return input;
    }

    private TextView label(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        return view;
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
        player.release();
        super.onDestroy();
    }
}
