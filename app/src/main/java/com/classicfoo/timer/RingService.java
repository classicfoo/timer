package com.classicfoo.timer;

import android.app.*;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import java.util.LinkedHashMap;

/** Plays the chosen system alarm sound at a local, gradually increasing gain. */
public final class RingService extends Service {
    private static final int NOTIFICATION=50;
    private static final String SILENCE="com.classicfoo.timer.SILENCE";
    private static RingService instance;
    private final LinkedHashMap<Integer,String> ringing=new LinkedHashMap<>();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Ringtone tone;
    private long started;
    private PowerManager.WakeLock wake;

    static void dismiss(int id){
        RingService service=instance;
        if(service!=null)service.remove(id);
    }
    @Override public void onCreate(){super.onCreate();instance=this;}
    @Override public IBinder onBind(Intent i){return null;}
    private Notification build(){
        String last="Timer";for(String label:ringing.values())last=label;
        String title=ringing.size()>1?ringing.size()+" timers finished":last+" finished";
        PendingIntent stop=PendingIntent.getService(this,0,new Intent(this,RingService.class).setAction(SILENCE),Timers.FLAGS);
        Notification.Builder builder=new Notification.Builder(this,Timers.RINGING).setSmallIcon(R.drawable.ic_notification).setContentTitle(title)
          .setContentText("Time’s up").setCategory(Notification.CATEGORY_ALARM).setContentIntent(Timers.show(this))
          .setOngoing(true).setOnlyAlertOnce(true)
          .addAction(new Notification.Action.Builder(null,"Silence",stop).build());
        if(Build.VERSION.SDK_INT>=31)builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return builder.build();
    }
    @Override public int onStartCommand(Intent i,int flags,int startId){
        if(i==null||SILENCE.equals(i.getAction())){stopRinging();return START_NOT_STICKY;}
        int id=i.getIntExtra("id",-1);
        Timers.Entry entry=Timers.get(Timers.load(this),id);
        if(entry==null||!"done".equals(entry.state)){if(ringing.isEmpty())stopSelf();return START_NOT_STICKY;}
        boolean wasEmpty=ringing.isEmpty();
        ringing.put(id,entry.label);
        try {
            startForeground(NOTIFICATION,build());
        }catch(RuntimeException e){
            Timers.fallback(this,entry);stopRinging();return START_NOT_STICKY;
        }
        if(wasEmpty){
            started=SystemClock.elapsedRealtime();
            try {
                PowerManager pm=getSystemService(PowerManager.class);
                wake=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Timer:GradualAlarm");
                wake.acquire(120000);
            }catch(RuntimeException ex){android.util.Log.w("Timer","Ring wake lock unavailable",ex);}
            try {
                NotificationChannel selection=getSystemService(NotificationManager.class).getNotificationChannel(Timers.ALARM);
                Uri uri=selection==null?Timers.timerSound(this):selection.getSound();
                if(uri!=null){
                    tone=RingtoneManager.getRingtone(this,uri);
                    if(tone!=null){
                        tone.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
                        tone.setLooping(true);
                        tone.setVolume(TimerMath.alarmGain(0));
                        tone.play();
                    }
                }
            }catch(RuntimeException e){
                android.util.Log.w("Timer","Cannot play selected tone",e);
                Timers.fallback(this,entry);stopRinging();return START_NOT_STICKY;
            }
            handler.post(ramp);
        }
        return START_NOT_STICKY;
    }
    private final Runnable ramp=new Runnable(){public void run(){
        long ms=SystemClock.elapsedRealtime()-started;
        if(ms>=120000||ringing.isEmpty()){stopRinging();return;}
        if(tone!=null){
            try{tone.setVolume(TimerMath.alarmGain(ms));}
            catch(RuntimeException e){android.util.Log.w("Timer","Cannot adjust ringtone volume",e);}
        }
        handler.postDelayed(this,250);
    }};
    private void remove(int id){
        if(ringing.remove(id)==null)return;
        if(ringing.isEmpty())stopRinging();
        else getSystemService(NotificationManager.class).notify(NOTIFICATION,build());
    }
    private void release(){
        handler.removeCallbacks(ramp);
        if(tone!=null){try{tone.stop();}catch(RuntimeException ignored){}tone=null;}
        if(wake!=null){if(wake.isHeld())wake.release();wake=null;}
        ringing.clear();
    }
    private void stopRinging(){release();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
    @Override public void onDestroy(){release();if(instance==this)instance=null;super.onDestroy();}
}
