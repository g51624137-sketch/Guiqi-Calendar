package com.guiqi.calendar;

import android.Manifest;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;

public final class MainActivity extends Activity {
    private int widget, size, request;
    private boolean configure, resumed, listening;
    private final String[] formats={"4 × 2","2 × 2","4 × 4"};
    private final String[] themes={"跟随系统","浅色","深色","OLED 纯黑"};
    private int bg, fg, muted, green, panel;
    private LinearLayout body;
    private FrameLayout preview;
    private TextView state;
    private long lastRead;
    private CalendarSource.Result data=new CalendarSource.Result();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable reload=()->load(false);
    private final ContentObserver observer=new ContentObserver(handler){
        @Override public void onChange(boolean self) {
            handler.removeCallbacks(reload);
            handler.postDelayed(reload,500);
        }
    };
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable surface(int color,int radius) {
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    @Override public void onCreate(Bundle b){
        boolean night=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        if(night) setTheme(android.R.style.Theme_Material_NoActionBar);
        super.onCreate(b);
        getWindow().getDecorView().getWindowInsetsController().setSystemBarsAppearance(night?0:WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
        if(!BuildConfig.DEBUG) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        bg=night?0xff121615:0xfff1f4f2; fg=night?0xfff0f6f3:0xff14231e;
        muted=night?0xffacbfb6:0xff526760;green=night?0xff8ddbc1:0xff16654e;
        panel=night?0xff202725:0xffffffff;
        Intent i=getIntent();
        configure=AppWidgetManager.ACTION_APPWIDGET_CONFIGURE.equals(i.getAction());
        widget=i.getIntExtra(configure?AppWidgetManager.EXTRA_APPWIDGET_ID:"edit",0);
        if(b!=null)widget=b.getInt("widget");
        if(widget!=0 && WidgetProvider.type(this,widget)<0){finish();return;}
        if(widget!=0 && !prefs().getBoolean("ready",false)) Prefs.copy(this,0,widget);
        size=b!=null?b.getInt("size"):Math.max(0,WidgetProvider.type(this,widget));
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(bg);
        scroll.setOnApplyWindowInsetsListener((v,in)->{
            Insets bars=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return in;
        });
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(20),dp(14),dp(20),dp(32));
        scroll.addView(body);setContentView(scroll);
        screen();
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("widget",widget);b.putInt("size",size);}
    @Override protected void onResume(){super.onResume();resumed=true; screen();observe();load(true);}
    void observe(){
        if(!listening && CalendarSource.allowed(this)){
            try {getContentResolver().registerContentObserver(CalendarContract.CONTENT_URI,true,observer);listening=true;}
            catch(SecurityException ignored){}
        }
    }
    @Override protected void onPause(){
        resumed=false;
        if(listening){getContentResolver().unregisterContentObserver(observer);listening=false;}
        handler.removeCallbacks(reload);super.onPause();
    }
    SharedPreferences prefs(){return Prefs.file(this,widget);}
    TextView label(String s,int sp,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return t;
    }
    void add(View v,int margin){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(margin);body.addView(v,lp);
    }
    TextView button(String s,boolean primary,Runnable action){
        TextView t=label(s,16,primary?bg:green,true);t.setBackground(surface(primary?green:panel,18));
        t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(14),dp(12),dp(14));t.setMinHeight(dp(50));
        t.setOnClickListener(v->action.run());return t;
    }
    void row(String name,String value,Runnable action){
        LinearLayout group=new LinearLayout(this);group.setGravity(Gravity.CENTER_VERTICAL);
        group.setBackground(surface(panel,16));group.setPadding(dp(16),dp(14),dp(14),dp(14));
        group.addView(label(name,16,fg,false),new LinearLayout.LayoutParams(0,-2,1));
        TextView text=label(value+"   ›",14,muted,false);text.setMaxWidth(dp(174));group.addView(text);
        group.setOnClickListener(v->action.run());add(group,5);
    }
    void heading(String s){add(label(s,13,green,true),22);}
    void screen(){
        body.removeAllViews();
        Prefs p=new Prefs(this,widget);
        add(label(widget==0?"归期":"卡片设置",29,fg,true),0);
        TextView sub=label(widget==0?"新卡片默认设置  ·  北京时间":"正在编辑桌面卡片  "+widget+"  ·  即时保存",13,muted,false);
        add(sub,3);
        LinearLayout tabs=new LinearLayout(this);
        for(int j=0;j<formats.length;j++){
            int index=j;
            TextView t=label(formats[j],14,size==j?bg:muted,true);t.setGravity(Gravity.CENTER);
            t.setBackground(surface(size==j?green:panel,20));t.setOnClickListener(v->{size=index;screen();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(42),1);
            if(j>0)lp.leftMargin=dp(7);tabs.addView(t,lp);
        }
        add(tabs,18);
        preview=new FrameLayout(this);preview.setBackground(surface(0xffa9bdb3,26));add(preview,14);
        state=label("正在读取本机日历…",13,muted,false);add(state,12);
        if(!CalendarSource.allowed(this)) {
            state.setText("第一步，允许只读日历。归期不会编辑或上传日程。");
            add(button("允许读取日历",true,this::permission),12);
        }
        if(widget==0) add(button("添加到桌面  ·  "+formats[size],CalendarSource.allowed(this),this::pin),10);
        else add(button("完成设置",true,()->{
            setResult(RESULT_OK,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,widget));finish();
        }),10);
        if(!configure && !Updates.ids(this).isEmpty())row("切换卡片",widget==0?"新卡片":"卡片 "+widget,this::chooseWidget);
        heading("日程");
        row("日历来源",p.sources.contains("*")?"自动 · Google":"已选 "+p.sources.size()+" 个",this::sources);
        row("重要日期",p.pin.isEmpty()?"选择日程":"更改倒计时",this::countdown);
        row("情景规则","关键词与顺序",this::rules);
        toggle("隐私显示","privacy",false);
        toggle("隐藏已结束日程","hide",true);
        heading("外观与布局");
        choose("主题","theme",themes,0);
        row("背景不透明度",prefs().getInt("opacity",96)+"%",()->slider("背景不透明度","opacity",10,100,96));
        row("强调色","自定义",this::accent);
        toggle("日历原色","original",true);
        row("文字大小",p.scale+"%",()->slider("文字大小","scale",85,125,100));
        choose("信息密度","density",new String[]{"紧凑","标准","宽松"},1);
        row("时间轴条数","最多 "+p.rows+" 条",()->slider("时间轴条数","rows",1,30,10));
        heading("连接与帮助");
        row("重新读取","本机日历",()->{load(true);toast("已请求刷新本机数据");});
        row("日历权限",CalendarSource.allowed(this)?"已允许":"未允许",this::appSettings);
        row("同步与诊断","查看状态",this::diagnose);
        row("关于归期",version(),()->message("归期  ·  Guiqi Calendar","版本 "+version()+"\n使用北京时间和 24 小时制。日程保留在本机，由系统同步。进度条只表示经过的计划时间。\n\n已有卡片通过右上角菜单独立调整。长按卡片可尝试缩放。"));
        preview.post(this::draw);
    }
    void load(boolean update){
        int seq=++request;
        Prefs p=new Prefs(this,widget);
        Updates.IO.execute(()->{
            LocalDate d=Agenda.day(System.currentTimeMillis());
            CalendarSource.Result r=CalendarSource.read(this,Agenda.start(d),Agenda.start(d.plusDays(2)),Collections.singleton(p));
            Agenda.Event important=CalendarSource.pinned(this,p,r,System.currentTimeMillis());
            runOnUiThread(()->{
                if(seq!=request||isDestroyed()||p.id!=widget)return;
                data=r;lastRead=System.currentTimeMillis();selectedPin=important;
                if(resumed)draw();
            });
        });
        if(update) Updates.request(this);
    }
    Agenda.Event selectedPin;
    void draw(){
        if(isDestroyed() || preview.getWidth()==0)return;
        Prefs p=new Prefs(this,widget);
        long now=System.currentTimeMillis();
        Agenda a=new Agenda(data.events,now,data.selected(p));
        int w=size==1?158:Math.max(160,Math.round((preview.getWidth()-dp(24))/getResources().getDisplayMetrics().density));
        int h=size==2?354:158;
        RemoteViews views=new WidgetViews(this,p).render(data,a,p.privacy?null:selectedPin,now,w,h);
        preview.removeAllViews();
        try {
            AppWidgetHostView content=new AppWidgetHostView(this);
            content.setPadding(0,0,0,0);
            content.updateAppWidget(views);
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(size==1?dp(w):-1,dp(h),Gravity.CENTER);
            lp.setMargins(dp(12),dp(12),dp(12),dp(12));preview.addView(content,lp);
        }catch(RuntimeException ex){
            android.util.Log.e("Guiqi","Preview failed "+ex.getClass().getSimpleName());
            preview.addView(label("预览暂不可用",16,fg,true));
        }
        if(CalendarSource.allowed(this)){
            String s=data.status(p);
            state.setText(!s.isEmpty()?s+"，请检查日历来源": "本机读取 "+(lastRead==0?"…":Agenda.clock(lastRead))+"  ·  今日剩余 "+a.remaining.size()+" 项"+(p.privacy?"  ·  隐私显示":""));
        }
    }
    void changed(){selectedPin=null;screen();load(true);}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void message(String name,String text){new AlertDialog.Builder(this).setTitle(name).setMessage(text).setPositiveButton("知道了",null).show();}
    String version(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "";}}
    void appSettings(){
        try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
        catch(ActivityNotFoundException e){toast("请在系统应用管理中打开归期");}
    }
    void permission(){requestPermissions(new String[]{Manifest.permission.READ_CALENDAR},7);}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(!CalendarSource.allowed(this)) {
            new AlertDialog.Builder(this).setMessage("需要日历只读权限才能显示日程，可在系统设置中允许。")
                .setPositiveButton("系统设置",(d,i)->appSettings()).setNegativeButton("稍后",null).show();
        }
        observe();changed();
    }
    void chooseWidget(){
        List<Integer> ids=Updates.ids(this);ids.add(0,0);
        String[] items=new String[ids.size()];items[0]="新卡片默认设置";
        for(int j=1;j<ids.size();j++)items[j]="卡片 "+ids.get(j)+"   ·   "+formats[Math.max(0,WidgetProvider.type(this,ids.get(j)))];
        new AlertDialog.Builder(this).setTitle("切换卡片").setItems(items,(d,k)->{
            widget=ids.get(k);size=Math.max(0,WidgetProvider.type(this,widget));changed();
        }).show();
    }
    void pin(){
        AppWidgetManager mgr=AppWidgetManager.getInstance(this);
        try {
            if(mgr.isRequestPinAppWidgetSupported()&&mgr.requestPinAppWidget(new ComponentName(this,WidgetProvider.TYPES[size]),null,null)) return;
        } catch(RuntimeException ignored){}
        message("从桌面添加","双指捏合桌面，进入「卡片」，在全部卡片底部找「插件」或「小组件」，选择归期。");
    }
    void sources(){
        if(!CalendarSource.allowed(this)){permission();return;}
        int n=data.sources.size();
        if(n==0){diagnose();return;}
        String[] labels=new String[n];boolean[] selected=new boolean[n];
        Set<String> current=data.selected(new Prefs(this,widget));
        for(int i=0;i<n;i++){
            CalendarSource.Source s=data.sources.get(i);labels[i]=s.label;selected[i]=current.contains(""+s.id);
        }
        List<CalendarSource.Source> snapshot=new ArrayList<>(data.sources);
        new AlertDialog.Builder(this).setTitle("显示哪些日历").setMultiChoiceItems(labels,selected,(d,j,v)->selected[j]=v)
            .setNeutralButton("自动选 Google",(d,i)->{prefs().edit().remove("sources").apply();changed();})
            .setPositiveButton("保存",(d,i)->{
                Set<String> ids=new HashSet<>();for(int j=0;j<n;j++)if(selected[j])ids.add(""+snapshot.get(j).id);
                prefs().edit().putStringSet("sources",ids).apply();changed();
            }).setNegativeButton("取消",null).show();
    }
    void countdown(){
        if(!CalendarSource.allowed(this)){permission();return;}
        LocalDate day=Agenda.day(System.currentTimeMillis());
        DatePickerDialog dlg=new DatePickerDialog(this,(v,y,m,d)->pickEvent(LocalDate.of(y,m+1,d)),
                day.getYear(),day.getMonthValue()-1,day.getDayOfMonth());
        dlg.setTitle("按日期选择未来日程");
        dlg.setButton(DialogInterface.BUTTON_NEUTRAL,"取消倒计时",(dialog,i)->{prefs().edit().remove("pin").apply();changed();});
        dlg.show();
    }
    void pickEvent(LocalDate day){
        Prefs p=new Prefs(this,widget);
        Updates.IO.execute(()->{
            CalendarSource.Result r=CalendarSource.read(this,Agenda.start(day),Agenda.start(day.plusDays(1)),Collections.singleton(p));
            List<Agenda.Event> choices=new ArrayList<>();
            for(Agenda.Event e:r.events) if(e.from>System.currentTimeMillis())choices.add(e);
            runOnUiThread(()->{
                if(!resumed || p.id!=widget || isDestroyed())return;
                if(choices.isEmpty()){toast(r.status(p).isEmpty()?"所选日期没有未来日程":r.status(p));return;}
                String[] titles=new String[choices.size()];
                for(int k=0;k<titles.length;k++) titles[k]=choices.get(k).range()+"   "+(p.privacy?"安排 "+(k+1):choices.get(k).title);
                new AlertDialog.Builder(this).setTitle("选择倒计时").setItems(titles,(d,i)->{
                    prefs().edit().putString("pin",choices.get(i).key()).apply();changed();
                }).show();
            });
        });
    }
    void toggle(String name,String key,boolean def){
        boolean yes=prefs().getBoolean(key,def);
        row(name,yes?"已开启":"已关闭",()->{prefs().edit().putBoolean(key,!yes).apply();changed();});
    }
    void choose(String title,String key,String[] names,int def){
        int index=prefs().getInt(key,def);
        row(title,names[index],()->new AlertDialog.Builder(this).setTitle(title)
                .setSingleChoiceItems(names,index,(d,i)->{d.dismiss();prefs().edit().putInt(key,i).apply();changed();}).show());
    }
    void slider(String title,String key,int min,int max,int def){
        SeekBar bar=new SeekBar(this);bar.setMin(min);bar.setMax(max);bar.setProgress(prefs().getInt(key,def));
        bar.setPadding(dp(24),dp(26),dp(24),dp(22));
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle(title+"  "+bar.getProgress()).setView(bar)
                .setPositiveButton("应用",(d,i)->{prefs().edit().putInt(key,bar.getProgress()).apply();changed();})
                .setNegativeButton("取消",null).create();
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int n,boolean user){dlg.setTitle(title+"  "+n);}
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });
        dlg.show();
    }
    void rules(){
        EditText edit=new EditText(this);edit.setText(new Prefs(this,widget).rules);edit.setMinLines(5);edit.setTextSize(15);
        new AlertDialog.Builder(this).setTitle("情景规则").setMessage("每行一类，先匹配上面的规则。用逗号分隔关键词。保留课程、学习、摄影、出行名称可使用对应布局。")
            .setView(edit).setPositiveButton("保存",(d,i)->{prefs().edit().putString("rules",edit.getText().toString()).apply();changed();})
            .setNeutralButton("恢复默认",(d,i)->{prefs().edit().remove("rules").apply();changed();}).setNegativeButton("取消",null).show();
    }
    void accent(){
        EditText edit=new EditText(this);edit.setSingleLine(true);
        edit.setText(String.format(Locale.ROOT,"#%06X",prefs().getInt("accent",green)&0xffffff));
        new AlertDialog.Builder(this).setTitle("强调色 · #RRGGBB").setView(edit).setMessage("自动调整明度以保证对比度。日历原色开启时优先使用来源色。")
            .setPositiveButton("保存",(d,i)->{
                String s=edit.getText().toString().trim();
                if(!s.matches("#[a-fA-F0-9]{6}")){toast("请使用六位十六进制颜色");return;}
                prefs().edit().putInt("accent",Color.parseColor(s)).apply();changed();
            }).setNeutralButton("恢复默认",(d,i)->{prefs().edit().remove("accent").apply();changed();}).setNegativeButton("取消",null).show();
    }
    void diagnose(){
        StringBuilder s=new StringBuilder("只读权限  ").append(CalendarSource.allowed(this)?"已授权":"未授权")
            .append("\n本机来源  ").append(data.sources.size()).append(" 个 · 开启同步的 Google 日历 ").append(data.googleCount()).append(" 个");
        if(!data.error.isEmpty())s.append("\n").append(data.error);
        for(int id:Updates.ids(this)){
            SharedPreferences p=Prefs.file(this,id);long time=p.getLong("refresh",0);
            s.append("\n卡片 ").append(id).append("  ").append(p.getInt("w",0)).append("×").append(p.getInt("h",0)).append(" dp  ")
                .append(time==0?"待刷新":Agenda.date(time)+" "+Agenda.clock(time)).append(" ").append(p.getString("problem",""));
        }
        s.append("\n\n时间为本机提交更新的时间。云端同步由手机日历管理，归期无法确认最后一次云端同步时间。")
            .append("\n\n缺少 Google 日程时，请检查系统账号同步、Google 日历的同步开关和归期的来源选择。省电模式可能延迟更新。");
        new AlertDialog.Builder(this).setTitle("同步与诊断").setMessage(s)
            .setPositiveButton("知道了",null).setNeutralButton("系统同步设置",(d,i)->{
                try{startActivity(new Intent(Settings.ACTION_SYNC_SETTINGS));}catch(ActivityNotFoundException ex){toast("请打开系统账号设置");}
            }).show();
    }
}
