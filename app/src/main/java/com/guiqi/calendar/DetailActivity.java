package com.guiqi.calendar;

import android.app.Activity;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.Collections;

/** Requery the instance so the description stays out of intents. */
public final class DetailActivity extends Activity {
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int inset=Math.round(24*getResources().getDisplayMetrics().density);
        layout.setPadding(inset,inset,inset,inset);
        TextView heading=new TextView(this),body=new TextView(this);
        heading.setText("正在读取日程");heading.setTextSize(21);body.setTextSize(16);
        Button close=new Button(this);close.setText("关闭");close.setOnClickListener(v->finish());
        layout.addView(heading);layout.addView(body);layout.addView(close);
        ScrollView scroller=new ScrollView(this);scroller.addView(layout);
        setContentView(scroller);
        long at=getIntent().getLongExtra("start",0),id=getIntent().getLongExtra("id",-1);
        int widget=getIntent().getIntExtra("edit",0);
        Prefs p=new Prefs(this,widget);
        Updates.IO.execute(()->{
            CalendarSource.Result r=CalendarSource.read(this,at,at+60000,Collections.singleton(p));
            runOnUiThread(()->{
                if(isDestroyed())return;
                heading.setText("日程已变更或不可见");
                if(!CalendarSource.allowed(this) || new Prefs(this,widget).privacy)return;
                for(Agenda.Event e:r.events) if(e.id==id && e.from==at){
                    heading.setText(e.title);
                    String description="\n"+Agenda.date(at)+"   "+e.range()+"\n"+(e.place.isEmpty()?"":e.place+"\n")
                            +(e.note.isEmpty()?"":"\n"+e.note+"\n")+"\n";
                    body.setText(description);break;
                }
            });
        });
    }
}
