package com.classicfoo.timer;

import android.app.*;
import android.content.*;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import org.json.*;
import java.util.*;

final class Timers {
    static final String FIRE="com.classicfoo.timer.FIRE", STOP="com.classicfoo.timer.STOP";
    static final String ACTIVE="active", ALARM="alarm", RINGING="ringing";
    static final int FLAGS=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
    static class Entry {
        int id, boot, generation;
        long total, remaining, wall, elapsed;
        String label,state;
        long left(Context c) {
            if(!"running".equals(state)) return remaining;
            return boot==boot(c) ? TimerMath.remaining(elapsed,SystemClock.elapsedRealtime())
                  : TimerMath.remaining(wall,System.currentTimeMillis());
        }
    }
    static int boot(Context c){return Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,0);}
    static android.content.SharedPreferences prefs(Context c){return c.getSharedPreferences("timers",Context.MODE_PRIVATE);}
    static ArrayList<Entry> load(Context c){
        ArrayList<Entry> result=new ArrayList<>();
        try {
            JSONArray a=new JSONArray(prefs(c).getString("items","[]"));
            for(int i=0;i<a.length();i++){
                JSONObject o=a.getJSONObject(i); Entry t=new Entry();
                t.id=o.getInt("id"); t.boot=o.optInt("boot"); t.generation=o.optInt("generation");
                t.total=o.getLong("total"); t.remaining=o.getLong("remaining"); t.wall=o.getLong("wall"); t.elapsed=o.getLong("elapsed");
                t.label=o.getString("label"); t.state=o.getString("state"); result.add(t);
            }
        }catch(JSONException ex){android.util.Log.e("Timer","Cannot read timer state",ex);}
        return result;
    }
    static void save(Context c,List<Entry> entries){
        JSONArray a=new JSONArray();
        try {
            for(Entry t:entries){JSONObject o=new JSONObject();
                o.put("id",t.id).put("boot",t.boot).put("generation",t.generation).put("total",t.total)
                 .put("remaining",t.remaining).put("wall",t.wall).put("elapsed",t.elapsed).put("label",t.label).put("state",t.state); a.put(o);}
            if(!prefs(c).edit().putString("items",a.toString()).commit())throw new IllegalStateException("Cannot save timer");
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
    static Entry get(List<Entry> a,int id){for(Entry t:a)if(t.id==id)return t;return null;}
    static AlarmManager manager(Context c){return c.getSystemService(AlarmManager.class);}
    static boolean allowed(Context c){return Build.VERSION.SDK_INT<31 || manager(c).canScheduleExactAlarms();}
    static boolean alerts(Context c){channels(c); NotificationManager n=c.getSystemService(NotificationManager.class);
        return n.areNotificationsEnabled() && n.getNotificationChannel(ALARM).getImportance()!=NotificationManager.IMPORTANCE_NONE;}
    static PendingIntent fire(Context c,Entry t){return PendingIntent.getBroadcast(c,t.id,new Intent(c,TimerReceiver.class).setAction(FIRE)
        .putExtra("id",t.id).putExtra("generation",t.generation),FLAGS);}
    static PendingIntent show(Context c){return PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),FLAGS);}
    static PendingIntent stop(Context c,Entry t){return PendingIntent.getBroadcast(c,t.id,new Intent(c,TimerReceiver.class).setAction(STOP).putExtra("id",t.id),FLAGS);}
    static void channels(Context c){
        NotificationManager n=c.getSystemService(NotificationManager.class);
        NotificationChannel active=new NotificationChannel(ACTIVE,"Running timers",NotificationManager.IMPORTANCE_LOW);
        active.setSound(null,null); n.createNotificationChannel(active);
        NotificationChannel alarm=new NotificationChannel(ALARM,"Timer finished",NotificationManager.IMPORTANCE_HIGH);
        alarm.setSound(timerSound(c),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        alarm.enableVibration(true); alarm.setVibrationPattern(new long[]{0,500,300,500,300,500}); n.createNotificationChannel(alarm);
        NotificationChannel ringing=new NotificationChannel(RINGING,"Ringing timers",NotificationManager.IMPORTANCE_HIGH);
        ringing.setSound(null,null);ringing.enableVibration(true);ringing.setVibrationPattern(new long[]{0,200,600,300});
        n.createNotificationChannel(ringing);
    }
    static android.net.Uri timerSound(Context c){
        try {
            RingtoneManager m=new RingtoneManager(c);
            m.setType(RingtoneManager.TYPE_NOTIFICATION|RingtoneManager.TYPE_ALARM);
            try(android.database.Cursor cursor=m.getCursor()){
                while(cursor.moveToNext()){
                    if("Timer Beep".equalsIgnoreCase(cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX)))
                        return m.getRingtoneUri(cursor.getPosition());
                }
            }
        }catch(RuntimeException ex){android.util.Log.i("Timer","Device tone list unavailable",ex);}
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
    }
    static void notifyRunning(Context c,Entry t){
        channels(c);
        if(!c.getSystemService(NotificationManager.class).areNotificationsEnabled())return;
        Notification n=new Notification.Builder(c,ACTIVE).setSmallIcon(R.drawable.ic_notification).setContentTitle(t.label)
          .setContentText("Timer running").setWhen(System.currentTimeMillis()+t.left(c)).setUsesChronometer(true)
          .setChronometerCountDown(true).setShowWhen(true).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(show(c)).build();
        c.getSystemService(NotificationManager.class).notify(t.id,n);
    }
    static void schedule(Context c,Entry t){
        long at=System.currentTimeMillis()+t.left(c);
        manager(c).setAlarmClock(new AlarmManager.AlarmClockInfo(at,show(c)),fire(c,t));
        notifyRunning(c,t);
    }
    static void cancel(Context c,Entry t){
        manager(c).cancel(fire(c,t)); c.getSystemService(NotificationManager.class).cancel(t.id);
        RingService.dismiss(t.id);
    }
    static void begin(Context c,Entry t,long ms){
        t.state="running";t.remaining=ms;t.generation++;t.boot=boot(c);
        t.wall=System.currentTimeMillis()+ms;t.elapsed=SystemClock.elapsedRealtime()+ms;
    }
    static void finish(Context c,List<Entry> a,Entry t){
        t.state="done";t.remaining=0;save(c,a);cancel(c,t);channels(c);
        if(!alerts(c))return;
        try {
            c.startForegroundService(new Intent(c,RingService.class).putExtra("id",t.id).putExtra("label",t.label));
        } catch(RuntimeException ex) {
            // A system restriction on starting a service must not suppress the timer alert.
            android.util.Log.w("Timer","Gradual ringing unavailable; using standard notification",ex);
            fallback(c,t);
        }
    }
    static void fallback(Context c,Entry t){
        Notification n=new Notification.Builder(c,ALARM).setSmallIcon(R.drawable.ic_notification)
          .setContentTitle(t.label+" finished").setContentText("Time's up").setCategory(Notification.CATEGORY_ALARM)
          .setContentIntent(show(c)).setAutoCancel(true).setTimeoutAfter(120000)
          .addAction(new Notification.Action.Builder(null,"Dismiss",stop(c,t)).build()).build();
        n.flags|=Notification.FLAG_INSISTENT;
        if(alerts(c))c.getSystemService(NotificationManager.class).notify(t.id,n);
    }
}
