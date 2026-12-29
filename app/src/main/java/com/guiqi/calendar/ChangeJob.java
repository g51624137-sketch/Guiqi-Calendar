package com.guiqi.calendar;

import android.app.job.*;
import android.content.*;
import android.provider.CalendarContract;


public final class ChangeJob extends JobService {
    static final int ID=701;
    static void watch(Context c,boolean reset) {
        JobScheduler js=c.getSystemService(JobScheduler.class);
        if(!CalendarSource.allowed(c)) {js.cancel(ID);return;}
        if(!reset && js.getPendingJob(ID)!=null) return;
        JobInfo.TriggerContentUri trigger=new JobInfo.TriggerContentUri(CalendarContract.CONTENT_URI,
                JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS);
        js.schedule(new JobInfo.Builder(ID,new ComponentName(c,ChangeJob.class))
                .addTriggerContentUri(trigger).setTriggerContentUpdateDelay(1500)
                .setTriggerContentMaxDelay(10000).build());
    }
    @Override public boolean onStartJob(JobParameters params) {
        Updates.work(this,true,()->jobFinished(params,false));
        return true;
    }
    @Override public boolean onStopJob(JobParameters params) {return true;}
}
