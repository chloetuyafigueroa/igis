package com.ileco1.igis;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.preference.PreferenceManager;
import android.telephony.SmsManager;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;

import com.google.android.gms.location.*;
import com.google.android.gms.location.LocationRequest;

import org.osgeo.proj4j.BasicCoordinateTransform;
import org.osgeo.proj4j.CRSFactory;
import org.osgeo.proj4j.CoordinateReferenceSystem;
import org.osgeo.proj4j.ProjCoordinate;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Locale;
import java.util.Set;

public class GPSTrackerService extends Service {

    private static final String CHANNEL_ID = "gps_tracker_channel";
    private static final String CHANNEL_NAME = "GPSTracker Notification";
    NotificationChannel channel;
    private static final String iCHANNEL_ID = "igps_tracker_channel";
    private static final String iCHANNEL_NAME = "iGPSTracker Notification";
    NotificationChannel ichannel;
    private PowerManager.WakeLock wakeLock;
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private HandlerThread handlerThread;
    private Handler handler;
    SharedPreferences prefs;
    PlottingHelper pHelper;
    public MyPhoneStateListener mPhoneStatelistener;
    private AlarmManager alarmManager;
    private PendingIntent alarmIntent;

    private Context mContext;
    boolean canGetLocation = false;
    Location location;
    public static double latitude;
    public static double longitude;
    public static double prevLat;
    public static double prevLon;
    private static final long MIN_DISTANCE_CHANGE_FOR_UPDATES = 0;
    private static final String TAG = "GPSTrackerService";
    private BatteryLevelReceiver batteryLevelReceiver;
    private static PowerManager pm;

    private static final long HIGH_BATTERY_MIN_TIME_BW_UPDATES = 1000; // 1 second
    private static final long MEDIUM_BATTERY_MIN_TIME_BW_UPDATES = 1000 * 60; // 1 minute
    private static final long LOW_BATTERY_MIN_TIME_BW_UPDATES = 1000 * 60 * 5; // 5 minutes
    private static final long DEEP_SLEEP_MIN_TIME_BW_UPDATES = 1000 * 60 * 15; // 15 minutes

