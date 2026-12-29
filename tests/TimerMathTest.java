package com.classicfoo.timer;
public class TimerMathTest {
    static void eq(Object a,Object b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){
        eq(TimerMath.duration(0,35,0),2100000L);
        eq(TimerMath.duration(1,2,3),3723000L);
        eq(TimerMath.remaining(10000,2500),7500L);
        eq(TimerMath.remaining(10000,11000),0L);
        eq(TimerMath.display(1001),"00:02");
        eq(TimerMath.display(0),"00:00");
        eq(TimerMath.display(3723000),"1:02:03");
        try { TimerMath.duration(0,60,0); throw new AssertionError(); } catch(IllegalArgumentException ok){}
        System.out.println("Timer math tests passed");
    }
}
