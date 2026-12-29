package com.classicfoo.timer;
import java.util.Locale;
public final class TimerMath {
    static long duration(int h,int m,int s) {
        if(h<0 || h>99 || m<0 || m>59 || s<0 || s>59) throw new IllegalArgumentException("Invalid duration");
        return (h*3600L+m*60L+s)*1000L;
    }
    static long remaining(long deadline,long now) { return Math.max(0,deadline-now); }
    static float alarmGain(long millis) {
        float x=Math.min(1f,Math.max(0f,millis/15000f));
        return 0.08f+0.92f*x*x;
    }
    static String display(long ms) {
        long secs=Math.max(0,(ms+999)/1000);
        return secs>=3600 ? String.format(Locale.ROOT,"%d:%02d:%02d",secs/3600,secs/60%60,secs%60)
                          : String.format(Locale.ROOT,"%02d:%02d",secs/60,secs%60);
    }
}
