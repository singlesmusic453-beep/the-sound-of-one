package com.singlesmusic.soundofone;
import android.content.*;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.media.*;
import org.json.*;
import java.util.*;

final class VideoLibrary {
 final Context ctx;final SharedPreferences prefs;
 VideoLibrary(Context c){ctx=c.getApplicationContext();prefs=ctx.getSharedPreferences("video-audio-v5",0);}
 List<Track> load(){ArrayList<Track> list=new ArrayList<>();try{JSONArray a=new JSONArray(prefs.getString("videos","[]"));for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);long id=o.getLong("id");list.add(new Track(id,o.getString("name"),"Video audio","Video collection",id,o.getLong("duration"),"Videos",o.getLong("added"),Uri.parse(o.getString("uri")),true));}}catch(Exception ignored){}return list;}
 synchronized int add(List<Uri> uris){ArrayList<Track> list=new ArrayList<>(load());int count=0;for(Uri uri:uris){boolean exists=false;for(Track t:list)if(t.uri.equals(uri)){exists=true;break;}if(exists)continue;
 try{MediaExtractor ex=new MediaExtractor();long duration=0;boolean audio=false;try{ex.setDataSource(ctx,uri,null);for(int i=0;i<ex.getTrackCount();i++){MediaFormat f=ex.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("audio/")){audio=true;if(f.containsKey(MediaFormat.KEY_DURATION))duration=Math.max(duration,f.getLong(MediaFormat.KEY_DURATION)/1000);}}}finally{ex.release();}if(!audio)continue;
 String name="Video audio";try(Cursor c=ctx.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}if(name==null)name="Video audio";int dot=name.lastIndexOf('.');if(dot>0)name=name.substring(0,dot);
 if(duration<=0){MediaMetadataRetriever m=new MediaMetadataRetriever();try{m.setDataSource(ctx,uri);duration=Long.parseLong(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));}finally{m.release();}}
 long id=-2;for(Track t:list)id=Math.min(id,t.id-1);list.add(new Track(id,name,"Video audio","Video collection",id,duration,"Videos",System.currentTimeMillis()/1000,uri,true));count++;
 }catch(Exception ignored){}}save(list);return count;}
 synchronized void remove(Track t){ArrayList<Track> list=new ArrayList<>(load());list.removeIf(x->x.id==t.id);save(list);try{ctx.getContentResolver().releasePersistableUriPermission(t.uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}}
 private void save(List<Track> list){JSONArray a=new JSONArray();for(Track t:list){try{a.put(new JSONObject().put("id",t.id).put("name",t.title).put("duration",t.duration).put("added",t.added).put("uri",t.uri.toString()));}catch(Exception ignored){}}prefs.edit().putString("videos",a.toString()).apply();}
}
