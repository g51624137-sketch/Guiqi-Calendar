package com.guiqi.calendar;

import android.content.*;
import android.content.res.Configuration;
import android.graphics.Color;
import java.util.*;

final class Prefs {
    final SharedPreferences p;
    final int id;
    final Set<String> sources;
    final boolean privacy, hide, original, dark;
    final int rows, scale, density, background, ink, secondary, accent;
    final String rules, pin;
    static SharedPreferences file(Context c,int id) { return c.getSharedPreferences("widget_"+id,0); }
    static void copy(Context c,int from,int to) {
        SharedPreferences.Editor ed=file(c,to).edit().clear();
        file(c,from).getAll().forEach((k,v)->{
            if(v instanceof Integer) ed.putInt(k,(int)v);
            if(v instanceof String) ed.putString(k,(String)v);
            if(v instanceof Boolean) ed.putBoolean(k,(boolean)v);
            if(v instanceof Set<?>) {
                Set<String> set=new HashSet<>();
                for(Object item:(Set<?>)v) set.add(item.toString());
                ed.putStringSet(k,set);
            }
        });
        ed.putBoolean("ready",true).apply();
    }
    Prefs(Context c,int id) {
        this.id=id;
        p=file(c,id);
        sources=p.getStringSet("sources",Collections.singleton("*"));
        privacy=p.getBoolean("privacy",false); hide=p.getBoolean("hide",true);
        original=p.getBoolean("original",true);
        rows=p.getInt("rows",10); scale=p.getInt("scale",100); density=p.getInt("density",1);
        rules=p.getString("rules",Agenda.RULES); pin=p.getString("pin","");
        int theme=p.getInt("theme",0);
        dark=theme>=2 || (theme==0 && (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES);
        int base=theme==3?0:dark?0x202322:0xf7f9f7;
        background=base | ((theme==3?100:p.getInt("opacity",96))*255/100<<24);
        ink=dark?0xfff2f5f3:0xff17221f; secondary=dark?0xffbbc6c0:0xff52615c;
        int pick=p.getInt("accent",dark?0xff89d9bf:0xff146953);
        accent=contrast(pick);
    }
    int contrast(int color) {
        float[] hsv=new float[3]; Color.colorToHSV(color,hsv);
        if(dark) {hsv[2]=Math.max(.85f,hsv[2]);hsv[1]=Math.min(.50f,hsv[1]);}
        else hsv[2]=Math.min(.47f,hsv[2]);
        return Color.HSVToColor(hsv);
    }
}
