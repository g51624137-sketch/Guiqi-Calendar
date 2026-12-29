package com.guiqi.calendar;

import android.app.PendingIntent;
import android.content.*;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import java.util.*;

final class WidgetViews {
    final Context c;
    final Prefs p;
    final RemoteViews v;
    float zoom;
    final int fixed=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
    WidgetViews(Context c,Prefs p) {
        this.c=c; this.p=p;
        v=new RemoteViews(c.getPackageName(),R.layout.widget);
        zoom=p.scale/100f;
    }
    static void visible(RemoteViews r,int id,boolean show) {r.setViewVisibility(id,show?View.VISIBLE:View.GONE);}
    void line(RemoteViews r,int id,String s,float size,int color) {
        r.setTextViewText(id,s);r.setTextColor(id,color);
        r.setTextViewTextSize(id,TypedValue.COMPLEX_UNIT_SP,size*zoom);
        visible(r,id,!s.isEmpty());
    }
    void text(int id,String s,float size,int color){line(v,id,s,size,color);}
    void click(int id,Intent i){v.setOnClickPendingIntent(id,PendingIntent.getActivity(c,p.id,i,fixed));}
    Intent config(){
        return new Intent(c,MainActivity.class).setData(Uri.parse("guiqi://settings/"+p.id)).putExtra("edit",p.id);
    }
    Intent event(Agenda.Event e){return p.privacy?config():OpenActivity.route(c,"event",p.id,e);}
    String name(Agenda.Event e){return p.privacy?"已有安排":e.title;}
    int color(Agenda.Event e){return !p.privacy && p.original && e.color!=0?e.color:p.accent;}
    RemoteViews render(CalendarSource.Result data,Agenda a,Agenda.Event pinned,long now,int width,int height) {
        int type=p.id==0?-1:WidgetProvider.type(c,p.id);
        boolean small=width<230;
        boolean large=!small && height>=225 && (type==2 || type<0 || height>=Math.max(300,width*1.12));
        boolean roomy=large && height>=400;
        boolean airy=height>=194 && !large;
        float font=c.getResources().getConfiguration().fontScale*zoom;
        boolean tight=height<140*font || p.density==0;
        float ratio=Math.min(1f,Math.max(.72f,height/(font*(small?122f:130f))));
        zoom*=ratio;
        font*=ratio;
        int hpad=small?10:16, vpad=tight?4:roomy?17:10;
        float dp=c.getResources().getDisplayMetrics().density;
        v.setViewPadding(R.id.surface,(int)(dp*hpad),(int)(dp*vpad),(int)(dp*hpad),(int)(dp*vpad));
        v.setColorStateList(R.id.surface,"setBackgroundTintList",ColorStateList.valueOf(p.background));
        for(int icon:new int[]{R.id.refresh,R.id.more}) v.setInt(icon,"setColorFilter",p.secondary);
        String status=data.status(p);
        Agenda.Event e=status.isEmpty()?a.main:null;
        String date=Agenda.date(now);
        if(small && width<180) date=date.substring(date.indexOf('月')+1);
        text(R.id.date,date,small?(width<153?12:13):14,p.ink);
        text(R.id.count,small || !status.isEmpty()?" ": " · 余 "+a.remaining.size()+" 项",12,p.secondary);
        visible(v,R.id.clock,large && width>=290 && font<=1.15f);
        v.setTextColor(R.id.clock,p.accent);
        visible(v,R.id.refresh,!small || width>=140 && font<=1.15f);
        click(R.id.date,OpenActivity.route(c,"date",p.id,null));
        click(R.id.more,config());click(R.id.surface,config());
        v.setOnClickPendingIntent(R.id.refresh,PendingIntent.getBroadcast(c,p.id,
                new Intent(c,Updates.class).setAction("manual"),fixed));
        String title=e!=null?name(e):status.isEmpty()?"自在时光":status;
        boolean active=e!=null && e.active(now);
        boolean isTomorrow=e!=null && e==a.tomorrow;
        String relative=e==null?"":e.relative(now);
        String place=e==null || p.privacy?"":e.shortPlace(Math.max(5,(int)((width-(small?20:112))/(13*font))));
        String info=e==null || p.privacy?"":e.detail(now,p.rules);
        String time=e==null?(status.isEmpty()?"今明两日暂无安排":"轻点设置"):(isTomorrow?"明日 ":"")+
                (small&&!e.all?Agenda.clock(e.from):e.range());
        int tint=e==null?p.accent:p.contrast(color(e));
        v.setInt(R.id.title,"setMaxLines",(airy || roomy)?2:1);
        text(R.id.title,title,small?(airy?19:16):tight?17:(airy||roomy)?24:21,p.ink);
        int gap=(airy||roomy)?(int)(dp*(p.density+1)*3):0;
        v.setViewPadding(R.id.headline,0,gap,0,gap/2);
        v.setViewPadding(R.id.next,0,gap,0,0);
        long until=e==null?0:(active?e.to:e.from)-now;
        boolean near=e!=null && !e.all && until>0 && until<=2*3600000L;
        boolean ticking=!small && near && width>=254;
        boolean compactTimer=small && near && width>=134 && font<=1.2f;
        long base=android.os.SystemClock.elapsedRealtime()+until;
        visible(v,R.id.smalltimer,compactTimer);
        v.setChronometerCountDown(R.id.smalltimer,true);
        v.setChronometer(R.id.smalltimer,base,active?"剩 %s":"%s 后",compactTimer);
        v.setTextColor(R.id.smalltimer,tint);
        v.setTextViewTextSize(R.id.smalltimer,TypedValue.COMPLEX_UNIT_SP,11*zoom);
        visible(v,R.id.timer,ticking);
        v.setChronometerCountDown(R.id.timer,true);
        v.setChronometer(R.id.timer,base,
                active?"剩 %s":"%s 后",ticking);
        v.setTextColor(R.id.timer,tint);
        v.setTextViewTextSize(R.id.timer,TypedValue.COMPLEX_UNIT_SP,(tight?11:13)*zoom);
        text(R.id.relative,small||ticking?"":relative,tight?11:13,tint);
        text(R.id.time,time,small?12:13,p.secondary);
        text(R.id.place,small?"":place,13,e!=null&&e.kind(p.rules).equals("课程")?tint:p.secondary);
        for(int target:new int[]{R.id.headline,R.id.time,R.id.place,R.id.extra,R.id.next,R.id.pin,R.id.tomorrow}) click(target,config());
        if (e!=null) {
            click(R.id.headline,event(e));click(R.id.time,event(e));
            Intent map=place.isEmpty()?event(e):OpenActivity.route(c,"map",p.id,e).putExtra("place",e.place);
            click(R.id.place,map);
            click(R.id.extra,small?map:event(e));
        } else click(R.id.headline,config());
        String extra=small?(relative+(place.isEmpty()?"":" · "+place)):info;
        if (compactTimer) extra=place;
        else if (small && airy && e!=null) {
            text(R.id.time,e.all?time:(isTomorrow?"明日 ":"")+e.range(),12,p.secondary);
            extra=relative+(place.isEmpty()?"":"\n"+place);
        }
        v.setInt(R.id.extra,"setMaxLines",(airy||roomy)?2:1);
        text(R.id.extra,(small || height>=148*font)?extra:"",12,small?tint:p.secondary);
        visible(v,R.id.progress,active&&!small&&!e.all);
        if(active) {
            v.setProgressBar(R.id.progress,100,e.percent(now),false);
            v.setColorStateList(R.id.progress,"setProgressTintList",ColorStateList.valueOf(tint));
        }
        Agenda.Event next=a.next;
        String after="";
        if(next!=null && !small && e!=null) {
            after=(next.from>=a.midnight?"明日  ":"接下来  ")+(next.all?"全天":Agenda.clock(next.from))+
                    (large?" · "+next.relative(now):"")+"   "+name(next);
            click(R.id.next,event(next));
        }
        String pin=pinned==null?"":name(pinned)+" · "+pinned.relative(now);
        boolean pinOwnRow=large || (!small && height>=180*font);
        if(!pinOwnRow && !pin.isEmpty()) {
            if(!small && height>=140*font) {
                text(R.id.extra,pin,12,p.accent);
                click(R.id.extra,event(pinned));
            } else {
                after=pin;
                click(R.id.next,event(pinned));
            }
        }
        v.setInt(R.id.next,"setMaxLines",roomy?2:1);
        text(R.id.next,after,tight?11:13,p.secondary);
        text(R.id.pin,pinOwnRow?pin:"",12,p.accent);
        if(pinned!=null) click(R.id.pin,event(pinned));
        if(large && status.isEmpty()) {
            if(a.tomorrow!=null && next!=a.tomorrow && !isTomorrow) {
                text(R.id.tomorrow,"明日  "+a.tomorrow.range()+"   "+name(a.tomorrow),13,p.secondary);
                click(R.id.tomorrow,event(a.tomorrow));
            }
            timeline(a,now,roomy);
        }
        return v;
    }
    void timeline(Agenda a,long now,boolean roomy) {
        RemoteViews.RemoteCollectionItems.Builder b=new RemoteViews.RemoteCollectionItems.Builder().setViewTypeCount(1);
        int n=0;
        for(Agenda.Event e:p.hide?a.remaining:a.today) {
            if(n>=p.rows) break;
            RemoteViews row=new RemoteViews(c.getPackageName(),R.layout.row);
            int pad=Math.round(c.getResources().getDisplayMetrics().density*((roomy?9:3)+3*p.density));
            row.setViewPadding(R.id.row,0,pad,0,pad);
            row.setInt(R.id.marker,"setBackgroundColor",color(e));
            line(row,R.id.span,e.range(),12,e.active(now)?p.accent:p.secondary);
            row.setInt(R.id.subject,"setMaxLines",roomy?2:1);
            row.setInt(R.id.location,"setMaxLines",roomy?2:1);
            line(row,R.id.subject,(e.active(now)?"现在 · ":"")+name(e),14,e.to<=now?p.secondary:p.ink);
            line(row,R.id.location,p.privacy?"":e.place,12,p.secondary);
            if(!p.privacy) {
                row.setOnClickFillInIntent(R.id.row,OpenActivity.payload(e));
                if(!e.place.isEmpty()) row.setOnClickFillInIntent(R.id.location,OpenActivity.payload(e).putExtra("place",e.place));
            }
            b.addItem(n++,row);
        }
        visible(v,R.id.list,n>0);
        if(n==0)return;
        v.setRemoteAdapter(R.id.list,b.build());
        if(!p.privacy){
            Intent i=OpenActivity.route(c,"list",p.id,null);
            v.setPendingIntentTemplate(R.id.list,PendingIntent.getActivity(c,p.id,i,
                    PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_MUTABLE));
        }
    }
}
