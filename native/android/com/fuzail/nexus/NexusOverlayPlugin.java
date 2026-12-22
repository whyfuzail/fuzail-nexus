
package com.fuzail.nexus;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.JSObject;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "NexusOverlay")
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
    public void startPanel(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 23 &&
                !Settings.canDrawOverlays(getContext())) {
            call.reject("Overlay permission not granted");
            return;
        }

        Intent intent = new Intent(
                getContext(), NexusOverlayService.class);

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
                getContext(), NexusOverlayService.class);

        getContext().stopService(intent);
        call.resolve();
    }
}
