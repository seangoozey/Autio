package com.autio.notes;

import android.content.Context;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import java.io.IOException;

final class BluetoothInput {
    private final Context context;
    private final AudioManager audio;
    private final AudioDeviceInfo selected;
    boolean verified;
    private AudioManager.OnCommunicationDeviceChangedListener listener;

    @android.annotation.TargetApi(31)
    void observe(java.util.function.Consumer<Boolean> onRoute) {
        listener = device -> {
            if (listener != null) onRoute.accept(matches(device));
        };
        audio.addOnCommunicationDeviceChangedListener(context.getMainExecutor(), listener);
        // Already selected routes need not emit a change.
        onRoute.accept(matches(audio.getCommunicationDevice()));
    }

    private boolean matches(AudioDeviceInfo device) {
        return device != null && device.getId() == selected.getId();
    }

    private BluetoothInput(Context context, AudioManager audio, AudioDeviceInfo selected) {
        this.context = context;
        this.audio = audio;
        this.selected = selected;
    }

    static BluetoothInput open(Context context, AudioManager audio, boolean required) throws IOException {
        if (Build.VERSION.SDK_INT < 31) {
            if (required) throw new IOException("Bluetooth hands-free selection requires Android 12 or newer.");
            return null;
        }
        AudioDeviceInfo selected = null;
        for (AudioDeviceInfo device : audio.getAvailableCommunicationDevices()) {
            Diagnostics.log(context, "Communication device type=" + device.getType() + "; id=" + device.getId());
            if (!isHandsFree(device)) continue;
            if (selected != null) throw new IOException("Multiple Bluetooth hands-free devices are available. Disconnect the others and retry.");
            selected = device;
        }
        if (selected == null) {
            if (required) throw new IOException("No Bluetooth hands-free device is available. Connect the stereo for phone calls.");
            Diagnostics.log(context, "No hands-free route available; using automatic phone input");
            return null;
        }
        BluetoothInput input = new BluetoothInput(context, audio, selected);
        try {
            audio.setMode(AudioManager.MODE_IN_COMMUNICATION);
            boolean accepted = audio.setCommunicationDevice(selected);
            Diagnostics.log(context, "Bluetooth routing request; id=" + selected.getId() + "; accepted=" + accepted);
            if (!accepted) throw new IOException("Android rejected the Bluetooth hands-free route.");
            return input;
        } catch (RuntimeException | IOException e) {
            input.close();
            throw e;
        }
    }

    static String readyStatus(Context context) {
        boolean required = CaptureProcessing.prefs(context).getBoolean("bluetooth_capture", false);
        if (Build.VERSION.SDK_INT >= 31) {
            AudioManager audio = context.getSystemService(AudioManager.class);
            long devices = audio.getAvailableCommunicationDevices().stream()
                .filter(BluetoothInput::isHandsFree).count();
            if (devices == 1) return "Hands-free available";
            if (devices > 1) return "Multiple hands-free devices";
        }
        return required ? "Hands-free unavailable" : "Phone mic";
    }

    private static boolean isHandsFree(AudioDeviceInfo device) {
        return device.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            || device.getType() == AudioDeviceInfo.TYPE_BLE_HEADSET;
    }

    boolean accepts(AudioDeviceInfo actual) {
        if (Build.VERSION.SDK_INT < 31) return false;

        if (actual == null
                || actual.getType() != selected.getType()) return false;
        if (!selected.getAddress().isEmpty() && !actual.getAddress().isEmpty()
                && !selected.getAddress().equals(actual.getAddress())) return false;
        if (!verified) Diagnostics.log(context, "Verified Bluetooth recording input; type=" + actual.getType() + "; id=" + actual.getId());
        verified = true;
        return true;
    }

    void close() {
        if (Build.VERSION.SDK_INT < 31) return;
        try {
            if (listener != null) {
                audio.removeOnCommunicationDeviceChangedListener(listener);
                listener = null;
            }
            audio.clearCommunicationDevice();
        } catch (RuntimeException e) {
            Diagnostics.error(context, "Release Bluetooth route", e);
        } finally {
            if (audio.getMode() == AudioManager.MODE_IN_COMMUNICATION) audio.setMode(AudioManager.MODE_NORMAL);
        }
    }
}