    @SuppressLint({"MissingPermission", "BatteryLife"})
    @RequiresApi(api = Build.VERSION_CODES.O)
    @Override
    public void onCreate() {
        super.onCreate();
        mContext = this;
        mPhoneStatelistener = new MyPhoneStateListener();
        //pHelper = new PlottingHelper(this);
        prefs = PreferenceManager.getDefaultSharedPreferences(this);
        pHelper=new PlottingHelper(this);
        pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MyApp::GPSTrackerWakeLock");
        wakeLock.acquire();

        MetaData.gpst = this;
        handlerThread = new HandlerThread("LocationHandlerThread");
        handlerThread.start();
        handler = new Handler(handlerThread.getLooper());

        alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, RestartServiceReceiver.class);
        alarmIntent = PendingIntent.getBroadcast(this, 0, intent, PendingIntent.FLAG_IMMUTABLE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            channel = new NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW);
            NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            manager.createNotificationChannel(channel);
            ichannel = new NotificationChannel(iCHANNEL_ID, iCHANNEL_NAME, NotificationManager.IMPORTANCE_LOW);
            NotificationManager imanager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            imanager.createNotificationChannel(ichannel);
        }

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        setupLocationUpdates();

    }

    @SuppressLint("LongLogTag")
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        long interval = getUpdateIntervalBasedOnBattery(); Log.d(TAG, "Setting alarm with interval: " + interval);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && (MetaData.timedIn)) {
            Log.d("GPSTracker Notification","GPSTracker Notification running...");
            createNotification();
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && (MetaData.temp_timedIn)) {
            Log.d("iGPSTracker Notification","iGPSTracker Notification running...");
            //createInvisibleNotification();
        }
        Set<String> members = prefs.getStringSet("team_members", null);
        if (members != null) {
            memberArray = members.toArray(new String[0]);
            Log.d("GPS tracker-members:", Arrays.toString(memberArray));
        }
        //Log.d("battery level:","#"+BatteryLevelReceiver.getBatteryLevel(mContext));
        alarmManager.setRepeating(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime(), 1000 * 60 * 15, alarmIntent);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();

        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }

        if (fusedLocationClient != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }

        if (handlerThread != null) {
            handlerThread.quitSafely();
        }

        if (batteryLevelReceiver != null) {
            unregisterReceiver(batteryLevelReceiver);
        }

        if (alarmManager != null && alarmIntent != null) {
            alarmManager.cancel(alarmIntent);
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void setupLocationUpdates() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult locationResult) {

                if (locationResult == null) {
                    return;
                }
                for (Location location : locationResult.getLocations()) {
                    if (location != null) {
                        latitude = location.getLatitude();
                        longitude = location.getLongitude();
                        MetaData.lat = latitude;
                        MetaData.lon = longitude;
                        if (!MetaData.FollowLocationEnabled) {
                            try {
                                if(coordistance() > MetaData.distance) {
                                    storeGPS(latitude, longitude);
                                    Log.d(TAG, "Location: " + location.getLatitude() + ", " + location.getLongitude());
                                    prevLat=latitude;
                                    prevLon=longitude;
                                }
                            } catch (JSONException | IllegalAccessException e) {
                                e.printStackTrace();
                            }
                        }

                    }
                }
            }
        };

        long updateInterval = getUpdateIntervalBasedOnBattery();
        LocationRequest locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, updateInterval)
                .setMinUpdateIntervalMillis(updateInterval/2)
                .setIntervalMillis(updateInterval)
                .build();

        if (ActivityCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            // TODO: Consider calling
            //    ActivityCompat#requestPermissions
            // here to request the missing permissions, and then overriding
            //   public void onRequestPermissionsResult(int requestCode, String[] permissions,
            //                                          int[] grantResults)
            // to handle the case where the user grants the permission. See the documentation
            // for ActivityCompat#requestPermissions for more details.
            return;
        }
        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, handlerThread.getLooper());
    }

    public static double coordistance(){
        return computedistance(new ProjCoordinate(prevLon,prevLat),
                new ProjCoordinate(longitude,latitude));
    }
    public static double computedistance(ProjCoordinate point1, ProjCoordinate point2) {
        double theta = point1.y - point2.y;
        double dist = Math.sin(deg2rad(point1.x))
                * Math.sin(deg2rad(point2.x))
                + Math.cos(deg2rad(point1.x))
                * Math.cos(deg2rad(point2.x)
                * Math.cos(deg2rad(theta)));
        dist = Math.acos(dist);
        dist = rad2deg(dist);
        dist = dist * 111.32 * 1000;
        return (dist);
    }
    private static double deg2rad(double deg) {
        return (deg * Math.PI / 180.0);
    }

    private static double rad2deg(double rad) {
        return (rad * 180.0 / Math.PI);
    }
    private String[] memberArray = new String[0];

    public void storeGPS(Double lat, Double lon) throws JSONException, IllegalAccessException {
        JSONObject gpsObject = new JSONObject();
        DateFormat df = new SimpleDateFormat("MM/dd/yy hh:mm:ss a");
        DateFormat df1 = new SimpleDateFormat("yyMMddHHmmss");
        String date = df.format(Calendar.getInstance().getTime()).toUpperCase(Locale.ROOT);
        String date1 = df1.format(Calendar.getInstance().getTime());
        try {
            gpsObject.put("crew", prefs.getString("crew", "Tigbauan"));
            gpsObject.put("members", Arrays.toString(memberArray));
            gpsObject.put("message", "location\\" + lat + ";" + lon + "\\" + date1 + "\\" + prefs.getString("crew", "Tigbauan") + "\\" + BatteryLevelReceiver.getBatteryLevel(mContext));
            gpsObject.put("phone", prefs.getString("my_number", "value"));
            gpsObject.put("date", date);
            gpsObject.put("geom", Point(lat, lon));
            gpsObject.put("updated", 0);
            gpsObject.put("battery", BatteryLevelReceiver.getBatteryLevel(mContext));
        } catch (JSONException e) {
            e.printStackTrace();
        }
        JSONArray gArr = new JSONArray(pHelper.getPendingGPS().toString());
        gArr.put(gpsObject);

        post(gArr, gpsObject);
    }

    public String Point(Double lat, Double lon) {
        return "POINT(" + invertCoor(new ProjCoordinate(lon, lat)).x
                + " " + invertCoor(new ProjCoordinate(lon, lat)).y + ")";
    }
    public static ProjCoordinate invertCoor(ProjCoordinate srcCoord) {

        //Coordinate targetGeometry;
        double latitude;
        double longitude;

        CRSFactory factory = new CRSFactory();
        CoordinateReferenceSystem srcCrs = factory.createFromName("EPSG:4674");
        CoordinateReferenceSystem dstCrs = factory.createFromName("EPSG:32651");
        BasicCoordinateTransform transform = new BasicCoordinateTransform(srcCrs, dstCrs);
        //ProjCoordinate srcCoord = new ProjCoordinate(y, x);
        ProjCoordinate dstCoord = new ProjCoordinate();
        transform.transform(srcCoord, dstCoord);
        //dstCoord.toString();

        return dstCoord;
    }
    private void post(JSONArray jArr, JSONObject jOb) throws JSONException {
        String url1 =  prefs.getString("serverUrl", "http://172.21.102.53:8080/Omms/iGIS") + "?table=gps";
        Log.d("url1:",url1);
        Log.d("jArr:",jArr.toString());
        Set<String> members = prefs.getStringSet("team_members", null);
        String[] memberArr = new String[0];
        if (members != null) {
            memberArr = members.toArray(new String[0]);
        }
        String[] finalMemberArr = memberArr;
        POSTGET getDataTask1 = new POSTGET(jArr.toString(), url1, this, POSTGET.RequestMethod.POST, new POSTGET.OnDataReceivedListener() {
            DateFormat df = new SimpleDateFormat("yyMMddHHmmss");
            DateFormat df1 = new SimpleDateFormat("MM/dd/yy hh:mm:ss a");

            @Override
            public void onDataReceived(String response) throws JSONException, IllegalAccessException, ParseException {
                for (int k = 0; k < jArr.length(); k++) {
                    JSONObject jsob = (JSONObject) jArr.get(k);
                    jsob.put("updated", 1);
                    jsob.put("members", Arrays.toString(finalMemberArr));
                    jsob.put("battery", GPSTrackerService.BatteryLevelReceiver.getBatteryLevel(mContext));
                    jsob.put("date", df.format(df1.parse(jsob.getString("date").toLowerCase(Locale.ROOT))));
                    pHelper.upsertGPS(jsob);
                    MetaData.gps_cnt = 0;
                }
                Log.d(TAG, "Response from server: " + response);
            }

            @RequiresApi(api = Build.VERSION_CODES.P)
            @Override
            public void onError(String errorMessage) throws JSONException, IllegalAccessException, ParseException {
                jOb.put("updated", 0);
                jOb.put("date", df.format(df1.parse(jOb.getString("date").toLowerCase(Locale.ROOT))));
                pHelper.insertGPS(jOb);
                MetaData.gps_cnt++;
                if (MetaData.gps_cnt > 50) {
                    setGPS();
                    MetaData.gps_cnt = 0;
                }
                Log.e(TAG, "Error: " + errorMessage);
            }
        });
        getDataTask1.execute();
    }

    public String servers = null;

    @RequiresApi(api = Build.VERSION_CODES.P)
    public void setGPS(){
        Set<String> selections = prefs.getStringSet("multiselect", null);      //SERVERS
        String[] selected = selections.toArray(new String[] {});

        try {
            if (selected.length==1){
                String a = selected[0];
                if (a.equals("server1")) {
                    servers = prefs.getString("server1", "value");
                }
                else {
                    servers = prefs.getString("server2", "value");
                }
                AutoSendGPS(servers);

            }


        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    @RequiresApi(api = Build.VERSION_CODES.P)
    public void AutoSendGPS(String Addrs) throws JSONException {
        System.out.println("from AutoSendGPS");
        @SuppressLint("SimpleDateFormat") DateFormat df = new SimpleDateFormat("yyMMddHHmmss");
        String date = df.format(Calendar.getInstance().getTime());
        JSONObject smsObject = new JSONObject();
        String smsGPS="location\\" + latitude +";"+longitude +
                "\\" + date + "\\" + prefs.getString("crew", "Tigbauan"+ "\\" + BatteryLevelReceiver.getBatteryLevel(mContext));
        sendSMS(Addrs,smsGPS);

    }

    public void sendSMS(String Addrs,String sms){
        SmsManager
                .getDefault()
                .sendTextMessage(Addrs, null, sms, null, null);

    }
    private long getUpdateIntervalBasedOnBattery() {
        int batteryLevel = BatteryLevelReceiver.getBatteryLevel(mContext);
        if(pm.isInteractive()) {
            if (batteryLevel >= 50) {
                return HIGH_BATTERY_MIN_TIME_BW_UPDATES;
            } else if (batteryLevel >= 20) {
                return MEDIUM_BATTERY_MIN_TIME_BW_UPDATES;
            } else {
                return LOW_BATTERY_MIN_TIME_BW_UPDATES;
            }
        }else{
            return MetaData.DEEP_SLEEP;
        }
    }
    public void closeNotification(){
        stopForeground(true);
    }

    public void createInvisibleNotification() {
        NotificationManager notificationManager = null;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            notificationManager = getSystemService(NotificationManager.class);
        }
        //String iCHANNEL_ID = "invisible_channel"; // Define your channel ID
        Log.d("iGPSTracker","Invisible notification created");
        // Create Notification Channel for Android O and above
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            //String channelName = "Invisible Notifications";
            String channelDescription = "Channel for invisible notifications";
            int importance = NotificationManager.IMPORTANCE_LOW;

            NotificationChannel ichannel = new NotificationChannel(iCHANNEL_ID, iCHANNEL_NAME, importance);
            ichannel.setDescription(channelDescription);
            ichannel.setShowBadge(false); // Prevents the icon badge count
            ichannel.setSound(null, null); // Disable sound
            ichannel.enableVibration(false); // Disable vibration

            notificationManager.createNotificationChannel(ichannel);
        }

        // Create an Intent for the activity you want to start
        Intent resultIntent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, resultIntent, PendingIntent.FLAG_IMMUTABLE);

        // Create the notification
        Notification notification = new NotificationCompat.Builder(this, iCHANNEL_ID)
                .setSmallIcon(R.drawable.transparent) // Required small icon
                .setContentTitle("iGPSTracker Notification")
                .setContentText("")
                .setContentIntent(pi)
                .setPriority(NotificationCompat.PRIORITY_MIN) // Set priority to minimum
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setSound(null) // Disable sound
                .setVibrate(new long[]{0L}) // Disable vibration
                .build();

        // Show the notification
        startForeground(108, notification);
    }


    public void createNotification() {
        NotificationManager notificationManager = null;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            notificationManager = getSystemService(NotificationManager.class);
        }

        // Create Notification Channel for Android O and above
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            //String channelId = "gps_tracker_channel";
            CharSequence channelName = "GPS Tracker Channel";
            String channelDescription = "Channel for invisible notifications";
            int importance = NotificationManager.IMPORTANCE_LOW;

            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance);
            channel.setDescription(channelDescription);
            channel.setShowBadge(false); // Prevents the icon badge count
            channel.setSound(null, null); // Disable sound
            channel.enableVibration(false); // Disable vibration
            notificationManager.createNotificationChannel(channel);
        }

        // Create an Intent for the activity you want to start
        Intent resultIntent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, resultIntent, PendingIntent.FLAG_IMMUTABLE);

        // Create the notification
        Notification notification = new NotificationCompat.Builder(this, "gps_tracker_channel")
                .setSmallIcon(R.drawable.ileco1) // Required small icon
                .setContentTitle("Safety first!")
                .setContentText("")
                .setContentIntent(pi)
                .setPriority(NotificationCompat.PRIORITY_MIN) // Set priority to minimum
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setSound(null) // Disable sound
                .setVibrate(new long[]{0L}) // Disable vibration
                .build();

        // Show the notification
        startForeground(108, notification);
    }


    public static class BatteryLevelReceiver extends BroadcastReceiver {
        private static int batteryLevel = 0;

        @Override
        public void onReceive(Context context, Intent intent) {
            updateBatteryLevel(context, intent);
        }
        private void updateBatteryLevel(Context context, Intent intent) {
            if (intent != null && intent.hasExtra(BatteryManager.EXTRA_LEVEL)) {
                // Use intent if available
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                if (level != -1 && scale != -1) {
                    batteryLevel = (int) ((level / (float) scale) * 100);
                    return;
                }
            }

            // Fallback: query BatteryManager directly (works even in deep sleep)
            BatteryManager bm = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);
            if (bm != null) {
                batteryLevel = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            }
        }
        public static int getBatteryLevel(Context context) {
            // Actively query to ensure freshness (even in deep sleep)
            BatteryManager bm = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);
            if (bm != null) {
                batteryLevel = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            }
            return batteryLevel;
        }
    }

    public static class RestartServiceReceiver extends BroadcastReceiver {
        @SuppressLint("UnsafeProtectedBroadcastReceiver")
        @Override
        public void onReceive(Context context, Intent intent) {
            Log.d(TAG, "Alarm received, restarting service.");
            Intent serviceIntent = new Intent(context, GPSTrackerService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && MetaData.timedIn) {
                context.startForegroundService(serviceIntent);
            } else {
                context.startService(serviceIntent);
            }
        }
    }
}

