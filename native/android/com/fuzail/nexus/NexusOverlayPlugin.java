
package com.fuzail.nexus;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

@CapacitorPlugin(
    name = "NexusOverlay",
    permissions = {
        @Permission(
            alias = "camera",
            strings = { Manifest.permission.CAMERA }
        ),
        @Permission(
            alias = "microphone",
            strings = { Manifest.permission.RECORD_AUDIO }
        ),
        @Permission(
            alias = "notifications",
            strings = { "android.permission.POST_NOTIFICATIONS" }
        )
    }
)
public class NexusOverlayPlugin extends Plugin {

    @PluginMethod
    public void checkPermission(PluginCall call) {
        boolean granted = Build.VERSION.SDK_INT < 23 ||
                Settings.canDrawOverlays(getContext());

        JSObject result = new JSObject();
        result.put("granted", granted);
        call.resolve(result);
    }

    @PluginMethod
    public void requestPermission(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 23 &&
                !Settings.canDrawOverlays(getContext())) {

            Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getContext().getPackageName())
            );

            getActivity().startActivity(intent);
        }

        call.resolve();
    }

    @PluginMethod
    public void requestCameraPermission(PluginCall call) {
        requestPermissionForAlias(
            "camera", call, "cameraPermissionResult"
        );
    }

    @PermissionCallback
    private void cameraPermissionResult(PluginCall call) {
        JSObject result = new JSObject();
        result.put(
            "granted",
            getPermissionState("camera") == PermissionState.GRANTED
        );
        call.resolve(result);
    }

    @PluginMethod
    public void requestMicrophonePermission(PluginCall call) {
        requestPermissionForAlias(
            "microphone", call, "microphonePermissionResult"
        );
    }

    @PermissionCallback
    private void microphonePermissionResult(PluginCall call) {
        JSObject result = new JSObject();
        result.put(
            "granted",
            getPermissionState("microphone") == PermissionState.GRANTED
        );
        call.resolve(result);
    }

    @PluginMethod
    public void requestNotificationPermission(PluginCall call) {
        if (Build.VERSION.SDK_INT < 33) {
            JSObject result = new JSObject();
            result.put("granted", true);
            call.resolve(result);
            return;
        }

        requestPermissionForAlias(
            "notifications", call, "notificationPermissionResult"
        );
    }

    @PermissionCallback
    private void notificationPermissionResult(PluginCall call) {
        JSObject result = new JSObject();
        result.put(
            "granted",
            getPermissionState("notifications") == PermissionState.GRANTED
        );
        call.resolve(result);
    }

    @PluginMethod
    public void startPanel(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 23 &&
                !Settings.canDrawOverlays(getContext())) {
            call.reject("Overlay permission not granted");
            return;
        }

        Intent intent = new Intent(
            getContext(), NexusOverlayService.class
        );

        if (Build.VERSION.SDK_INT >= 26) {
            getContext().startForegroundService(intent);
        } else {
            getContext().startService(intent);
        }

        call.resolve();
    }

    @PluginMethod
    public void stopPanel(PluginCall call) {
        Intent intent = new Intent(
            getContext(), NexusOverlayService.class
        );

        getContext().stopService(intent);
        call.resolve();
    }
}
