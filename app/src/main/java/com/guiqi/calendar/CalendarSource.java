package com.guiqi.calendar;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract.*;
import java.util.*;

final class CalendarSource {
    static class Source {
        final long id;
        final String label;
        final boolean google,visible,sync;
        Source(Cursor cur) {
            id=cur.getLong(0);
            google="com.google".equalsIgnoreCase(cur.getString(3));
            visible=cur.getInt(4)==1;
            sync=cur.getInt(5)==1;
            label=text(cur,1)+" · "+text(cur,2)+(google?" · Google":"")+(sync?"":" · 同步关闭");
        }
    }
    static class Result {
        final List<Source> sources=new ArrayList<>();
        final List<Agenda.Event> events=new ArrayList<>();
        String error="";
        int googleCount() { return (int)sources.stream().filter(s->s.google&&s.sync).count(); }
        Set<String> selected(Prefs p) {
            if(!p.sources.contains("*")) return p.sources;
            Set<String> out=new HashSet<>();
            for(Source s:sources) if(s.google && s.visible) out.add(""+s.id);
            return out;
        }
        String status(Prefs p) {
            if(!error.isEmpty()) return error;
            if(sources.isEmpty()) return "手机暂无日历来源";
            if(selected(p).isEmpty()) return "请选择日历来源";
            if(sources.stream().noneMatch(s->selected(p).contains(""+s.id))) return "请重新选择来源";
            return "";
        }
    }
    static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CALENDAR)==PackageManager.PERMISSION_GRANTED;
    }
    static String text(Cursor c,int i) {
        return c.isNull(i)?"":c.getString(i).replace('\n',' ').replace('\r',' ').trim();
    }
    static Result read(Context c, long begin,long end,Collection<Prefs> settings) {
        Result out=new Result();
        if(!allowed(c)) {out.error="请允许读取日历";return out;}
        ContentResolver cr=c.getContentResolver();
        try {
            String[] cal={Calendars._ID,Calendars.CALENDAR_DISPLAY_NAME,Calendars.ACCOUNT_NAME,
                    Calendars.ACCOUNT_TYPE,Calendars.VISIBLE,Calendars.SYNC_EVENTS};
            try(Cursor cur=cr.query(Calendars.CONTENT_URI,cal,null,null,null)) {
                if(cur==null) throw new IllegalStateException();
                while(cur.moveToNext()) out.sources.add(new Source(cur));
            }
            Set<String> ids=new HashSet<>();
            for(Prefs p:settings) ids.addAll(out.selected(p));
            if(ids.isEmpty()) return out;
            Uri.Builder u=Instances.CONTENT_URI.buildUpon();
            // UTC date labels for all-day events can be eight hours later than Beijing midnight.
            ContentUris.appendId(u,begin-86400000L); ContentUris.appendId(u,end+86400000L);
            String[] cols={Instances.EVENT_ID,Instances.CALENDAR_ID,Instances.BEGIN,Instances.END,
                    Instances.DISPLAY_COLOR,Instances.TITLE,Instances.EVENT_LOCATION,Instances.DESCRIPTION,
                    Instances.ALL_DAY,Instances.STATUS,Events.DELETED,Instances.SELF_ATTENDEE_STATUS};
            String where=Instances.CALENDAR_ID+" IN ("+String.join(",",Collections.nCopies(ids.size(),"?"))+")";
            try(Cursor cur=cr.query(u.build(),cols,where,ids.toArray(new String[0]),Instances.BEGIN+" ASC")) {
                if(cur==null) throw new IllegalStateException();
                while(cur.moveToNext()) {
                    if(cur.getInt(9)==Events.STATUS_CANCELED || cur.getInt(10)!=0 ||
                            cur.getInt(11)==Attendees.ATTENDEE_STATUS_DECLINED) continue;
                    boolean all=cur.getInt(8)!=0;
                    long a=Agenda.normalize(cur.getLong(2),all),b=Agenda.normalize(cur.getLong(3),all);
                    if(b==a) b=a+60000;
                    if(a>=end || b<=begin || b<=a) continue;
                    String note=text(cur,7);
                    out.events.add(new Agenda.Event(cur.getLong(0),cur.getLong(1),a,b,cur.getInt(4),
                            text(cur,5),text(cur,6),note.substring(0,Math.min(180,note.length())),all));
                }
            }
        } catch(RuntimeException ex) {
            out=new Result(); out.error=ex instanceof SecurityException?"请允许读取日历":"暂时无法读取系统日历";
        }
        return out;
    }
    static Agenda.Event pinned(Context c,Prefs p, Result data,long now) {
        if(p.pin.isEmpty() || p.privacy || !data.status(p).isEmpty()) return null;
        try {
            long at=Long.parseLong(p.pin.split(":")[2]);
            if(at<=now) return null;
            Result r=at<Agenda.start(Agenda.day(now).plusDays(2))?data:
                    read(c,at,at+60000,Collections.singleton(p));
            for(Agenda.Event e:r.events) if(r.selected(p).contains(""+e.cal) && e.key().equals(p.pin)) return e;
        } catch(IllegalArgumentException | IndexOutOfBoundsException ignored) { }
        return null;
    }
}

