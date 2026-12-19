package com.ileco1.igis;

import static android.content.Context.POWER_SERVICE;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.*;
import android.location.LocationManager;
import android.net.Uri;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.Manifest;
import android.content.pm.PackageManager;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import static com.getcapacitor.util.PermissionHelper.hasPermissions;
import static com.ileco1.igis.MetaData.*;

import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import android.app.Activity;
import android.app.ActivityManager;
import android.os.Build;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@CapacitorPlugin(
        name = "NativeBridge",
        permissions = {
                @Permission(
                        alias = "location",
                        strings = {
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                        }
                )
        }
)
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
        if (!hasLocationPermission()) {

            requestPermissionForAlias(
                    "location",
                    call,
                    "locationPermissionCallback"
            );

            return;
        }

        startGPSAfterPermission(call);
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
    @PermissionCallback
    private void locationPermissionCallback(PluginCall call) {

        if (hasLocationPermission()) {

            Log.d("NativeBridge", "Location permission granted");

            startGPSAfterPermission(call);

        } else {

            Log.e("NativeBridge", "Location permission denied");

            call.reject("Location permission is required.");
        }
    }
    public void init(){
        Log.d("Joblist","Checking permissions!");
        MetaData.txd=0;
        int PERMISSION_ALL = 1;
        List<String> permissionsList = new ArrayList<>(Arrays.asList(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.SEND_SMS,
                Manifest.permission.READ_SMS,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.RECEIVE_SMS,
                Manifest.permission.READ_PHONE_STATE
        ));

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            // Up to Android 10, storage perms still exist
            permissionsList.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            permissionsList.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionsList.add(Manifest.permission.POST_NOTIFICATIONS);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            permissionsList.add(Manifest.permission.FOREGROUND_SERVICE_LOCATION);
        }

        String[] PERMISSIONS = permissionsList.toArray(new String[0]);

        checkLocationServices();
        if (!hasPermissions(getContext(), PERMISSIONS)) {
            Log.d("Permissions","permissions running!");
            ActivityCompat.requestPermissions(this.getActivity(), PERMISSIONS, PERMISSION_ALL);
        }

        if (!isIgnoringBatteryOptimizations()) {
            // Ask the user to whitelist the app for battery optimization
            requestBatteryOptimizations();
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(getContext(), Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this.getActivity(),
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }

    }
    private void checkLocationServices() {

        LocationManager locationManager =
                (LocationManager) getContext()
                        .getSystemService(Context.LOCATION_SERVICE);

        if (locationManager == null) {
            MetaData.locationpermission = false;
            return;
        }

        boolean isLocationEnabled =
                locationManager.isProviderEnabled(
                        LocationManager.GPS_PROVIDER
                ) ||
                        locationManager.isProviderEnabled(
                                LocationManager.NETWORK_PROVIDER
                        );

        MetaData.locationpermission = isLocationEnabled;

        if (!isLocationEnabled) {

            if (getActivity() != null) {
                getActivity().runOnUiThread(() ->
                        showLocationServicesAlert()
                );
            }
        }
    }
    private void showLocationServicesAlert() {

        Activity activity = getActivity();

        if (activity == null) {
            return;
        }

        activity.runOnUiThread(() -> {

            if (activity.isFinishing() || activity.isDestroyed()) {
                return;
            }

            new AlertDialog.Builder(activity)
                    .setTitle("Enable Location Services")
                    .setMessage(
                            "Location services are required for this app " +
                                    "to function properly. Please enable location services."
                    )
                    .setPositiveButton("Go to Settings", (dialog, which) -> {

                        Intent intent = new Intent(
                                Settings.ACTION_LOCATION_SOURCE_SETTINGS
                        );

                        activity.startActivity(intent);

                    })
                    .setNegativeButton("Cancel", (dialog, which) -> {

                        dialog.cancel();

                    })
                    .create()
                    .show();
        });
    }
    private boolean isIgnoringBatteryOptimizations() {

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return true;
        }

        Context context = getContext();

        String packageName = context.getPackageName();

        PowerManager powerManager =
                (PowerManager) context.getSystemService(
                        Context.POWER_SERVICE
                );

        return powerManager != null &&
                powerManager.isIgnoringBatteryOptimizations(
                        packageName
                );
    }
    private static final int REQUEST_BATTERY_OPTIMIZATION = 1001;
    @SuppressLint("BatteryLife")
    private void requestBatteryOptimizations() {

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return;
        }

        Activity activity = getActivity();

        if (activity == null || isIgnoringBatteryOptimizations()) {
            return;
        }

        activity.runOnUiThread(() -> {

            if (activity.isFinishing() || activity.isDestroyed()) {
                return;
            }

            try {

                Intent intent = new Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
                );

                intent.setData(
                        Uri.parse("package:" + activity.getPackageName())
                );

                activity.startActivity(intent);

            } catch (ActivityNotFoundException | SecurityException e) {

                Log.e("NativeBridge",
                        "Unable to request battery optimization exemption", e);

                Intent intent = new Intent(
                        Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
                );

                if (intent.resolveActivity(activity.getPackageManager()) != null) {
                    activity.startActivity(intent);
                }
            }
        });
    }
    private void login(){
        System.out.println("log-in successful!");
        init();
        MetaData.timedIn=true;

        Intent intent = new Intent(
                getContext(),
                GPSTrackerService.class
        );

        ContextCompat.startForegroundService(
                getContext(),
                intent
        );


    }
    private void startGPSAfterPermission(PluginCall call) {

        try {

            if (getActivity() == null ||
                    !getActivity().getLifecycle()
                            .getCurrentState()
                            .isAtLeast(Lifecycle.State.STARTED)) {

                call.reject("Open the app to start GPS tracking.");
                return;
            }

            login();

            JSObject result = new JSObject();

            result.put("success", true);
            result.put("message", "GPS service start requested");

            call.resolve(result);

        } catch (Exception e) {

            Log.e("NativeBridge", "GPS start error", e);

            call.reject("Unable to start GPS service", e);
        }
    }
    private boolean hasLocationPermission() {

        return ContextCompat.checkSelfPermission(
                getContext(),
                Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

                ||

                ContextCompat.checkSelfPermission(
                        getContext(),
                        Manifest.permission.ACCESS_COARSE_LOCATION
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
}