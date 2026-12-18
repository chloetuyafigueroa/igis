package com.ileco1.igis;

public class MetaData {
    public static int txd;
    public static int gps_cnt;
    public static double lat; // Latitude
    public static double lon; // Longitude
    public static GPSTrackerService gpst;
    // public static GPSTrackerService2 gpst2;
    public static boolean FollowLocationEnabled;
    public static boolean timedIn;
    public static boolean temp_timedIn=false;
    public static long DEEP_SLEEP=1000 * 60 * 15;
    public static long MONITOR_TIME= 1000 * 60;
    public static long distance=500;
    public static String crew;
    public static String phone;
    public static boolean locationpermission=false;
    public static boolean isVerifying;
    public static boolean firstStart;
    public static boolean isOTP;
    public static int vcount=0;
    public static String code;
}
