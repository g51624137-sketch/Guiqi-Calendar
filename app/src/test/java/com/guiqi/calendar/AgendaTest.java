package com.guiqi.calendar;

import org.junit.Test;
import java.time.*;
import java.util.*;
import static org.junit.Assert.*;

public class AgendaTest {
    final long t=Instant.parse("2026-12-28T16:30:00Z").toEpochMilli();
    final long hour=3600000;
    Agenda.Event event(int id,int start,int end,boolean all) {
        return new Agenda.Event(id,1,t+start*hour,t+end*hour,0,"高数复习","经世楼","极限",all);
    }
    Agenda plan(Agenda.Event... events){return new Agenda(Arrays.asList(events),t,Collections.singleton("*"));}
    @Test public void localMidnight(){assertEquals("00:30",Agenda.clock(t));assertEquals(t-hour/2,Agenda.start(Agenda.day(t)));}
    @Test public void allDay(){assertEquals(t-hour/2,Agenda.normalize(t+hour*8-hour/2,true));}
    @Test public void adjacent(){assertEquals(2,plan(event(1,-2,0,false),event(2,0,1,false)).main.id);}
    @Test public void overlaps(){Agenda a=plan(event(1,-1,4,false),event(2,-2,2,false),event(3,1,2,false));assertEquals(2,a.main.id);assertEquals(3,a.next.id);assertEquals(t+hour,a.boundary);}
    @Test public void repeatedInstances(){Agenda.Event e=event(1,1,2,false);assertEquals(2,plan(e,e,event(1,3,4,false)).remaining.size());}
    @Test public void yesterday(){assertEquals(0,plan(event(1,-3,-1,false)).today.size());}
    @Test public void timedFirst(){assertEquals(2,plan(event(1,-1,23,true),event(2,1,2,false)).main.id);}
    @Test public void tomorrow(){Agenda a=plan(event(1,24,25,false));assertSame(a.tomorrow,a.main);assertNull(a.next);assertEquals(0,a.remaining.size());}
    @Test public void idle(){assertNull(plan(event(1,51,52,false)).main);}
    @Test public void sources(){assertNull(new Agenda(Collections.singletonList(event(1,1,2,false)),t,Collections.emptySet()).main);}
    @Test public void progress(){Agenda.Event e=event(1,-1,1,false);assertEquals(50,e.percent(t));assertEquals(0,e.percent(t-hour*2));assertEquals(100,e.percent(t+hour));}
    @Test public void rules(){Agenda.Event e=event(1,-1,1,false);assertEquals("学习",e.kind(Agenda.RULES));assertEquals("课程",e.kind("课程=高数\n学习=复习"));assertTrue(e.detail(t,Agenda.RULES).contains("已用 1小时"));}
    @Test public void dayChange(){assertEquals("23:30–01:30 +1天",event(1,-1,1,false).range());}
    @Test public void tomorrowNext(){Agenda a=plan(event(1,24,25,false),event(2,26,27,false));assertEquals(2,a.next.id);}
    @Test public void roomNumber(){
        Agenda.Event e=new Agenda.Event(1,1,t,t+hour,0,"大学英语","教学楼东区经世楼315","",false);
        assertTrue(e.shortPlace(8).endsWith("315"));
    }
    @Test public void travel(){
        Agenda.Event e=new Agenda.Event(1,1,t,t+hour,0,"高铁","杭州东","目的地：上海虹桥；03车",false);
        assertEquals("前往 上海虹桥",e.detail(t,Agenda.RULES));
        Agenda.Event missing=new Agenda.Event(2,1,t,t+hour,0,"高铁","杭州东","",false);
        assertEquals("",missing.detail(t,Agenda.RULES));
    }
    @Test public void midnightEdge(){
        long tomorrow=Agenda.start(Agenda.day(t).plusDays(1));
        Agenda.Event e=new Agenda.Event(3,1,t,tomorrow,0,"跨日","","",false);
        assertFalse(e.active(tomorrow));assertEquals(tomorrow-2*hour,plan(e).boundary);
    }
    @Test public void wakeForTimer(){
        assertEquals(t+hour,plan(event(1,3,4,false)).boundary);
        assertEquals(t+hour,plan(event(1,-1,3,false)).boundary);
    }
    @Test public void noEventsMidnight(){
        assertEquals(Agenda.start(Agenda.day(t).plusDays(1)),plan().boundary);
    }
    @Test public void nearBoundary(){assertEquals("1分钟",Agenda.duration(1));}
}
