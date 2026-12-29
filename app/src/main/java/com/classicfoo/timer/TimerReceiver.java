package com.classicfoo.timer;
import android.content.*;
import android.app.NotificationManager;
import java.util.ArrayList;

public final class TimerReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        ArrayList<Timers.Entry> a=Timers.load(c);
        Timers.Entry t=Timers.get(a,i.getIntExtra("id",-1));
        if(Timers.STOP.equals(i.getAction())){
            if(t!=null)c.getSystemService(NotificationManager.class).cancel(t.id);
        }else if(Timers.FIRE.equals(i.getAction())){
            if(t!=null && "running".equals(t.state) && t.generation==i.getIntExtra("generation",-1)){
                if(t.left(c)<=500)Timers.finish(c,a,t);
                else if(Timers.allowed(c))Timers.schedule(c,t);
            }
        }else{
            for(Timers.Entry e:a)if("running".equals(e.state)){
                long left=e.left(c);
                if(left==0)Timers.finish(c,a,e);
                else if(Timers.allowed(c)){
                    // Rebase elapsed time on a new boot, preserve remaining time across wall clock changes.
                    Timers.begin(c,e,left);Timers.save(c,a);Timers.schedule(c,e);
                }
            }
        }
    }
}
