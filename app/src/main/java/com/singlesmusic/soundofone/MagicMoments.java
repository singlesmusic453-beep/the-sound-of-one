package com.singlesmusic.soundofone;
import android.content.*;
import org.json.*;
import java.util.*;
final class MagicMoments {
 static final int SPAN=30000;
 final SharedPreferences prefs;
 MagicMoments(Context c){prefs=c.getSharedPreferences("magic_moments_v1",0);}
 static final class Moment {final String key; final int start,end,count;final boolean saved;Moment(String k,int a,int b,int n,boolean s){key=k;start=a;end=b;count=n;saved=s;}}
 static String key(Track t){return t.id+"_"+t.added;}
 boolean enabled(){return prefs.getBoolean("enabled",true);}
 void enabled(boolean value){prefs.edit().putBoolean("enabled",value).apply();}
 void clear(){prefs.edit().remove("moments").apply();}
 JSONObject data(){try{return new JSONObject(prefs.getString("moments","{}"));}catch(Exception e){return new JSONObject();}}
 void record(Track t,int start,boolean manual){if(t==null||t.duration<=0||(!manual&&!enabled()))return;start=Math.max(0,Math.min(start,(int)Math.max(0,t.duration-1000)));int end=(int)Math.min(t.duration,(long)start+SPAN);String id=key(t)+":"+start;JSONObject all=data(),o=all.optJSONObject(id);if(o==null)o=new JSONObject();try{o.put("key",key(t)).put("start",start).put("end",end).put("count",o.optInt("count")+(manual?0:1)).put("saved",manual||o.optBoolean("saved")).put("updated",System.currentTimeMillis());all.put(id,o);if(all.length()>600){String oldest=null;long time=Long.MAX_VALUE;Iterator<String> it=all.keys();while(it.hasNext()){String k=it.next();JSONObject row=all.optJSONObject(k);if(row!=null&&!row.optBoolean("saved")&&row.optLong("updated")<time){oldest=k;time=row.optLong("updated");}}if(oldest!=null)all.remove(oldest);else if(all.length()>600)all.remove(id);}prefs.edit().putString("moments",all.toString()).apply();}catch(JSONException ignored){}}
 ArrayList<Moment> list(){ArrayList<Moment> result=new ArrayList<>();JSONObject all=data();Iterator<String> it=all.keys();while(it.hasNext()){JSONObject o=all.optJSONObject(it.next());if(o!=null&&(o.optBoolean("saved")||o.optInt("count")>=2))result.add(new Moment(o.optString("key"),o.optInt("start"),o.optInt("end"),o.optInt("count"),o.optBoolean("saved")));}result.sort((a,b)->a.saved!=b.saved?(a.saved?-1:1):Integer.compare(b.count,a.count));return result;}
 void remove(Moment m){JSONObject all=data();all.remove(m.key+":"+m.start);prefs.edit().putString("moments",all.toString()).apply();}
}
