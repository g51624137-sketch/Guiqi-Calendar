package com.guiqi.calendar;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.widget.Toast;

public final class OpenActivity extends Activity {
    static Intent route(Context c,String action,int widget,Agenda.Event event) {
        Intent i=new Intent(c,OpenActivity.class).setAction(action);
        i.setData(Uri.parse("guiqi://open/"+widget+"/"+action+"/"+(event==null?"today":event.key())));
        if(event!=null) i.putExtras(payload(event));
        return i;
    }
    static Intent payload(Agenda.Event e) {
        return new Intent().putExtra("id",e.id).putExtra("start",e.from).putExtra("end",e.to)
                .putExtra("all",e.all);
    }
    private boolean launch(Intent i) {
        try {startActivity(i);return true;}
        catch(ActivityNotFoundException | SecurityException e){return false;}
    }
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Intent in=getIntent();
        boolean ok=false;
        int widget=Integer.parseInt(in.getData().getPathSegments().get(0));
        if(in.hasExtra("id") && (!CalendarSource.allowed(this) || new Prefs(this,widget).privacy)){
            Updates.request(this);
            launch(new Intent(this,MainActivity.class).putExtra("edit",widget));
            finish();return;
        }
        if ("map".equals(in.getAction()) || in.hasExtra("place")) {
            String place=in.getStringExtra("place");
            if(place!=null && !place.isEmpty())
                ok=launch(new Intent(Intent.ACTION_VIEW,Uri.parse("geo:0,0?q="+Uri.encode(place))));
            if(!ok) Toast.makeText(this,"未找到可用地图，尝试打开日程",Toast.LENGTH_SHORT).show();
        }
        if(!ok){
            long id=in.getLongExtra("id",-1);
            long offset=in.getBooleanExtra("all",false)?28800000:0;
            long start=in.getLongExtra("start",System.currentTimeMillis())+offset;
            Uri uri=id>=0?ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI,id):
                    ContentUris.withAppendedId(CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build(),start);
            Intent view=new Intent(Intent.ACTION_VIEW,uri);
            if(id>=0) view.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,start)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME,in.getLongExtra("end",start)+offset);
            ok=launch(new Intent(view).setPackage("com.google.android.calendar"));
            if(!ok && id>=0) {
                ok=launch(new Intent(this,DetailActivity.class).putExtra("edit",widget)
                        .putExtra("id",id).putExtra("start",start-offset));
            }
            if(!ok) ok=launch(view);
        }
        if(!ok) {
            Toast.makeText(this,"未找到可用日历应用",Toast.LENGTH_SHORT).show();
            launch(new Intent(this,MainActivity.class));
        }
        finish();
    }
}
