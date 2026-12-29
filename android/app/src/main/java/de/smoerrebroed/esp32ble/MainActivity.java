package de.smoerrebroed.esp32ble;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class MainActivity extends Activity {
    private static final int REQUEST_BLUETOOTH_PERMISSIONS = 1;
    private static final long SCAN_DURATION_MS = 10_000;
    private static final UUID SERVICE_UUID =
            UUID.fromString("00005c0a-0000-1000-8000-00805f9b34fb");
    private static final UUID CHARACTERISTIC_UUID =
            UUID.fromString("00001111-0000-1000-8000-00805f9b34fb");
    private static final UUID CLIENT_CONFIGURATION_UUID =
            UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    private static final String[] COLOR_NAMES = {
            "Rot", "Lila", "Violett", "Pink", "Hotpink", "Magenta", "Grün",
            "Dunkelgrün", "Hellgrün", "Seegrün", "Cyan", "Türkis", "Blau",
            "Dunkelblau", "Hellblau", "Himmelblau", "Orange", "Gelb", "Weiß",
            "Dunkelgrau"
    };
    private static final int[] COLOR_VALUES = {
            0xFFFF0000, 0xFF800080, 0xFFEE82EE, 0xFFFFC0CB, 0xFFFF69B4,
            0xFFFF00FF, 0xFF008000, 0xFF006400, 0xFF90EE90, 0xFF20B2AA,
            0xFF00FFFF, 0xFF40E0D0, 0xFF0000FF, 0xFF00008B, 0xFFADD8E6,
            0xFF87CEFA, 0xFFFFA500, 0xFFFFFF00, 0xFFFFFFFF, 0xFFA9A9A9
    };

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<String, BluetoothDevice> discoveredDevices = new HashMap<>();
    private final ArrayDeque<byte[]> writeQueue = new ArrayDeque<>();

    private BluetoothAdapter bluetoothAdapter;
    private BluetoothLeScanner bleScanner;
    private BluetoothGatt bluetoothGatt;
    private BluetoothGattCharacteristic scoreCharacteristic;
    private ScanCallback scanCallback;
    private boolean scanning;
    private boolean connected;
    private boolean stateSynchronized;
    private boolean writeInProgress;

    private int homeScore;
    private int guestScore;
    private int homeColor = 2;
    private int guestColor = 4;

    private TextView statusText;
    private TextView homeScoreText;
    private TextView guestScoreText;
    private TextView homeColorText;
    private TextView guestColorText;
    private Button scanButton;
    private Button homeMinusButton;
    private Button homePlusButton;
    private Button homeResetButton;
    private Button homeColorButton;
    private Button guestMinusButton;
    private Button guestPlusButton;
    private Button guestResetButton;
    private Button guestColorButton;
    private LinearLayout deviceList;
    private LinearLayout controls;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        BluetoothManager manager = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
        bluetoothAdapter = manager == null ? null : manager.getAdapter();
        buildScreen();
        refreshControls();
    }

    private void buildScreen() {
        ScrollView scrollView = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(24), dp(20), dp(24));
        page.setBackgroundColor(Color.rgb(245, 247, 250));
        scrollView.addView(page);

        TextView title = text("ESP32 Spielstand", 26, true);
        page.addView(title);
        statusText = text("Nicht verbunden", 16, false);
        statusText.setPadding(0, dp(8), 0, dp(12));
        page.addView(statusText);

        scanButton = button("ESP32 suchen und verbinden");
        scanButton.setOnClickListener(view -> beginScan());
        page.addView(scanButton, fullWidth());

        deviceList = new LinearLayout(this);
        deviceList.setOrientation(LinearLayout.VERTICAL);
        deviceList.setVisibility(View.GONE);
        page.addView(deviceList, fullWidth());

        TextView info = text("Verbinde dich mit „TTC MJK Herten“. Die App sendet die Befehle der Firmware direkt per BLE.", 14, false);
        info.setPadding(0, dp(12), 0, dp(16));
        page.addView(info);

        controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.addView(buildTeamControls("Heim", true), fullWidth());
        controls.addView(buildTeamControls("Gast", false), fullWidth());
        page.addView(controls, fullWidth());

        TextView note = text("Spielstand und Farben werden beim Verbinden eingelesen und bei Änderungen live aktualisiert.", 13, false);
        note.setPadding(0, dp(16), 0, 0);
        page.addView(note);

        setContentView(scrollView);
    }

    private View buildTeamControls(String team, boolean home) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        card.setBackgroundColor(Color.WHITE);

        TextView heading = text(team, 20, true);
        card.addView(heading);

        TextView score = text("0", 40, true);
        score.setGravity(Gravity.CENTER);
        card.addView(score, fullWidth());
        if (home) {
            homeScoreText = score;
        } else {
            guestScoreText = score;
        }

        LinearLayout scoreButtons = row();
        Button minus = button("− Punkt");
        Button plus = button("+ Punkt");
        Button reset = button("Zurücksetzen");
        scoreButtons.addView(minus, weighted());
        scoreButtons.addView(plus, weighted());
        scoreButtons.addView(reset, weighted());
        card.addView(scoreButtons, fullWidth());

        TextView colorLabel = text("", 15, false);
        colorLabel.setPadding(0, dp(12), 0, dp(6));
        card.addView(colorLabel);
        Button colorButton = button("Farbe wechseln");
        card.addView(colorButton, fullWidth());

        if (home) {
            homeMinusButton = minus;
            homePlusButton = plus;
            homeResetButton = reset;
            homeColorButton = colorButton;
            homeColorText = colorLabel;
            minus.setOnClickListener(view -> changeScore(true, -1));
            plus.setOnClickListener(view -> changeScore(true, 1));
            reset.setOnClickListener(view -> resetScore(true));
            colorButton.setOnClickListener(view -> changeColor(true));
        } else {
            guestMinusButton = minus;
            guestPlusButton = plus;
            guestResetButton = reset;
            guestColorButton = colorButton;
            guestColorText = colorLabel;
            minus.setOnClickListener(view -> changeScore(false, -1));
            plus.setOnClickListener(view -> changeScore(false, 1));
            reset.setOnClickListener(view -> resetScore(false));
            colorButton.setOnClickListener(view -> changeColor(false));
        }
        LinearLayout.LayoutParams cardParams = fullWidth();
        cardParams.bottomMargin = dp(14);
        card.setLayoutParams(cardParams);
        return card;
    }

    private void beginScan() {
        if (bluetoothAdapter == null) {
            setStatus("Dieses Gerät unterstützt kein Bluetooth.");
            return;
        }
        if (!hasBluetoothPermissions()) {
            requestPermissions(requiredBluetoothPermissions(), REQUEST_BLUETOOTH_PERMISSIONS);
            return;
        }
        if (!bluetoothAdapter.isEnabled()) {
            setStatus("Bitte aktiviere Bluetooth und starte die Suche erneut.");
            return;
        }

        stopScan();
        discoveredDevices.clear();
        deviceList.removeAllViews();
        deviceList.setVisibility(View.VISIBLE);
        setStatus("Suche nach TTC MJK Herten …");
        scanButton.setEnabled(false);

        bleScanner = bluetoothAdapter.getBluetoothLeScanner();
        if (bleScanner == null) {
            setStatus("Der BLE-Scanner ist nicht verfügbar.");
            scanButton.setEnabled(true);
            return;
        }

        List<ScanFilter> filters = new ArrayList<>();
        filters.add(new ScanFilter.Builder().setServiceUuid(new ParcelUuid(SERVICE_UUID)).build());
        ScanSettings settings = new ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build();
        scanCallback = new ScanCallback() {
            @Override
            public void onScanResult(int callbackType, ScanResult result) {
                BluetoothDevice device = result.getDevice();
                String name = result.getScanRecord() == null
                        ? null : result.getScanRecord().getDeviceName();
                if (name == null || name.isEmpty()) {
                    name = device.getName();
                }
                if ("TTC MJK Herten".equals(name)) {
                    mainHandler.post(() -> addDiscoveredDevice(device));
                }
            }

            @Override
            public void onScanFailed(int errorCode) {
                mainHandler.post(() -> {
                    stopScan();
                    setStatus("BLE-Suche fehlgeschlagen (Code " + errorCode + ").");
                    scanButton.setEnabled(true);
                });
            }
        };

        try {
            bleScanner.startScan(filters, settings, scanCallback);
            scanning = true;
            mainHandler.postDelayed(() -> {
                if (scanning) {
                    stopScan();
                    scanButton.setEnabled(true);
                    setStatus(discoveredDevices.isEmpty()
                            ? "Kein passendes ESP32 gefunden. Prüfe Stromversorgung und BLE."
                            : "Gerät auswählen, um die Verbindung herzustellen.");
                }
            }, SCAN_DURATION_MS);
        } catch (SecurityException exception) {
            scanButton.setEnabled(true);
            setStatus("Bluetooth-Berechtigung fehlt. Bitte Suche erneut starten.");
        }
    }

    private void addDiscoveredDevice(BluetoothDevice device) {
        String address = device.getAddress();
        if (discoveredDevices.putIfAbsent(address, device) != null) {
            return;
        }
        Button deviceButton = button("TTC MJK Herten  ·  " + address);
        deviceButton.setOnClickListener(view -> connectTo(device));
        deviceList.addView(deviceButton, fullWidth());
        setStatus("ESP32 gefunden. Gerät zum Verbinden auswählen.");
    }

    private void connectTo(BluetoothDevice device) {
        stopScan();
        scanButton.setEnabled(true);
        setStatus("Verbinde mit TTC MJK Herten …");
        closeGatt();
        try {
            bluetoothGatt = device.connectGatt(this, false, gattCallback, BluetoothDevice.TRANSPORT_LE);
        } catch (SecurityException exception) {
            setStatus("Bluetooth-Berechtigung fehlt. Verbindung nicht möglich.");
        }
    }

    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @Override
        public void onConnectionStateChange(BluetoothGatt gatt, int status, int newState) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                mainHandler.post(() -> {
                    if (bluetoothGatt == gatt) {
                        stateSynchronized = false;
                        connected = false;
                        refreshControls();
                        setStatus("Verbunden. Suche nach Steuerung …");
                    }
                });
                try {
                    gatt.discoverServices();
                } catch (SecurityException exception) {
                    mainHandler.post(() -> setStatus("Bluetooth-Berechtigung fehlt."));
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                mainHandler.post(() -> {
                    if (bluetoothGatt == gatt) {
                        connected = false;
                        stateSynchronized = false;
                        scoreCharacteristic = null;
                        writeQueue.clear();
                        writeInProgress = false;
                        refreshControls();
                        setStatus(status == BluetoothGatt.GATT_SUCCESS
                                ? "Verbindung getrennt." : "BLE-Verbindung fehlgeschlagen.");
                        closeGatt();
                    }
                });
            }
        }

        @Override
        public void onServicesDiscovered(BluetoothGatt gatt, int status) {
            BluetoothGattService service = gatt.getService(SERVICE_UUID);
            BluetoothGattCharacteristic characteristic =
                    service == null ? null : service.getCharacteristic(CHARACTERISTIC_UUID);
            mainHandler.post(() -> {
                if (bluetoothGatt != gatt) {
                    return;
                }
                if (status == BluetoothGatt.GATT_SUCCESS && characteristic != null
                        && supportsStateProtocol(characteristic)) {
                    scoreCharacteristic = characteristic;
                    BluetoothGattDescriptor descriptor =
                            characteristic.getDescriptor(CLIENT_CONFIGURATION_UUID);
                    if (descriptor == null) {
                        setStatus("BLE-Benachrichtigungs-Descriptor fehlt.");
                        disconnectGatt(gatt);
                        return;
                    }
                    try {
                        if (!gatt.setCharacteristicNotification(characteristic, true)) {
                            setStatus("BLE-Benachrichtigungen konnten nicht aktiviert werden.");
                            disconnectGatt(gatt);
                            return;
                        }
                        boolean started;
                        if (Build.VERSION.SDK_INT >= 33) {
                            started = gatt.writeDescriptor(
                                    descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                                    == BluetoothGatt.GATT_SUCCESS;
                        } else {
                            descriptor.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                            started = gatt.writeDescriptor(descriptor);
                        }
                        if (!started) {
                            setStatus("BLE-Benachrichtigungen konnten nicht abonniert werden.");
                            disconnectGatt(gatt);
                        } else {
                            setStatus("Verbunden. Lese aktuellen Spielstand …");
                        }
                    } catch (SecurityException exception) {
                        setStatus("Bluetooth-Berechtigung fehlt.");
                        disconnectGatt(gatt);
                    }
                } else {
                    setStatus("Steuer-Service 5C0A / Characteristic 1111 nicht gefunden.");
                    disconnectGatt(gatt);
                }
            });
        }

        @Override
        public void onDescriptorWrite(BluetoothGatt gatt, BluetoothGattDescriptor descriptor,
                                     int status) {
            if (!CLIENT_CONFIGURATION_UUID.equals(descriptor.getUuid())) {
                return;
            }
            mainHandler.post(() -> {
                if (bluetoothGatt != gatt) {
                    return;
                }
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    setStatus("BLE-Benachrichtigungen konnten nicht aktiviert werden.");
                    disconnectGatt(gatt);
                    return;
                }
                connected = true;
                try {
                    if (!gatt.readCharacteristic(scoreCharacteristic)) {
                        setStatus("Aktueller Spielstand konnte nicht gelesen werden.");
                    }
                } catch (SecurityException exception) {
                    setStatus("Bluetooth-Berechtigung zum Lesen fehlt.");
                }
            });
        }

        @Override
        public void onCharacteristicRead(BluetoothGatt gatt,
                                         BluetoothGattCharacteristic characteristic,
                                         int status) {
            handleStateUpdate(gatt, characteristic, characteristic.getValue(), status);
        }

        @Override
        public void onCharacteristicRead(BluetoothGatt gatt,
                                         BluetoothGattCharacteristic characteristic,
                                         byte[] value, int status) {
            handleStateUpdate(gatt, characteristic, value, status);
        }

        @Override
        public void onCharacteristicChanged(BluetoothGatt gatt,
                                            BluetoothGattCharacteristic characteristic) {
            handleStateUpdate(gatt, characteristic, characteristic.getValue(),
                    BluetoothGatt.GATT_SUCCESS);
        }

        @Override
        public void onCharacteristicChanged(BluetoothGatt gatt,
                                            BluetoothGattCharacteristic characteristic,
                                            byte[] value) {
            handleStateUpdate(gatt, characteristic, value, BluetoothGatt.GATT_SUCCESS);
        }

        @Override
        public void onCharacteristicWrite(BluetoothGatt gatt,
                                          BluetoothGattCharacteristic characteristic,
                                          int status) {
            mainHandler.post(() -> {
                if (bluetoothGatt != gatt) {
                    return;
                }
                writeQueue.poll();
                writeInProgress = false;
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    setStatus("Befehl konnte nicht gesendet werden.");
                }
                writeNext();
            });
        }
    };

    private boolean supportsStateProtocol(BluetoothGattCharacteristic characteristic) {
        int properties = characteristic.getProperties();
        return (properties & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
                && (properties & BluetoothGattCharacteristic.PROPERTY_READ) != 0
                && (properties & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0;
    }

    private void disconnectGatt(BluetoothGatt gatt) {
        try {
            gatt.disconnect();
        } catch (SecurityException exception) {
            if (bluetoothGatt == gatt) {
                closeGatt();
            }
        }
    }

    private void handleStateUpdate(BluetoothGatt gatt,
                                   BluetoothGattCharacteristic characteristic,
                                   byte[] value, int status) {
        if (status != BluetoothGatt.GATT_SUCCESS || value == null
                || !CHARACTERISTIC_UUID.equals(characteristic.getUuid())) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                mainHandler.post(() -> setStatus("Spielstand konnte nicht synchronisiert werden."));
            }
            return;
        }
        String[] parts = new String(value, StandardCharsets.US_ASCII).trim().split(",", -1);
        if (parts.length != 4) {
            mainHandler.post(() -> setStatus("Ungültige Zustandsmeldung vom ESP32."));
            return;
        }
        try {
            int receivedHomeScore = Integer.parseInt(parts[0]);
            int receivedHomeColor = Integer.parseInt(parts[1]);
            int receivedGuestScore = Integer.parseInt(parts[2]);
            int receivedGuestColor = Integer.parseInt(parts[3]);
            if (receivedHomeScore < 0 || receivedHomeScore > 10
                    || receivedGuestScore < 0 || receivedGuestScore > 10
                    || receivedHomeColor < 0 || receivedHomeColor >= COLOR_NAMES.length
                    || receivedGuestColor < 0 || receivedGuestColor >= COLOR_NAMES.length) {
                mainHandler.post(() -> setStatus("ESP32 meldet Werte außerhalb des gültigen Bereichs."));
                return;
            }
            mainHandler.post(() -> {
                if (bluetoothGatt != gatt) {
                    return;
                }
                homeScore = receivedHomeScore;
                homeColor = receivedHomeColor;
                guestScore = receivedGuestScore;
                guestColor = receivedGuestColor;
                stateSynchronized = true;
                refreshControls();
                setStatus("Verbunden mit TTC MJK Herten");
            });
        } catch (NumberFormatException exception) {
            mainHandler.post(() -> setStatus("Ungültige Zustandsmeldung vom ESP32."));
        }
    }

    private void changeScore(boolean home, int delta) {
        int current = home ? homeScore : guestScore;
        int next = Math.max(0, Math.min(10, current + delta));
        if (next == current) {
            return;
        }
        sendCommand((home ? 10 : 20) + (delta > 0 ? 1 : 2));
    }

    private void resetScore(boolean home) {
        sendCommand(home ? 10 : 20);
    }

    private void changeColor(boolean home) {
        sendCommand(home ? 13 : 23);
    }

    private void sendCommand(int command) {
        if (!connected || scoreCharacteristic == null) {
            Toast.makeText(this, "Keine BLE-Verbindung.", Toast.LENGTH_SHORT).show();
            return;
        }
        writeQueue.add(Integer.toString(command).getBytes(StandardCharsets.US_ASCII));
        writeNext();
    }

    private void writeNext() {
        if (writeInProgress || writeQueue.isEmpty()
                || bluetoothGatt == null || scoreCharacteristic == null) {
            return;
        }
        byte[] value = writeQueue.peek();
        writeInProgress = true;
        try {
            int result;
            if (Build.VERSION.SDK_INT >= 33) {
                result = bluetoothGatt.writeCharacteristic(
                        scoreCharacteristic, value, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            } else {
                scoreCharacteristic.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
                scoreCharacteristic.setValue(value);
                result = bluetoothGatt.writeCharacteristic(scoreCharacteristic)
                        ? BluetoothGatt.GATT_SUCCESS : BluetoothGatt.GATT_FAILURE;
            }
            if (result != BluetoothGatt.GATT_SUCCESS) {
                writeQueue.poll();
                writeInProgress = false;
                setStatus("Befehl konnte nicht gestartet werden.");
                writeNext();
            }
        } catch (SecurityException exception) {
            writeQueue.clear();
            writeInProgress = false;
            setStatus("Bluetooth-Berechtigung fehlt. Befehl nicht gesendet.");
        }
    }

    private void refreshControls() {
        if (homeScoreText == null) {
            return;
        }
        homeScoreText.setText(Integer.toString(homeScore));
        guestScoreText.setText(Integer.toString(guestScore));
        homeColorText.setText("Farbe: " + COLOR_NAMES[homeColor]);
        guestColorText.setText("Farbe: " + COLOR_NAMES[guestColor]);
        updateColorLabel(homeColorText, homeColor);
        updateColorLabel(guestColorText, guestColor);

        boolean ready = connected && stateSynchronized;
        homeMinusButton.setEnabled(ready && homeScore > 0);
        homePlusButton.setEnabled(ready && homeScore < 10);
        homeResetButton.setEnabled(ready);
        homeColorButton.setEnabled(ready);
        guestMinusButton.setEnabled(ready && guestScore > 0);
        guestPlusButton.setEnabled(ready && guestScore < 10);
        guestResetButton.setEnabled(ready);
        guestColorButton.setEnabled(ready);
        controls.setAlpha(ready ? 1f : 0.55f);
    }

    private void updateColorLabel(TextView label, int colorIndex) {
        int color = COLOR_VALUES[colorIndex];
        int luminance = (Color.red(color) * 299 + Color.green(color) * 587
                + Color.blue(color) * 114) / 1000;
        label.setBackgroundColor(color);
        label.setTextColor(luminance > 150 ? Color.BLACK : Color.WHITE);
    }

    private boolean hasBluetoothPermissions() {
        for (String permission : requiredBluetoothPermissions()) {
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    private String[] requiredBluetoothPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return new String[]{
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
            };
        }
        return new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_BLUETOOTH_PERMISSIONS) {
            boolean granted = grantResults.length > 0;
            for (int result : grantResults) {
                granted &= result == PackageManager.PERMISSION_GRANTED;
            }
            if (granted) {
                beginScan();
            } else {
                setStatus("Ohne Bluetooth-Berechtigung kann die App nicht suchen oder verbinden.");
            }
        }
    }

    private void stopScan() {
        if (scanning && bleScanner != null && scanCallback != null) {
            try {
                bleScanner.stopScan(scanCallback);
            } catch (SecurityException exception) {
                setStatus("Bluetooth-Berechtigung zum Beenden der Suche fehlt.");
            }
        }
        scanning = false;
        scanCallback = null;
    }

    private void closeGatt() {
        if (bluetoothGatt != null) {
            try {
                bluetoothGatt.close();
            } catch (SecurityException exception) {
                setStatus("Bluetooth-Berechtigung zum Schließen der Verbindung fehlt.");
            }
            bluetoothGatt = null;
        }
        connected = false;
        stateSynchronized = false;
        scoreCharacteristic = null;
        writeQueue.clear();
        writeInProgress = false;
        refreshControls();
    }

    @Override
    protected void onDestroy() {
        stopScan();
        closeGatt();
        super.onDestroy();
    }

    private void setStatus(String message) {
        statusText.setText(message);
    }

    private TextView text(String value, int sizeSp, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(Color.rgb(30, 41, 59));
        if (bold) {
            view.setTypeface(null, android.graphics.Typeface.BOLD);
        }
        return view;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        return button;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private LinearLayout.LayoutParams fullWidth() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
