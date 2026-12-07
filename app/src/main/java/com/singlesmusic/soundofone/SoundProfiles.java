package com.singlesmusic.soundofone;
import android.content.*;
import org.json.*;
import java.util.*;
final class SoundProfiles {
 final SharedPreferences prefs;
 SoundProfiles(Context c){prefs=c.getSharedPreferences("sound_profiles_v1",0);}
 static String key(Track t){return "dna_"+t.id+"_"+t.added;}
 static JSONObject fx(AudioFx.Settings s)throws JSONException{StudioDsp.Room r=s.room;return new JSONObject().put("reverb",s.reverb).put("delay",s.delay).put("echo",s.echo).put("ms",s.delayMs).put("pitch",s.pitch).put("tempo",s.tempo).put("room",new JSONArray(new int[]{r.pre,r.size,r.diff,r.damp,r.low,r.high,r.early,r.width,r.dry,r.mod,r.modSpeed,r.bass,r.cross,r.decay}));}
 static AudioFx.Settings readFx(JSONObject o){try{JSONArray a=o.getJSONArray("room");StudioDsp.Room r=new StudioDsp.Room(a.getInt(0),a.getInt(1),a.getInt(2),a.getInt(3),a.getInt(4),a.getInt(5),a.getInt(6),a.getInt(7),a.getInt(8),a.getInt(9),a.getInt(10),a.getInt(11),a.getInt(12),a.getInt(13));return new AudioFx.Settings(o.getInt("reverb"),o.getInt("delay"),o.getInt("echo"),o.getInt("ms"),o.getInt("pitch"),(float)o.getDouble("tempo"),r);}catch(Exception e){return AudioFx.Settings.neutral(1);}}
 void save(Track t,AudioFx.Settings s)throws JSONException{prefs.edit().putString(key(t),fx(s).toString()).apply();}
 boolean has(Track t){return prefs.contains(key(t));}
 AudioFx.Settings load(Track t){try{return readFx(new JSONObject(prefs.getString(key(t),"{}")));}catch(Exception e){return AudioFx.Settings.neutral(1);}}
 void remove(Track t){prefs.edit().remove(key(t)).apply();}
 JSONObject profiles(){try{return new JSONObject(prefs.getString("headphones","{}"));}catch(Exception e){return new JSONObject();}}
 void saveHeadphones(String name,StudioDsp.Eq eq,AudioFx.Settings s)throws JSONException{JSONArray a=new JSONArray();for(float f:eq.db)a.put((double)f);JSONObject data=profiles();if(data.length()>=40&&!data.has(name))throw new JSONException("Maximum 40 profiles");data.put(name,new JSONObject().put("enabled",eq.enabled).put("bands",a).put("pre",eq.preamp).put("bass",eq.bass).put("treble",eq.treble).put("limiter",eq.limiter).put("fx",fx(s)));prefs.edit().putString("headphones",data.toString()).apply();}
 void removeHeadphones(String n){JSONObject o=profiles();o.remove(n);prefs.edit().putString("headphones",o.toString()).apply();}
 void applyHeadphones(String n,PlayerService service)throws JSONException{JSONObject o=profiles().getJSONObject(n);JSONArray a=o.getJSONArray("bands");float[] values=new float[10];for(int i=0;i<10;i++)values[i]=(float)a.getDouble(i);service.setStudioEq(o.getBoolean("enabled"),values,(float)o.getDouble("pre"),(float)o.getDouble("bass"),(float)o.getDouble("treble"),o.getBoolean("limiter"));service.applyLiveFx(readFx(o.getJSONObject("fx")));}
}
