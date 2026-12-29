package com.guiqi.calendar;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** All boundaries are half-open. Provider all-day timestamps represent UTC date labels. */
final class Agenda {
    static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA).withZone(ZONE);
    static final String RULES = "学习=复习,自习,刷题,备考,背单词,学习\n摄影=约拍,外景,摄影,棚拍,拍摄\n出行=高铁,火车,航班,机场,列车,出发\n课程=课,大学英语,高等数学,高数,管理学,经世楼,教学楼,教室";
    static LocalDate day(long t) { return Instant.ofEpochMilli(t).atZone(ZONE).toLocalDate(); }
    static long start(LocalDate d) { return d.atStartOfDay(ZONE).toInstant().toEpochMilli(); }
    static long normalize(long t, boolean all) {
        return all ? start(Instant.ofEpochMilli(t).atZone(ZoneOffset.UTC).toLocalDate()) : t;
    }
    static String clock(long t) { return CLOCK.format(Instant.ofEpochMilli(t)); }
    static String date(long t) { return day(t).format(DateTimeFormatter.ofPattern("M月d日 E", Locale.CHINA)); }
    static String duration(long ms) {
        long m = Math.max(0,(ms+59999)/60000);
        if (m < 60) return m+"分钟";
        long h=m/60;
        return (h>=24 ? h/24+"天"+(h%24>0?h%24+"小时":"") :
                h+"小时"+(m%60!=0?m%60+"分":""));
    }
    static class Event {
        final long id, cal, from, to;
        final int color;
        final String title, place, note;
        final boolean all;
        Event(long id, long cal, long from, long to, int color, String title, String place, String note, boolean all) {
            this.id=id; this.cal=cal; this.from=from; this.to=to; this.color=color;
            this.title=title.isEmpty()?"无标题":title; this.place=place; this.note=note; this.all=all;
        }
        String key() { return cal+":"+id+":"+from; }
        boolean active(long t) { return from<=t && t<to; }
        int percent(long t) { return (int)Math.max(0,Math.min(100,100.0*(t-from)/Math.max(1,to-from))); }
        String range() {
            long days=ChronoUnit.DAYS.between(day(from), day(all ? to-1 : to));
            if(all) return days==0?"全天":"全天 · "+(days+1)+"天";
            return clock(from)+"–"+clock(to)+(days>0?" +"+days+"天":"");
        }
        String relative(long t) {
            if (t>=to) return "已结束";
            if (t>=from) return "剩 "+duration(to-t);
            return duration(from-t)+"后";
        }
        String kind(String rules) {
            String text=(title+" "+place).toLowerCase(Locale.ROOT);
            for (String rule:rules.split("\n")) {
                String[] p=rule.split("[=＝]",2);
                if (p.length!=2) continue;
                for (String word:p[1].split("[,，]"))
                    if (!word.trim().isEmpty() && text.contains(word.trim().toLowerCase(Locale.ROOT))) return p[0].trim();
            }
            return "日程";
        }
        String shortPlace(int max) {
            if(place.codePointCount(0,place.length())<=max) return place;
            int keepEnd=(max-1)/2;
            return place.substring(0,place.offsetByCodePoints(0,max-1-keepEnd))+"…"+
                    place.substring(place.offsetByCodePoints(place.length(),-keepEnd));
        }
        String detail(long t,String rules) {
            String type=kind(rules);
            if (type.equals("学习")) return "计划 "+duration(to-from)+(active(t)?" · 已用 "+duration((t-from)/60000*60000):"")+(note.isEmpty()?"":" · "+note);
            if (type.equals("摄影")) return note;
            if (type.equals("出行")) {
                // Do not infer a destination from an unlabelled address or a flight number.
                java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:目的地|到达站|终点)[：:]\\s*([^，,。；;\\s]+)").matcher(note);
                if(m.find()) return "前往 "+m.group(1);
                return note;
            }
            return "";
        }
    }
    final List<Event> today=new ArrayList<>(), future=new ArrayList<>();
    final List<Event> remaining=new ArrayList<>();
    Event main, next, tomorrow;
    final long midnight;
    long boundary;
    Agenda(List<Event> input,long t,Set<String> selected) {
        LocalDate d=day(t);
        long zero=start(d);
        midnight=start(d.plusDays(1)); boundary=midnight;
        long after=start(d.plusDays(2));
        Set<String> keys=new HashSet<>();
        for(Event e:input) {
            if (!selected.contains("*") && !selected.contains(Long.toString(e.cal))) continue;
            if (e.to<=zero || e.to<=e.from || !keys.add(e.key())) continue;
            if (e.from<midnight) today.add(e);
            if (e.to<=t) continue;
            if (e.from<midnight) remaining.add(e);
            if (e.from>t) future.add(e);
            if (e.from>t) boundary=Math.min(boundary,e.from);
            if (!e.all) {
                long nearAt=(e.active(t)?e.to:e.from)-7200000;
                if (nearAt>t) boundary=Math.min(boundary,nearAt);
            }
            boundary=Math.min(boundary,e.to);
        }
        Comparator<Event> order=Comparator.comparingLong((Event e)->e.from).thenComparingLong(e->e.to).thenComparingLong(e->e.id);
        today.sort(order); future.sort(order); remaining.sort(order);
        // Timed events take precedence over all-day reminders, then earliest ending overlap.
        main=remaining.stream().min(Comparator.comparingInt((Event e)->(e.all?2:0)+(e.active(t)?0:1))
                .thenComparingLong(e->e.active(t)?e.to:e.from).thenComparing(order)).orElse(null);
        for (Event e:future) {
            if (tomorrow==null && e.from>=midnight && e.from<after) tomorrow=e;
            if (next==null && e!=main && e.from<after && !e.all) next=e;
        }
        if (main==null) main=tomorrow;
        if (main==next) next=null;
        if (next==null && main!=tomorrow) next=tomorrow;
        if (main==tomorrow && main!=null) {
            next=null;
            for(Event e:future) if(e!=main && e.from>=midnight && e.from<after){next=e;break;}
        }
    }
}
