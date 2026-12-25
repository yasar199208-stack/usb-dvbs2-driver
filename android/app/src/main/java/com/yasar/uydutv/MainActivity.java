package com.yasar.uydutv;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {

    static {
        System.loadLibrary("uydutv");
    }

    private static native String openTuner(int fd, int vid, int pid, String directory);
    private static native String tune(int frequency, int symbolRate, boolean horizontal);

    private static final String ACTION_USB = "com.yasar.uydutv.USB_PERMISSION";
    private static final int VENDOR_ID = 0x048D;
    private static final int PRODUCT_ID = 0xF036;

    // Uygulama acik kaldikca baglanti da acik kalmali
    private static UsbDeviceConnection connection;

    private UsbManager usbManager;
    private TextView status;
    private Button signalButton;
    private EditText frequencyInput;
    private EditText symbolRateInput;
    private CheckBox horizontalBox;
    private boolean ready;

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
        usbManager = (UsbManager) getSystemService(Context.USB_SERVICE);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 80, 40, 40);

        Button button = new Button(this);
        button.setText("Tuner'ı Hazırla");
        button.setOnClickListener(v -> start());

        signalButton = new Button(this);
        signalButton.setText("Sinyal Testi (Türksat)");
        signalButton.setOnClickListener(v -> testSignal());

        frequencyInput = numberInput("11794", "Frekans");
        symbolRateInput = numberInput("30000", "Sembol oranı");
        horizontalBox = new CheckBox(this);
        horizontalBox.setText("Yatay (H). İşaretsiz = Dikey (V)");

        status = new TextView(this);
        status.setTextSize(16);
        status.setText("Tuner'ı takıp düğmeye bas.");

        layout.addView(button);
        layout.addView(label("Frekans (MHz)"));
        layout.addView(frequencyInput);
        layout.addView(label("Sembol oranı"));
        layout.addView(symbolRateInput);
        layout.addView(horizontalBox);
        layout.addView(signalButton);
        layout.addView(status);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(layout);
        setContentView(scroll);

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
                status.setText(result);
            });
        }).start();
    }

    private void testSignal() {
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

        signalButton.setEnabled(false);
        status.setText("Sinyal aranıyor, bekle...");

        new Thread(() -> {
            String result = tune(frequency, symbolRate, horizontal);
            runOnUiThread(() -> {
                status.setText(result);
                signalButton.setEnabled(true);
            });
        }).start();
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
        super.onDestroy();
    }
}
