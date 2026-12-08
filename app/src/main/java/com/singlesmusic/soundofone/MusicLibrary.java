package com.singlesmusic.soundofone;
import android.content.*;
import android.database.*;
import android.os.*;
import android.provider.MediaStore;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

// One shared, disk-backed library per process. The Android media index is authoritative.
final class MusicLibrary {
 interface Listener { void onLibrary(List<Track> tracks, boolean loading, String error); }
 private static MusicLibrary instance;
 static MusicLibrary get(Context c){if(instance==null)instance=new MusicLibrary(c.getApplicationContext());return instance;}
 final Context context; final Handler main=new Handler(Looper.getMainLooper());
 final ExecutorService io=Executors.newSingleThreadExecutor(task->new Thread(()->{android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);task.run();},"SoundOne-Library"));
 final AtomicFile file; final Set<Listener> listeners=new HashSet<>();
 List<Track> snapshot=Collections.emptyList(); boolean loaded=false,active=false,again=false,forceAgain=false,observing=false;
 // Only accessed on IO executor.
 boolean diskRead=false, diskValid=false; String token=""; List<Track> diskTracks=Collections.emptyList();
 final Runnable delayed=()->refresh(false);
 final ContentObserver observer=new ContentObserver(main){@Override public void onChange(boolean self){main.removeCallbacks(delayed);main.postDelayed(delayed,650);}};
 private MusicLibrary(Context c){context=c;file=new AtomicFile(new File(c.getFilesDir(),"music-library-v2.json"));}
 void attach(Listener l){listeners.add(l);l.onLibrary(snapshot,!loaded,null);if(!observing){try{context.getContentResolver().registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,true,observer);observing=true;}catch(Exception ignored){}}refresh(false);}
 void detach(Listener l){listeners.remove(l);}
 void refresh(boolean force){if(active){again=true;forceAgain|=force;return;}active=true;io.execute(()->{
 String error=null;
 try{
 if(!diskRead){diskRead=true;readCache();if(diskValid){List<Track> cached=diskTracks;main.post(()->deliver(cached,false,null));}}
 String before=versionToken();
 if(force||!diskValid||before==null||!before.equals(token)){
 ArrayList<Track> list=query();
 String after=versionToken();
 boolean changed=!diskValid||!same(diskTracks,list);
 diskTracks=Collections.unmodifiableList(list);diskValid=true;token=before==null?"":before;
 if(before!=null&&before.equals(after))token=after;
 if(changed||before==null||!before.equals(after)||force)writeCache();else if(before!=null)writeCache();
 List<Track> result=diskTracks;
 if(changed)main.post(()->deliver(result,false,null));
 if(before!=null&&!before.equals(after))main.post(()->refresh(false));
 }
 }catch(Exception e){error="Library update unavailable";}String message=error;
 main.post(()->{active=false;if(!loaded||message!=null)deliver(snapshot,false,message);if(again){boolean f=forceAgain;again=false;forceAgain=false;refresh(f);}});
 });}
 void deliver(List<Track> list,boolean loading,String error){boolean changed=!loaded||snapshot!=list||error!=null;loaded=!loading;snapshot=list;if(changed)for(Listener l:new ArrayList<>(listeners))l.onLibrary(list,loading,error);}
 String versionToken(){if(Build.VERSION.SDK_INT<30)return null;try{ArrayList<String> volumes=new ArrayList<>(MediaStore.getExternalVolumeNames(context));Collections.sort(volumes);StringBuilder b=new StringBuilder();for(String v:volumes)b.append(v).append(':').append(MediaStore.getVersion(context,v)).append(':').append(MediaStore.getGeneration(context,v)).append(';');return b.toString();}catch(Exception e){return null;}}
 ArrayList<Track> query(){ArrayList<Track> out=new ArrayList<>();String folder=Build.VERSION.SDK_INT>=29?MediaStore.Audio.Media.RELATIVE_PATH:MediaStore.Audio.Media.DATA;
 String[] cols={"_id","title","artist","album","album_id","duration",folder,"date_added"};
 try(Cursor c=context.getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,cols,"duration > 0",null,"_id ASC")){if(c==null)throw new IllegalStateException("Media index unavailable");while(c.moveToNext()){String dir=safe(c.getString(6),"Unknown folder");if(Build.VERSION.SDK_INT<29&&dir.contains("/"))dir=dir.substring(0,dir.lastIndexOf('/'));out.add(new Track(c.getLong(0),safe(c.getString(1),"Untitled"),safe(c.getString(2),"Unknown artist"),safe(c.getString(3),"Unknown album"),c.getLong(4),c.getLong(5),dir,c.getLong(7)));}}return out;}
 static String safe(String s,String f){return s==null||s.isEmpty()||s.equals("<unknown>")?f:s;}
 boolean same(List<Track> a,List<Track> b){if(a.size()!=b.size())return false;for(int i=0;i<a.size();i++){Track x=a.get(i),y=b.get(i);if(x.id!=y.id||x.duration!=y.duration||x.albumId!=y.albumId||x.added!=y.added||!x.title.equals(y.title)||!x.artist.equals(y.artist)||!x.album.equals(y.album)||!x.folder.equals(y.folder))return false;}return true;}
 void readCache(){try(FileInputStream in=file.openRead();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);JSONObject data=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));JSONArray rows=data.getJSONArray("tracks");ArrayList<Track> list=new ArrayList<>();for(int i=0;i<rows.length();i++){JSONArray a=rows.getJSONArray(i);list.add(new Track(a.getLong(0),a.getString(1),a.getString(2),a.getString(3),a.getLong(4),a.getLong(5),a.getString(6),a.getLong(7)));}token=data.optString("version","");diskTracks=Collections.unmodifiableList(list);diskValid=true;}catch(Exception ignored){}}
 void writeCache(){FileOutputStream out=null;try{JSONArray rows=new JSONArray();for(Track t:diskTracks)rows.put(new JSONArray().put(t.id).put(t.title).put(t.artist).put(t.album).put(t.albumId).put(t.duration).put(t.folder).put(t.added));JSONObject data=new JSONObject().put("version",token).put("tracks",rows);out=file.startWrite();out.write(data.toString().getBytes(StandardCharsets.UTF_8));file.finishWrite(out);}catch(Exception e){if(out!=null)file.failWrite(out);}}
}
