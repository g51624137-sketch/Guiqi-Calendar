package com.guiqi.calendar;

import android.app.*;
import android.app.job.JobScheduler;
import android.appwidget.*;
import android.content.*;
import android.os.Bundle;
import android.util.Log;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class Updates extends BroadcastReceiver {
    private static final AtomicBoolean queued=new AtomicBoolean();
    static final ExecutorService IO=Executors.newSingleThreadExecutor();
    @Override public void onReceive(Context c,Intent i) {
        boolean manual="manual".equals(i.getAction());
        if(manual) Toast.makeText(c,"正在读取本机日历",Toast.LENGTH_SHORT).show();
        submit(c,goAsync(),false);
    }
    static void submit(Context c,PendingResult r,boolean reset){
        // Group identical broadcasts from the three providers. Keep the first receiver alive.
        if(!reset && !queued.compareAndSet(false,true)){r.finish();return;}
        work(c,reset,r::finish);
    }
    static void work(Context context,boolean reset,Runnable done) {
        Context c=context.getApplicationContext();
        IO.execute(()->{
            if(!reset)queued.set(false);
            try { refresh(c,reset); }
            catch(RuntimeException ex) { Log.w("Guiqi","Refresh failed: "+ex.getClass().getSimpleName()); }
            finally {done.run();}
        });
    }
    static void request(Context c){work(c,false,()->{});}
    static List<Integer> ids(Context c) {
        List<Integer> ids=new ArrayList<>();
        for(Class<?> type:WidgetProvider.TYPES)
            for(int id:AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c,type))) ids.add(id);
        return ids;
    }
    static void refresh(Context c,boolean reset) {
        AppWidgetManager mgr=AppWidgetManager.getInstance(c);
        List<Prefs> prefs=new ArrayList<>();
        for(int id:ids(c)) {
            if(!Prefs.file(c,id).getBoolean("ready",false)) Prefs.copy(c,0,id);
            prefs.add(new Prefs(c,id));
        }
        AlarmManager alarms=c.getSystemService(AlarmManager.class);
        PendingIntent alarm=PendingIntent.getBroadcast(c,0,new Intent(c,Updates.class).setAction("boundary"),PendingIntent.FLAG_IMMUTABLE);
        if(prefs.isEmpty()) {
            alarms.cancel(alarm);
            c.getSystemService(JobScheduler.class).cancel(ChangeJob.ID);
            return;
        }
        try {ChangeJob.watch(c,reset);} catch(RuntimeException ex){Log.w("Guiqi","Calendar trigger unavailable");}
        long t=System.currentTimeMillis();
        long from=Agenda.start(Agenda.day(t)), end=Agenda.start(Agenda.day(t).plusDays(2));
        CalendarSource.Result result=CalendarSource.read(c,from,end,prefs);
        long boundary=end;
        for(Prefs p:prefs) {
            Agenda a=new Agenda(result.events,t,result.selected(p));
            boundary=Math.min(boundary,a.boundary);
            Agenda.Event pin=CalendarSource.pinned(c,p,result,t);
            if(pin!=null) boundary=Math.min(boundary,pin.from);
            Bundle b=mgr.getAppWidgetOptions(p.id);
            int kind=WidgetProvider.type(c,p.id);
            int w=b.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
            int h=b.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
            if(w<=0) w=kind==1?145:310;
            if(h<=0) h=kind==2?315:145;
            RemoteViews view=new WidgetViews(c,p).render(result,a,pin,t,w,h);
            mgr.updateAppWidget(p.id,view);
            p.p.edit().putLong("refresh",t).putString("problem",result.status(p)).putInt("w",w).putInt("h",h).apply();
        }
        if(result.error.isEmpty()) {
            // Non-wakeup, inexact alarm. Only request intermediate redraws while an event is near.
            if(result.events.stream().anyMatch(e->!e.all && e.from<t+3600000 && e.to>t))
                boundary=Math.min(boundary,t+15*60000);
            alarms.set(AlarmManager.RTC,Math.max(t+1000,boundary),alarm);
        } else alarms.cancel(alarm);
        Log.i("Guiqi","Widget update submitted at "+System.currentTimeMillis());
    }
}
