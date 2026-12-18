package com.ileco1.igis;

import android.os.Build;
import android.util.Log;
import android.view.autofill.AutofillManager;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "Autofill")
public class AutofillPlugin extends Plugin {

    @Override
    public void load() {
        Log.d("AUTOFILL", "Autofill plugin loaded");
    }

    @PluginMethod
    public void request(PluginCall call) {

        getActivity().runOnUiThread(() -> {

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

                AutofillManager manager =
                        getActivity().getSystemService(
                                AutofillManager.class
                        );

                if (manager != null && manager.isEnabled()) {

                    manager.requestAutofill(
                            getBridge().getWebView()
                    );

                    Log.d("AUTOFILL", "Autofill requested");

                    call.resolve();
                    return;
                }
            }

            call.reject("Autofill unavailable");
        });
    }

    @PluginMethod
    public void commit(PluginCall call) {

        getActivity().runOnUiThread(() -> {

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

                AutofillManager manager =
                        getActivity().getSystemService(
                                AutofillManager.class
                        );

                if (manager != null && manager.isEnabled()) {

                    manager.commit();

                    Log.d("AUTOFILL", "Autofill committed");

                    call.resolve();
                    return;
                }
            }

            call.reject("Autofill unavailable");
        });
    }
}