package com.guiqi.calendar;

import android.appwidget.*;
import android.content.*;
import android.os.Bundle;

public abstract class WidgetProvider extends AppWidgetProvider {
    static final Class<?>[] TYPES={Standard.class,Compact.class,Expanded.class};
    static int type(Context c,int id) {
        AppWidgetProviderInfo info=AppWidgetManager.getInstance(c).getAppWidgetInfo(id);
        if(info!=null && c.getPackageName().equals(info.provider.getPackageName()))
            for(int n=0;n<TYPES.length;n++) if(TYPES[n].getName().equals(info.provider.getClassName())) return n;
        return -1;
    }
    @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids) { Updates.submit(c,goAsync(),false); }
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle opts) {Updates.submit(c,goAsync(),false);}
    @Override public void onDeleted(Context c,int[] ids) {
        for(int id:ids) c.deleteSharedPreferences("widget_"+id);
        Updates.submit(c,goAsync(),false);
    }
    @Override public void onRestored(Context c,int[] oldIds,int[] newIds) {
        for(int i=0;i<oldIds.length;i++) Prefs.copy(c,oldIds[i],newIds[i]);
    }
}
