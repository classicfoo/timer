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
    private TextView warning, listTitle, endTime;
    private View listRule;
    private Button startButton, backButton;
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
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setStateListAnimator(null);b.setElevation(0);
        b.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(main?0x33ffffff:0x18000000),box(main?INK:BG,main?0:LINE,28),null));
        b.setMinHeight(dp(54));b.setMinimumHeight(dp(54));b.setPadding(dp(14),0,dp(14),0);
        b.setOnClickListener(v->action.run());return b;
    }
    private void weight(LinearLayout r,View v,int right){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1);
        p.rightMargin=dp(right);r.addView(v,p);
    }
    private View rule(){View v=new View(this);v.setBackgroundColor(LINE);return v;}
    private void colon(LinearLayout r){
        TextView t=text(":",30,0xffaaaaaa,false);
        t.setGravity(Gravity.CENTER);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(12),dp(57));p.gravity=Gravity.TOP;r.addView(t,p);
    }
    private Button circleButton(String glyph,String description,Runnable action){
        Button b=button(glyph,false,action);b.setMinHeight(0);b.setMinimumHeight(0);b.setMinWidth(0);b.setMinimumWidth(0);
        b.setTextSize(21);b.setPadding(0,0,0,0);b.setContentDescription(description);return b;
    }
    private ImageButton soundButton(){
        ImageButton b=new ImageButton(this);b.setContentDescription("Alarm sound");b.setScaleType(ImageView.ScaleType.CENTER);
        b.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x18000000),box(BG,LINE,28),null));
        b.setImageDrawable(new android.graphics.drawable.Drawable(){
            private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public int getIntrinsicWidth(){return dp(22);}
            @Override public int getIntrinsicHeight(){return dp(22);}
            @Override public void draw(Canvas c){
                c.save();c.translate(getBounds().left,getBounds().top);c.scale(getBounds().width()/24f,getBounds().height()/24f);
                p.setColor(INK);p.setStrokeWidth(1.7f);p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
                Path speaker=new Path();speaker.moveTo(3,9);speaker.lineTo(7,9);speaker.lineTo(12,5);speaker.lineTo(12,19);speaker.lineTo(7,15);speaker.lineTo(3,15);speaker.close();c.drawPath(speaker,p);
                c.drawArc(9,6,21,18,-45,90,false,p);c.drawArc(6,2,26,22,-45,90,false,p);c.restore();
            }
            @Override public void setAlpha(int a){p.setAlpha(a);}
            @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
            @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        });
        b.setOnClickListener(v->soundSettings());return b;
    }
    private EditText field(String value,String desc){
        EditText e=new EditText(this);e.setSingleLine(true);e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2)});
        e.setGravity(Gravity.CENTER);e.setTextSize(36);e.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));e.setFontFeatureSettings("tnum");
        e.setTextColor(INK);e.setBackgroundColor(Color.TRANSPARENT);e.setPadding(0,dp(4),0,dp(4));
        e.setContentDescription(desc);e.setSelectAllOnFocus(true);e.setText(value);
        e.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){updateSetup();}
            public void afterTextChanged(android.text.Editable ed){}
        });
        return e;
    }
    private LinearLayout timeField(EditText e,String title){
        LinearLayout c=column();c.addView(e,new LinearLayout.LayoutParams(-1,dp(57)));c.addView(rule(),new LinearLayout.LayoutParams(-1,dp(1)));
        spacer(c,4);TextView t=text(title,13,MUTED,false);t.setGravity(Gravity.CENTER);c.addView(t);return c;
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);Timers.channels(this);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        LinearLayout root=column();root.setPadding(dp(22),dp(20),dp(22),dp(24));root.setFocusableInTouchMode(true);
        scroll.addView(root,new ScrollView.LayoutParams(-1,-2));
        if(Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(safe.left,safe.top,safe.right,safe.bottom);return insets;
        });
        setContentView(scroll);root.requestFocus();
        LinearLayout header=row();
        TextView title=text("Timer",31,INK,true);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(soundButton(),new LinearLayout.LayoutParams(dp(46),dp(46)));root.addView(header);spacer(root,20);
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
        weight(input,timeField(hours,"Hours"),0);colon(input);weight(input,timeField(minutes,"Minutes"),0);colon(input);weight(input,timeField(seconds,"Seconds"),0);composer.addView(input);
        spacer(composer,14);
        label=new EditText(this);label.setSingleLine(true);label.setHint("Timer name (optional)");label.setTextColor(INK);label.setHintTextColor(MUTED);
        label.setTextSize(16);label.setPadding(0,0,0,0);label.setBackgroundColor(Color.TRANSPARENT);
        label.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});
        composer.addView(label,new LinearLayout.LayoutParams(-1,dp(48)));composer.addView(rule(),new LinearLayout.LayoutParams(-1,dp(1)));spacer(composer,20);
        startButton=button("Start timer",true,this::start);composer.addView(startButton,new LinearLayout.LayoutParams(-1,dp(54)));
        spacer(composer,12);backButton=button("Back to timers",false,()->{adding=false;hideKeyboard();refresh(true);});
        composer.addView(backButton,new LinearLayout.LayoutParams(-1,dp(54)));
        if(b!=null){selectedId=b.getInt("selected",-1);adding=b.getBoolean("adding",false);}
        spacer(root,23);listRule=rule();root.addView(listRule,new LinearLayout.LayoutParams(-1,dp(1)));spacer(root,14);
        listTitle=text("Other timers",17,INK,true);root.addView(listTitle);list=column();root.addView(list);
        updateSetup();refresh(true);
    }
    private int number(EditText e){try{return Integer.parseInt(e.getText().toString());}catch(Exception x){return 0;}}
    private long duration(){return TimerMath.duration(number(hours),number(minutes),number(seconds));}
    private void updateSetup(){if(setup==null||hours==null||minutes==null||seconds==null)return;
        try{long ms=duration();setup.setValue(ms,dialScale(ms));if(startButton!=null){startButton.setEnabled(ms>0);startButton.setAlpha(ms>0?1f:.32f);}}
        catch(IllegalArgumentException e){setup.setValue(0,3600000);if(startButton!=null){startButton.setEnabled(true);startButton.setAlpha(1f);}}}
    private void resetInputs(){hours.setText("00");minutes.setText("00");seconds.setText("00");label.setText("");hideKeyboard();}
    private long dialScale(long ms){
        if(ms<=0)return 3600000L;
        for(long minutes:new long[]{1,5,15,30,60})if(ms<=minutes*60000L)return minutes*60000L;
        return ((ms+3599999L)/3600000L)*3600000L;
    }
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
        backButton.setVisibility(compose&&!a.isEmpty()?View.VISIBLE:View.GONE);
        StringBuilder s=new StringBuilder();s.append(compose).append(':').append(selectedId).append(';');
        for(Timers.Entry t:a)s.append(t.id).append(':').append(t.state).append(';');
        if(force||!s.toString().equals(structure)){
            structure=s.toString();list.removeAllViews();hero.removeAllViews();timeViews.clear();dials.clear();endTime=null;
            if(!compose)heroCard(selected);
            int count=a.size()-(compose?0:1);
            listTitle.setText("Other timers  ·  "+count);
            for(Timers.Entry t:a)if(compose||t.id!=selectedId)card(t);
            listTitle.setVisibility(count>0?View.VISIBLE:View.GONE);listRule.setVisibility(count>0?View.VISIBLE:View.GONE);
        }
        if(endTime!=null&&selected!=null&&"running".equals(selected.state)){
            String at="Ends at "+android.text.format.DateFormat.getTimeFormat(this).format(new Date(System.currentTimeMillis()+selected.left(this)));
            if(!at.contentEquals(endTime.getText()))endTime.setText(at);
        }
        for(Timers.Entry t:a){TextView tv=timeViews.get(t.id);if(tv!=null)tv.setText(TimerMath.display(t.left(this)));
            Dial d=dials.get(t.id);if(d!=null)d.setValue(t.left(this),dialScale(t.total));}
    }
    private void heroCard(Timers.Entry t){
        TextView name=text(t.label,18,INK,true);name.setGravity(Gravity.CENTER);hero.addView(name);
        spacer(hero,10);
        Dial d=new Dial();d.large=true;LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);hp.gravity=Gravity.CENTER;hero.addView(d,hp);dials.put(t.id,d);
        TextView tv=text(TimerMath.display(t.left(this)),52,INK,false);tv.setFontFeatureSettings("tnum");tv.setGravity(Gravity.CENTER);tv.setIncludeFontPadding(false);hero.addView(tv);timeViews.put(t.id,tv);
        TextView state=text("done".equals(t.state)?"Time’s up":"paused".equals(t.state)?"Paused":"Running",14,MUTED,false);state.setGravity(Gravity.CENTER);hero.addView(state);
        if("running".equals(t.state)){endTime=text("",14,MUTED,false);endTime.setGravity(Gravity.CENTER);spacer(hero,8);hero.addView(endTime);}
        spacer(hero,20);
        LinearLayout controls=row();String action="running".equals(t.state)?"pause":"paused".equals(t.state)?"resume":"restart";
        weight(controls,button(action.substring(0,1).toUpperCase(Locale.ROOT)+action.substring(1),true,()->act(t.id,action)),8);
        weight(controls,button("done".equals(t.state)?"Dismiss":"Cancel",false,()->act(t.id,"remove")),0);hero.addView(controls);
        spacer(hero,12);hero.addView(button("+ New timer",false,()->{resetInputs();adding=true;refresh(true);}),new LinearLayout.LayoutParams(-1,dp(54)));
    }
    private void card(Timers.Entry t){
        LinearLayout r=row();r.setPadding(0,dp(12),0,dp(12));
        Dial d=new Dial();r.addView(d,new LinearLayout.LayoutParams(dp(55),dp(55)));dials.put(t.id,d);
        LinearLayout words=column();LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(12);lp.rightMargin=dp(12);r.addView(words,lp);
        View.OnClickListener open=v->{selectedId=t.id;adding=false;hideKeyboard();refresh(true);};
        words.setOnClickListener(open);words.setFocusable(true);d.setOnClickListener(open);
        TextView title=text(t.label,15,INK,true);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);words.addView(title);
        TextView tv=text(TimerMath.display(t.left(this)),26,INK,false);tv.setFontFeatureSettings("tnum");tv.setIncludeFontPadding(false);words.addView(tv);timeViews.put(t.id,tv);
        words.addView(text("done".equals(t.state)?"Time’s up":"paused".equals(t.state)?"Paused":"Running",12,MUTED,false));
        String action="running".equals(t.state)?"pause":"paused".equals(t.state)?"resume":"restart";
        String glyph="pause".equals(action)?"Ⅱ":"resume".equals(action)?"▷":"↻";
        r.addView(circleButton(glyph,action+" "+t.label,()->act(t.id,action)),new LinearLayout.LayoutParams(dp(46),dp(46)));
        list.addView(r,new LinearLayout.LayoutParams(-1,-2));list.addView(rule(),new LinearLayout.LayoutParams(-1,dp(1)));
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
            int ticks=large?180:60;
            for(int i=0;i<ticks;i++){
                double a=i*2*Math.PI/ticks-Math.PI/2;
                boolean onBand=fraction>0&&(float)i/ticks<=fraction;
                float inner=outer-r*(large?0.068f:0.11f);
                p.setColor(onBand?0xff999999:0xffd0d0d0);
                p.setStrokeWidth(dp(large?1.05f:0.7f));
                c.drawLine(x+(float)Math.cos(a)*inner,y+(float)Math.sin(a)*inner,x+(float)Math.cos(a)*outer,y+(float)Math.sin(a)*outer,p);
            }
            double a=fraction*Math.PI*2-Math.PI/2;
            float ax=(float)Math.cos(a),ay=(float)Math.sin(a);
            p.setColor(RED);p.setStrokeWidth(dp(large?2.1f:1.6f));p.setStrokeCap(Paint.Cap.ROUND);
            // Needle reaches the outside edge and has a short counterweight.
            c.drawLine(x-ax*r*.06f,y-ay*r*.06f,x+ax*outer,y+ay*outer,p);
            p.setStyle(Paint.Style.FILL);p.setColor(BG);c.drawCircle(x,y,dp(large?4:2.4f),p);
            p.setStyle(Paint.Style.STROKE);p.setColor(RED);p.setStrokeWidth(dp(large?2:1.2f));
            c.drawCircle(x,y,dp(large?4:2.4f),p);
            p.setStrokeCap(Paint.Cap.BUTT);
        }
    }
}
