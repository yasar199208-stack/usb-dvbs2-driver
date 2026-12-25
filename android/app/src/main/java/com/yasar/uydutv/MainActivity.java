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
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {

    private static final String ACTION_USB = "com.yasar.uydutv.USB_PERMISSION";
    private static final int VENDOR_ID = 0x048D;
    private static final int PRODUCT_ID = 0xF036;

    private UsbManager usbManager;
    private TextView status;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                check();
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
        button.setText("Tuner'ı Ara");
        button.setOnClickListener(v -> check());

        status = new TextView(this);
        status.setTextSize(18);
        status.setText("Tuner'ı takıp düğmeye bas.");

        layout.addView(button);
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

    private void check() {
        StringBuilder text = new StringBuilder();

        for (UsbDevice device : usbManager.getDeviceList().values()) {
            text.append(String.format("Cihaz: %04X:%04X\n",
                    device.getVendorId(), device.getProductId()));

            if (device.getVendorId() != VENDOR_ID || device.getProductId() != PRODUCT_ID) {
                continue;
            }

            if (!usbManager.hasPermission(device)) {
                Intent intent = new Intent(ACTION_USB).setPackage(getPackageName());
                int flags = Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
                usbManager.requestPermission(device,
                        PendingIntent.getBroadcast(this, 0, intent, flags));
                text.append("İzin isteniyor...\n");
                continue;
            }

            UsbDeviceConnection connection = usbManager.openDevice(device);
            if (connection == null) {
                text.append("Tuner bulundu ama açılamadı.\n");
                continue;
            }

            text.append("TUNER AÇILDI!\n");
            text.append("Arayüz sayısı: ").append(device.getInterfaceCount()).append("\n");
            connection.close();
        }

        if (text.length() == 0) {
            text.append("Hiç USB cihazı görünmüyor.");
        }
        status.setText(text.toString());
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(receiver);
        super.onDestroy();
    }
}
