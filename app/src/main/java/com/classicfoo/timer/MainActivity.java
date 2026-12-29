package com.classicfoo.timer;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;

public final class MainActivity extends Activity {
    private static final int BG=0xfffafafa, INK=0xff151515, MUTED=0xff676767, LINE=0xffdededb, RED=0xffc92b35;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private LinearLayout list, composer, hero;
    private int selectedId=-1;
    private boolean adding=false;
    private TextView warning, listTitle;
    private EditText hours, minutes, seconds, label;
    private Dial setup;
    private final Map<Integer,TextView> timeViews=new HashMap<>();
    private final Map<Integer,Dial> dials=new HashMap<>();
    private String structure="";
    private boolean visible;
    private final Runnable ticker=new Runnable(){public void run(){if(visible){refresh(false);handler.postDelayed(this,250);}}};

    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private GradientDrawable box(int color,int border,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
        if(border!=0)d.setStroke(dp(1),border);return d;
    }
    private TextView text(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void spacer(LinearLayout l,int h){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private Button button(String title,boolean main,Runnable action){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(15);b.setTextColor(main?Color.WHITE:INK);
        b.setBackground(box(main?INK:BG,main?0:LINE,12));b.setMinHeight(dp(46));b.setMinimumHeight(dp(46));b.setPadding(dp(10),0,dp(10),0);
        b.setOnClickListener(v->action.run());return b;
    }
    private void weight(LinearLayout r,View v,int right){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1);
        p.rightMargin=dp(right);r.addView(v,p);
    }
    private EditText field(String value,String desc){
        EditText e=new EditText(this);e.setSingleLine(true);e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2)});
        e.setGravity(Gravity.CENTER);e.setTextSize(30);e.setTypeface(Typeface.MONOSPACE);
        e.setTextColor(INK);e.setBackground(box(Color.WHITE,LINE,12));e.setPadding(dp(4),dp(10),dp(4),dp(10));
        e.setContentDescription(desc);e.setSelectAllOnFocus(true);e.setText(value);
        e.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){updateSetup();}
            public void afterTextChanged(android.text.Editable ed){}
        });
        return e;
    }
    private LinearLayout timeField(EditText e,String title){
        LinearLayout c=column();c.addView(e,new LinearLayout.LayoutParams(-1,dp(60)));
        TextView t=text(title,12,MUTED,false);t.setGravity(Gravity.CENTER);c.addView(t);return c;
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);Timers.channels(this);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        LinearLayout root=column();root.setPadding(dp(20),dp(16),dp(20),dp(24));root.setFocusableInTouchMode(true);
        scroll.addView(root,new ScrollView.LayoutParams(-1,-2));
        if(Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(safe.left,safe.top,safe.right,safe.bottom);return insets;
        });
        setContentView(scroll);root.requestFocus();
        LinearLayout header=row();
        TextView title=text("Timer",31,INK,true);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(button("Sound",false,this::soundSettings));root.addView(header);
        warning=text("",13,MUTED,false);warning.setPadding(0,dp(10),0,dp(10));
        warning.setOnClickListener(v->permissions());root.addView(warning);
        composer=column();root.addView(composer);
        hero=column();root.addView(hero);
        setup=new Dial();setup.large=true;
        LinearLayout.LayoutParams dialParams=new LinearLayout.LayoutParams(-1,-2);
        dialParams.gravity=Gravity.CENTER;composer.addView(setup,dialParams);
        spacer(composer,14);
        LinearLayout input=row();
        hours=field("00","Hours");minutes=field("00","Minutes");seconds=field("00","Seconds");
        weight(input,timeField(hours,"HOURS"),8);weight(input,timeField(minutes,"MINUTES"),8);weight(input,timeField(seconds,"SECONDS"),0);composer.addView(input);
        spacer(composer,14);
        label=new EditText(this);label.setSingleLine(true);label.setHint("Name (optional)");label.setTextColor(INK);label.setHintTextColor(MUTED);
        label.setTextSize(15);label.setPadding(dp(12),0,dp(12),0);label.setBackground(box(Color.WHITE,LINE,12));
        label.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});
        composer.addView(label,new LinearLayout.LayoutParams(-1,dp(48)));spacer(composer,10);
        composer.addView(button("Start timer",true,this::start),new LinearLayout.LayoutParams(-1,dp(52)));
        if(b!=null){selectedId=b.getInt("selected",-1);adding=b.getBoolean("adding",false);}
        spacer(root,25);
        listTitle=text("Your timers",20,INK,true);root.addView(listTitle);spacer(root,10);list=column();root.addView(list);
        updateSetup();refresh(true);
    }
    private int number(EditText e){try{return Integer.parseInt(e.getText().toString());}catch(Exception x){return 0;}}
    private long duration(){return TimerMath.duration(number(hours),number(minutes),number(seconds));}
    private void updateSetup(){if(setup==null||hours==null||minutes==null||seconds==null)return;
        try{long ms=duration();setup.setValue(ms,dialScale(ms));}catch(IllegalArgumentException e){setup.setValue(0,3600000);}}
    private void resetInputs(){hours.setText("00");minutes.setText("00");seconds.setText("00");label.setText("");hideKeyboard();}
    private long dialScale(long ms){return Math.max(3600000L,((ms+3599999L)/3600000L)*3600000L);}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putInt("selected",selectedId);out.putBoolean("adding",adding);}
    private void hideKeyboard(){View v=getCurrentFocus();if(v!=null){getSystemService(InputMethodManager.class).hideSoftInputFromWindow(v.getWindowToken(),0);v.clearFocus();}}
    private void soundSettings(){
        startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())
            .putExtra(Settings.EXTRA_CHANNEL_ID,Timers.ALARM));
    }
    private boolean ready(){
        if(!Timers.allowed(this)||!Timers.alerts(this)){permissions();return false;}return true;
    }
    private void permissions(){
        if(!Timers.allowed(this)){
            if(Build.VERSION.SDK_INT>=31)startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));
        }else if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            if(shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)||!Timers.prefs(this).getBoolean("asked",false)){
                Timers.prefs(this).edit().putBoolean("asked",true).apply();
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},11);
            }else startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));
        }else soundSettings();
    }
    private void start(){
        long ms;
        try{ms=duration();}catch(IllegalArgumentException e){Toast.makeText(this,"Minutes and seconds must be 0–59.",Toast.LENGTH_LONG).show();return;}
        if(ms<=0){Toast.makeText(this,"Set a duration first.",Toast.LENGTH_SHORT).show();return;}
        if(!ready())return;
        ArrayList<Timers.Entry> a=Timers.load(this);
        if(a.size()>=40){Toast.makeText(this,"Remove an old timer first.",Toast.LENGTH_LONG).show();return;}
        Timers.Entry t=new Timers.Entry();t.id=Timers.prefs(this).getInt("nextId",100);
        Timers.prefs(this).edit().putInt("nextId",t.id+1).remove("lastHour").remove("lastMin").remove("lastSec").apply();
        t.total=ms;t.label=label.getText().toString().trim();if(t.label.isEmpty())t.label=TimerMath.display(ms)+" timer";
        Timers.begin(this,t,ms);a.add(0,t);Timers.save(this,a);
        try{Timers.schedule(this,t);}catch(SecurityException e){a.remove(t);Timers.save(this,a);permissions();return;}
        resetInputs();selectedId=t.id;adding=false;refresh(true);
    }
    private void act(int id,String action){
        ArrayList<Timers.Entry> a=Timers.load(this);
        Timers.Entry t=Timers.get(a,id);if(t==null)return;
        if("remove".equals(action)){Timers.cancel(this,t);a.remove(t);}
        else if("pause".equals(action)&&"running".equals(t.state)){
            long left=t.left(this);if(left==0){Timers.finish(this,a,t);refresh(true);return;}
            Timers.cancel(this,t);t.state="paused";t.remaining=left;t.generation++;
        }else if("resume".equals(action)||"restart".equals(action)){
            if(!ready())return;
            Timers.cancel(this,t);
            long ms="resume".equals(action)?t.remaining:t.total;Timers.begin(this,t,ms);
            Timers.save(this,a);Timers.schedule(this,t);refresh(true);return;
        }
        Timers.save(this,a);refresh(true);
    }
    private void refresh(boolean force){
        if(list==null)return;
        boolean ok=Timers.allowed(this)&&Timers.alerts(this);
        warning.setText(!Timers.allowed(this)?"Tap to enable exact timer alarms":"Tap to enable timer notifications");
        warning.setVisibility(ok?View.GONE:View.VISIBLE);
        ArrayList<Timers.Entry> a=Timers.load(this);
        // Reconcile a due timer if its delivery was delayed while the app was visible.
        for(Timers.Entry t:a)if("running".equals(t.state)&&t.left(this)==0)Timers.finish(this,a,t);
        Timers.Entry selected=Timers.get(a,selectedId);
        if(selected==null&&!a.isEmpty()){selected=a.get(0);selectedId=selected.id;}
        boolean compose=adding||selected==null;
        composer.setVisibility(compose?View.VISIBLE:View.GONE);hero.setVisibility(compose?View.GONE:View.VISIBLE);
        StringBuilder s=new StringBuilder();s.append(compose).append(':').append(selectedId).append(';');
        for(Timers.Entry t:a)s.append(t.id).append(':').append(t.state).append(';');
        if(force||!s.toString().equals(structure)){
            structure=s.toString();list.removeAllViews();hero.removeAllViews();timeViews.clear();dials.clear();
            if(!compose)heroCard(selected);
            listTitle.setText("Your timers"+(a.isEmpty()?"":"  ·  "+a.size()));
            for(Timers.Entry t:a)if(compose||t.id!=selectedId)card(t);
            if(compose&&a.isEmpty()){listTitle.setVisibility(View.GONE);}else listTitle.setVisibility(compose||a.size()>1?View.VISIBLE:View.GONE);
        }
        for(Timers.Entry t:a){TextView tv=timeViews.get(t.id);if(tv!=null)tv.setText(TimerMath.display(t.left(this)));
            Dial d=dials.get(t.id);if(d!=null)d.setValue(t.left(this),dialScale(t.total));}
    }
    private void heroCard(Timers.Entry t){
        TextView name=text(t.label,18,INK,true);name.setGravity(Gravity.CENTER);hero.addView(name);
        spacer(hero,10);
        Dial d=new Dial();d.large=true;LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);hp.gravity=Gravity.CENTER;hero.addView(d,hp);dials.put(t.id,d);
        TextView tv=text(TimerMath.display(t.left(this)),52,INK,false);tv.setTypeface(Typeface.MONOSPACE);tv.setGravity(Gravity.CENTER);hero.addView(tv);timeViews.put(t.id,tv);
        TextView state=text("done".equals(t.state)?"Time’s up":"paused".equals(t.state)?"Paused":"Running",14,MUTED,false);state.setGravity(Gravity.CENTER);hero.addView(state);
        spacer(hero,18);
        LinearLayout controls=row();String action="running".equals(t.state)?"pause":"paused".equals(t.state)?"resume":"restart";
        weight(controls,button(action.substring(0,1).toUpperCase(Locale.ROOT)+action.substring(1),true,()->act(t.id,action)),8);
        weight(controls,button("done".equals(t.state)?"Dismiss":"Remove",false,()->act(t.id,"remove")),0);hero.addView(controls);
        spacer(hero,10);hero.addView(button("+ Add timer",false,()->{resetInputs();adding=true;refresh(true);}),new LinearLayout.LayoutParams(-1,dp(46)));
    }
    private void card(Timers.Entry t){
        LinearLayout c=column();c.setPadding(dp(14),dp(14),dp(14),dp(14));c.setBackground(box(Color.WHITE,LINE,14));
        LinearLayout r=row();Dial d=new Dial();r.addView(d,new LinearLayout.LayoutParams(dp(70),dp(70)));
        dials.put(t.id,d);LinearLayout words=column();LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(12);r.addView(words,lp);
        r.setOnClickListener(v->{selectedId=t.id;adding=false;hideKeyboard();refresh(true);});
        words.addView(text(t.label,16,INK,true));TextView tv=text(TimerMath.display(t.left(this)),32,INK,false);
        tv.setTypeface(Typeface.MONOSPACE);words.addView(tv);timeViews.put(t.id,tv);
        words.addView(text("done".equals(t.state)?"Time’s up":"paused".equals(t.state)?"Paused":"Running",12,MUTED,false));c.addView(r);
        spacer(c,9);LinearLayout buttons=row();String action="running".equals(t.state)?"pause":"paused".equals(t.state)?"resume":"restart";
        weight(buttons,button(action.substring(0,1).toUpperCase(Locale.ROOT)+action.substring(1),false,()->act(t.id,action)),6);
        weight(buttons,button("done".equals(t.state)?"Dismiss":"Remove",false,()->act(t.id,"remove")),0);c.addView(buttons);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(10);list.addView(c,p);
    }
    @Override protected void onResume(){super.onResume();visible=true;handler.removeCallbacks(ticker);ticker.run();}
    @Override protected void onPause(){visible=false;handler.removeCallbacks(ticker);super.onPause();}
    private final class Dial extends View{
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);long elapsed=0,scale=3600000;boolean large=false;
        Dial(){super(MainActivity.this);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void setValue(long v,long max){elapsed=v;scale=max;invalidate();}
        @Override protected void onMeasure(int w,int h){
            if(!large){super.onMeasure(w,h);return;}
            int size=Math.min(MeasureSpec.getSize(w),dp(344));setMeasuredDimension(size,size);
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float x=getWidth()/2f,y=getHeight()/2f,r=Math.min(x,y)-dp(3);
            if(r<=0)return;
            float fraction=Math.max(0f,Math.min(1f,(float)elapsed/scale));
            // Narrow peripheral band, like a mechanical timer. The centre is unfilled.
            final float ringWidth=r*(large?0.135f:0.16f), outer=r-dp(1.5f);
            float arcR=outer-ringWidth/2;
            p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.BUTT);
            p.setStrokeWidth(ringWidth);p.setColor(0xffbdbdbd);
            if(fraction>0)c.drawArc(new RectF(x-arcR,y-arcR,x+arcR,y+arcR),-90,360*fraction,false,p);
            for(int i=0;i<60;i++){
                double a=i*Math.PI/30-Math.PI/2;
                boolean major=i%5==0;
                boolean onBand=fraction>0&&(float)i/60<=fraction;
                float inner=outer-r*(large?(major?.09f:.045f):(major?.13f:.075f));
                p.setStyle(Paint.Style.STROKE);
                p.setColor(major?INK:(onBand?0xff888888:0xffb8b8b8));
                p.setStrokeWidth(dp(large?(major?1.5f:0.9f):(major?1.0f:0.65f)));
                c.drawLine(x+(float)Math.cos(a)*inner,y+(float)Math.sin(a)*inner,x+(float)Math.cos(a)*outer,y+(float)Math.sin(a)*outer,p);
                if(large&&major){
                    p.setStyle(Paint.Style.FILL);p.setTextSize(dp(13));
                    p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextAlign(Paint.Align.CENTER);p.setColor(INK);
                    float rr=outer-ringWidth-dp(13);
                    String n=Long.toString(i*scale/3600000L);
                    c.drawText(n,x+(float)Math.cos(a)*rr,y+(float)Math.sin(a)*rr-(p.ascent()+p.descent())/2,p);
                    p.setStyle(Paint.Style.STROKE);
                }
            }
            double a=fraction*Math.PI*2-Math.PI/2;
            float ax=(float)Math.cos(a),ay=(float)Math.sin(a);
            p.setStyle(Paint.Style.STROKE);p.setColor(RED);p.setStrokeWidth(dp(large?2.1f:1.6f));p.setStrokeCap(Paint.Cap.ROUND);
            // Needle reaches the outside edge and has a short counterweight.
            c.drawLine(x-ax*r*.06f,y-ay*r*.06f,x+ax*outer,y+ay*outer,p);
            p.setStyle(Paint.Style.FILL);p.setColor(BG);c.drawCircle(x,y,dp(large?4:2.4f),p);
            p.setStyle(Paint.Style.STROKE);p.setColor(RED);p.setStrokeWidth(dp(large?2:1.2f));
            c.drawCircle(x,y,dp(large?4:2.4f),p);
            p.setStrokeCap(Paint.Cap.BUTT);
        }
    }
}
