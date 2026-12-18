package com.ileco1.igis;

import android.telephony.PhoneStateListener;
import android.telephony.ServiceState;
import android.telephony.SignalStrength;
import android.util.Log;

public class MyPhoneStateListener extends PhoneStateListener {
    static int mSignalStrength = 0;
    static String phonestate;

    @Override
    public void onServiceStateChanged(ServiceState serviceState) {
        super.onServiceStateChanged(serviceState);

        switch(serviceState.getState()) {
            case ServiceState.STATE_EMERGENCY_ONLY:
                phonestate = "STATE_EMERGENCY_ONLY";
                break;
            case ServiceState.STATE_IN_SERVICE:
                phonestate = "STATE_IN_SERVICE";
                break;
            case ServiceState.STATE_OUT_OF_SERVICE:
                phonestate = "STATE_OUT_OF_SERVICE";
                break;
            case ServiceState.STATE_POWER_OFF:
                phonestate = "STATE_POWER_OFF";
                break;
            default:
                phonestate = "Unknown";
                break;
        }
    }

    @Override
    public void onSignalStrengthsChanged(SignalStrength signalStrength) {
        super.onSignalStrengthsChanged(signalStrength);
        mSignalStrength = signalStrength.getGsmSignalStrength();
        mSignalStrength = (2 * mSignalStrength) - 113; // -> dBm
        Log.d(getClass().getCanonicalName(), "------ gsm signal --> " + mSignalStrength);

        if (mSignalStrength > 30) {
            Log.d(getClass().getCanonicalName(), "Signal GSM : Good");


        } else if (mSignalStrength > 20 && mSignalStrength < 30) {
            Log.d(getClass().getCanonicalName(), "Signal GSM : Average");


        } else if (mSignalStrength < 20 && mSignalStrength > 3) {
            Log.d(getClass().getCanonicalName(), "Signal GSM : Weak");


        } else if (mSignalStrength < 3) {
            Log.d(getClass().getCanonicalName(), "Signal GSM : Very weak");


        }
    }
}

