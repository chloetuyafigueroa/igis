package com.ileco1.igis;

import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;

import static com.ileco1.igis.MetaData.*;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

@CapacitorPlugin(name = "NativeBridge")
public class NativeBridgePlugin extends Plugin {

    private final NativeUtils utils = new NativeUtils();

    @PluginMethod
    public void getMessage(PluginCall call) {

        String name = call.getString("name", "User");

        JSObject result = new JSObject();

        result.put("message", utils.getMessage(name));

        call.resolve(result);
    }

    @PluginMethod
    public void getApiUrl(PluginCall call) {

        JSObject result = new JSObject();

        result.put("url", utils.getApiUrl());

        call.resolve(result);
    }

    @PluginMethod
    public void addNumbers(PluginCall call) {

        int a = call.getInt("a", 0);
        int b = call.getInt("b", 0);

        JSObject result = new JSObject();

        result.put("total", utils.addNumbers(a, b));

        call.resolve(result);
    }
    @PluginMethod
    public void login(PluginCall call) {
        Boolean login=false;
        login();
        JSObject result = new JSObject();

        result.put("login", timedIn);

        call.resolve(result);
    }
    @PluginMethod
    public void saveSettings(PluginCall call) {

        String serverUrl = call.getString("serverUrl", "");
        String mode = call.getString("mode", "online");

        if (!"online".equals(mode) &&
                !"offline".equals(mode)) {

            call.reject("Invalid mode");
            return;
        }

        if ("online".equals(mode)) {

            Uri uri = Uri.parse(serverUrl);

            // Restrict navigation to trusted servers.
            boolean trusted =
                    "http://172.21.102.53:8080/Omms/iGIS"
                            .equals(serverUrl);

            // Add your trusted cloud URL here.

            if (!trusted) {
                call.reject("Invalid or untrusted server URL");
                return;
            }
        }

        SharedPreferences prefs =
                getContext().getSharedPreferences(
                        "iGIS_Settings",
                        Context.MODE_PRIVATE
                );

        boolean saved = prefs.edit()
                .putString("serverUrl", serverUrl)
                .putString("mode", mode)
                .commit();

        JSObject result = new JSObject();

        result.put("success", saved);
        result.put("serverUrl", serverUrl);
        result.put("mode", mode);

        call.resolve(result);
    }
    @PluginMethod
    public void getSettings(PluginCall call) {

        SharedPreferences prefs =
                getContext().getSharedPreferences(
                        "iGIS_Settings",
                        Context.MODE_PRIVATE
                );

        JSObject result = new JSObject();

        result.put("serverUrl",
                prefs.getString(
                        "serverUrl",
                        "http://172.21.102.53:8080/Omms/iGIS"
                )
        );

        result.put("mode",
                prefs.getString("mode", "online")
        );

        call.resolve(result);
    }
    @PluginMethod
    public void restartApp(PluginCall call) {

        call.resolve();

        getActivity().runOnUiThread(() -> {

            Intent intent = new Intent(
                    getActivity(),
                    MainActivity.class
            );

            intent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK |
                            Intent.FLAG_ACTIVITY_CLEAR_TASK
            );

            getActivity().startActivity(intent);
            getActivity().finish();

        });
    }
    private void login(){
        System.out.println("log-in successful!");
        gpst.startService(new Intent(MainActivity.cnt, GPSTrackerService.class));

    }
}