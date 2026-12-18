package com.ileco1.igis;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.AsyncTask;
import android.preference.PreferenceManager;
import android.util.Log;

import com.squareup.okhttp.*;

import org.json.JSONException;

import java.io.IOException;
import java.text.ParseException;

public class POSTGET extends AsyncTask<Void, Void, String> {
    private static final String TAG = "POSTGET";
    private static final String SERVER_IP_DEFAULT_VALUE = "163.8.43.58";

    private final String jsonString;
    @SuppressLint("StaticFieldLeak")
    private Context context;
    private final String url;
    private final RequestMethod requestMethod;
    private final OnDataReceivedListener dataReceivedListener;

    public interface OnDataReceivedListener {
        void onDataReceived(String response) throws JSONException, ClassNotFoundException, IllegalAccessException, ParseException;
        void onError(String errorMessage) throws JSONException, IllegalAccessException, ParseException;
    }

    public enum RequestMethod {
        GET,
        POST
    }

    public POSTGET(String jsonString,String url, Context context, RequestMethod requestMethod, OnDataReceivedListener listener) {
        super();
        this.jsonString = jsonString;
        this.context = context;
        SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context);
        String serverIP = sharedPreferences.getString("server_ip", SERVER_IP_DEFAULT_VALUE);
        this.url = url;
        this.requestMethod = requestMethod;
        this.dataReceivedListener = listener;
    }

    @Override
    protected String doInBackground(Void... voids) {
        try {
            OkHttpClient client = new OkHttpClient();
            //JSONObject jObj= new JSONObject(jsonString);
            //Log.d("Url postget",url);
            Request request;
            if (requestMethod == RequestMethod.GET) {
                //String urlParams=url+"?table="+jObj.getString("table")+"&where="+jObj.getString("where")+"&limit="+jObj.getInt("limit");
                request = new Request.Builder()
                        .url(url)
                        .build();
            } else { // POST request
                MediaType mediaType = MediaType.parse("application/json");
                RequestBody body = RequestBody.create(mediaType, jsonString);
                request = new Request.Builder()
                        .url(url)
                        .post(body)
                        .addHeader("Content-Type", "application/json")
                        .build();
            }
            Response response = client.newCall(request).execute();
            if (response.isSuccessful()) {
                return response.body().string();
            } else {
                return null;
            }
        } catch (IOException e) {
            Log.e(TAG, "Error sending/receiving data from server: " + e.getMessage());
            return null;
        }
    }

    @Override
    protected void onPostExecute(String result) {
        super.onPostExecute(result);
        if (result != null) {
            // Notify the listener that data is received
            try {
                dataReceivedListener.onDataReceived(result);
            } catch (JSONException | ClassNotFoundException | IllegalAccessException | ParseException e) {
                e.printStackTrace();
            }
        } else {
            // Notify the listener about the error
            try {
                dataReceivedListener.onError("Failed to send/receive data from server");
            } catch (JSONException | IllegalAccessException | ParseException e) {
                e.printStackTrace();
            }
        }

    }
}

