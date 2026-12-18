package com.ileco1.igis;

import android.annotation.SuppressLint;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Iterator;
import java.util.Locale;

public class PlottingHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME="asplan.db";
    private static final int DATABASE_VERSION=2;
    Context ctx;
    PlottingHelper(Context context) {
        //super(context, context.getExternalFilesDir(null).getAbsolutePath() + "/" +  DATABASE_NAME, null, DATABASE_VERSION );
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
        ctx = context;
    }
    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE gps (_id INTEGER  PRIMARY KEY AUTOINCREMENT,phone TEXT,message TEXT,crew TEXT,date TEXT,geom TEXT,updated NUMERIC,battery INTEGER,members TEXT );");
    }
    @Override
        public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {

        }
    public SQLiteDatabase openDataBase() throws SQLException {
        File dbFile = ctx.getDatabasePath(DATABASE_NAME);
        return SQLiteDatabase.openDatabase(dbFile.getPath(), null, SQLiteDatabase.NO_LOCALIZED_COLLATORS | SQLiteDatabase.CREATE_IF_NECESSARY);
    }
    public String getGeom(Cursor c) {return(c.getString(1));}
    public Integer getID(Cursor c) {return(c.getInt(0));}
    public Object getValue(Cursor c, String columnName) {
        int i = c.getColumnIndexOrThrow(columnName);

        switch (c.getType(i)) {
            case Cursor.FIELD_TYPE_INTEGER:
                return c.getInt(i);
            case Cursor.FIELD_TYPE_FLOAT:
                return c.getFloat(i);
            case Cursor.FIELD_TYPE_STRING:
                return c.getString(i);
            case Cursor.FIELD_TYPE_BLOB:
                return c.getBlob(i);
            default:
                return null;
        }
    }
    public JSONArray getPendingGPS(){
        JSONArray jArr=new JSONArray();
        SQLiteDatabase db = this.getReadableDatabase();
        DateFormat df = new SimpleDateFormat("yyMMddHHmmss");
        DateFormat df1 = new SimpleDateFormat("MM/dd/yy  hh:mm:ss a");

        try {
            Cursor c=db.rawQuery("SELECT phone,message,crew,date,geom,battery FROM gps WHERE updated=0", null);

            if(c!=null && c.getCount()>0) {
                c.moveToFirst();
                do {
                    JSONObject jsobID =new JSONObject();
                    jsobID.put("phone", c.getString(0));
                    jsobID.put("message", c.getString(1));
                    jsobID.put("crew", c.getString(2));
                    jsobID.put("date", df1.format(df.parse(c.getString(3))).toUpperCase(Locale.ROOT));
                    jsobID.put("geom", c.getString(4));
                    jsobID.put("battery", c.getInt(5));
                    jArr.put(jsobID);
                } while (c.moveToNext());
                c.close();
            }
        } catch (Exception e) { e.printStackTrace();}
        System.out.println(jArr);
        return jArr;
    }
    public JSONArray getGPSroute(){
        JSONArray jArr=new JSONArray();
        SQLiteDatabase db = this.getReadableDatabase();
        DateFormat df = new SimpleDateFormat("yyMMddHHmmss");
        DateFormat df1 = new SimpleDateFormat("MM/dd/yy  hh:mm:ss a");

        try {
            Cursor c=db.rawQuery("SELECT _id,phone,message,crew,date,geom,updated,battery FROM gps", null);

            if(c!=null && c.getCount()>0) {
                c.moveToFirst();
                do {
                    JSONObject jsobID =new JSONObject();
                    jsobID.put("_id", c.getString(0));
                    jsobID.put("phone", c.getString(1));
                    jsobID.put("message", c.getString(2));
                    jsobID.put("crew", c.getString(3));
                    jsobID.put("date", df1.format(df.parse(c.getString(4))).toUpperCase(Locale.ROOT));
                    jsobID.put("geom", c.getString(5));
                    jsobID.put("updated", c.getInt(6));
                    jsobID.put("battery", c.getInt(7));
                    jArr.put(jsobID);
                } while (c.moveToNext());
                c.close();
            }
        } catch (Exception e) { e.printStackTrace();}
        System.out.println(jArr);
        return jArr;
    }
    public static ContentValues objectToContentValues(JSONObject jsob) throws IllegalAccessException, JSONException {
        ContentValues cv = new ContentValues();
        for (Iterator<String> key = jsob.keys(); key.hasNext();) {
            String item=key.next();
            switch (item) {
                case "type":
                    cv.put(item, jsob.getInt(item));
                    break;
                case "existing":
                    if (jsob.has(item) && !jsob.isNull(item)) {

                        Object value = jsob.get(item);

                        if (value instanceof Boolean) {
                            cv.put(item, (Boolean) value ? 1 : 0);
                        } else if (value instanceof Integer) {
                            cv.put(item, (Integer) value);
                        } else if (value instanceof String) {
                            cv.put(item, Boolean.parseBoolean((String) value) ? 1 : 0);
                        } else {
                            cv.put(item, 0);
                        }

                    } else {
                        cv.put(item, 0);
                    }
                    break;
                case "bearing":
                case "bearing1":
                case "bearing2":
                    cv.put(item, jsob.getDouble(item));
                    break;
                default:
                    cv.put(item, jsob.getString(item));
                    break;
            }

            System.out.println(item+":"+jsob.get(item));
        }

        return cv;
    }
    public void upsertGPS(JSONObject jsob) throws JSONException, IllegalAccessException {
        System.out.println("unserting GPS:");
        ContentValues cv = objectToContentValues(jsob);
        Integer _id= searchIdbyPole(jsob.getString("date"), "gps", "date");
        System.out.println("upsertPoleID:"+_id);
        getWritableDatabase().delete("gps", "_id = (SELECT _id FROM gps ORDER BY date ASC LIMIT 1) AND (SELECT COUNT(*) FROM gps) > 100",null);        if (_id>0){cv.put("_id", _id);}
        int id = (int) getWritableDatabase().insertWithOnConflict("gps", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
        if (id == -1) {getWritableDatabase().update("gps", cv, "_id=?", new String[] {cv.getAsString("_id")});  }
    }
    public void insertGPS(JSONObject jsob) throws JSONException, IllegalAccessException {
        System.out.println("inserting GPS:");
        ContentValues cv = objectToContentValues(jsob);
        getWritableDatabase().delete("gps", "_id = (SELECT _id FROM gps ORDER BY date ASC LIMIT 1) AND (SELECT COUNT(*) FROM gps) > 100",null);
        getWritableDatabase().insert("gps", "name", cv);
    }
    @SuppressLint("Range")
    public Integer searchIdbyPole(String pole, String table, String pn){
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor c=db.rawQuery("SELECT _id FROM "+table+" WHERE "+pn+"='"+pole+"'", null);
        if (c.moveToFirst())
            return c.getInt(c.getColumnIndex("_id"));
        return -1;
    }
}