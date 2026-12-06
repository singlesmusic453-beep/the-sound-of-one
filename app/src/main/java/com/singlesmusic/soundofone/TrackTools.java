package com.singlesmusic.soundofone;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class TrackTools {
 final Context ctx; final SharedPreferences prefs; final File dir;
 TrackTools(Context c){ctx=c.getApplicationContext();prefs=ctx.getSharedPreferences("track-tools-v3",0);dir=new File(ctx.getFilesDir(),"custom-art");}
 String key(Track t){return t.id+"_"+t.added;}
 JSONObject tags(Track t){try{return new JSONObject(prefs.getString("tags_"+key(t),"{}"));}catch(Exception e){return new JSONObject();}}
 Track decorate(Track t){JSONObject o=tags(t);if(o.length()==0)return t;return new Track(t.id,o.optString("title",t.title),o.optString("artist",t.artist),o.optString("album",t.album),t.albumId,t.duration,t.folder,t.added,t.uri,t.video);}
 void saveTags(Track t,String title,String artist,String album,String genre,String year,String number){try{JSONObject o=new JSONObject().put("title",title).put("artist",artist).put("album",album).put("genre",genre).put("year",year).put("track",number);prefs.edit().putString("tags_"+key(t),o.toString()).apply();}catch(JSONException ignored){}}
 void resetTags(Track t){prefs.edit().remove("tags_"+key(t)).apply();}
 File cover(Track t){return new File(dir,key(t)+".jpg");}
 boolean hasCover(Track t){return cover(t).isFile();}
 void setCover(Track t,Uri uri)throws Exception{BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;try(InputStream in=ctx.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Image unavailable");BitmapFactory.decodeStream(in,null,o);}if(o.outWidth<=0||o.outHeight<=0)throw new IOException("Not a supported image");int sample=1;while(Math.max(o.outWidth,o.outHeight)/sample>1800)sample*=2;o.inJustDecodeBounds=false;o.inSampleSize=sample;Bitmap b;try(InputStream in=ctx.getContentResolver().openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,o);}if(b==null)throw new IOException("Cannot decode image");if(!dir.exists()&&!dir.mkdirs())throw new IOException("Cannot save artwork");AtomicFile file=new AtomicFile(cover(t));FileOutputStream out=null;try{out=file.startWrite();if(!b.compress(Bitmap.CompressFormat.JPEG,92,out))throw new IOException("Cannot encode artwork");file.finishWrite(out);}catch(Exception e){if(out!=null)file.failWrite(out);throw e;}finally{b.recycle();}}
 void resetCover(Track t){new AtomicFile(cover(t)).delete();}
 Bitmap thumbnail(Track t,int max){BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(cover(t).getPath(),o);int sample=1;while(Math.max(o.outWidth,o.outHeight)/sample>max*2)sample*=2;o.inJustDecodeBounds=false;o.inSampleSize=sample;return BitmapFactory.decodeFile(cover(t).getPath(),o);}
 String note(Track t){return prefs.getString("note_"+key(t),"");}
 void note(Track t,String note){prefs.edit().putString("note_"+key(t),note).apply();}
 JSONArray cues(Track t){try{return new JSONArray(prefs.getString("cues_"+key(t),"[]"));}catch(Exception e){return new JSONArray();}}
 void addCue(Track t,String name,int ms)throws JSONException{JSONArray a=cues(t);if(a.length()>=100)throw new JSONException("Maximum 100 markers per song");a.put(new JSONObject().put("name",name).put("ms",ms));prefs.edit().putString("cues_"+key(t),a.toString()).apply();}
 void removeCue(Track t,int index){JSONArray a=cues(t);a.remove(index);prefs.edit().putString("cues_"+key(t),a.toString()).apply();}
 String filename(Track t){try(Cursor c=ctx.getContentResolver().query(t.uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}catch(Exception ignored){}return "";}
 boolean mp3(Track t){String name=filename(t);String type=ctx.getContentResolver().getType(t.uri);return name!=null&&name.toLowerCase(Locale.ROOT).endsWith(".mp3")||"audio/mpeg".equals(type)||"audio/mp3".equals(type);}
 static void frame(ByteArrayOutputStream out,String id,byte[] body)throws IOException{if(body.length==0)return;DataOutputStream d=new DataOutputStream(out);d.write(id.getBytes(StandardCharsets.US_ASCII));d.writeInt(body.length);d.writeShort(0);d.write(body);}
 static void text(ByteArrayOutputStream out,String id,String value)throws IOException{if(value==null||value.isEmpty())return;ByteArrayOutputStream body=new ByteArrayOutputStream();body.write(1);body.write(value.getBytes(StandardCharsets.UTF_16));body.write(0);body.write(0);frame(out,id,body.toByteArray());}
 static void synchsafe(OutputStream o,int n)throws IOException{o.write((n>>21)&127);o.write((n>>14)&127);o.write((n>>7)&127);o.write(n&127);}
 byte[] artwork(Track t){try{if(hasCover(t)){File f=cover(t);if(f.length()>8*1024*1024)return null;try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toByteArray();}}MediaMetadataRetriever m=new MediaMetadataRetriever();try{m.setDataSource(ctx,t.uri);byte[] b=m.getEmbeddedPicture();return b!=null&&b.length<=8*1024*1024?b:null;}finally{m.release();}}catch(Exception e){return null;}}
 String sourceTag(Track t,int key){MediaMetadataRetriever m=new MediaMetadataRetriever();try{m.setDataSource(ctx,t.uri);String v=m.extractMetadata(key);return v==null?"":v;}catch(Exception e){return "";}finally{try{m.release();}catch(Exception ignored){}}}
 void exportMp3(Track original,Uri destination)throws Exception{if(!mp3(original))throw new IOException("Only MP3 export is supported");if(original.uri.equals(destination))throw new IOException("Choose a new file");Track t=decorate(original);JSONObject tags=tags(t);ByteArrayOutputStream frames=new ByteArrayOutputStream();text(frames,"TIT2",t.title);text(frames,"TPE1",t.artist);text(frames,"TALB",t.album);text(frames,"TCON",tags.optString("genre",sourceTag(t,MediaMetadataRetriever.METADATA_KEY_GENRE)));text(frames,"TYER",tags.optString("year",sourceTag(t,MediaMetadataRetriever.METADATA_KEY_YEAR)));text(frames,"TRCK",tags.optString("track",sourceTag(t,MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)));byte[] picture=artwork(t);
 if(picture!=null&&picture.length>3){String mime=picture[0]==(byte)0xff&&picture[1]==(byte)0xd8?"image/jpeg":picture[0]==(byte)0x89&&picture[1]==0x50?"image/png":null;if(mime!=null){ByteArrayOutputStream b=new ByteArrayOutputStream();b.write(0);b.write(mime.getBytes(StandardCharsets.US_ASCII));b.write(0);b.write(3);b.write(0);b.write(picture);frame(frames,"APIC",b.toByteArray());}}
 try(InputStream raw=ctx.getContentResolver().openInputStream(t.uri)){if(raw==null)throw new IOException("Source unavailable");BufferedInputStream in=new BufferedInputStream(raw,65536);in.mark(10);byte[] header=new byte[10];int got=0;while(got<10){int n=in.read(header,got,10-got);if(n<0)break;got+=n;}if(got<2)throw new IOException("Empty MP3");if(got==10&&header[0]=='I'&&header[1]=='D'&&header[2]=='3'){for(int i=6;i<10;i++)if((header[i]&128)!=0)throw new IOException("Invalid ID3 header");long size=((header[6]&127L)<<21)|((header[7]&127L)<<14)|((header[8]&127L)<<7)|(header[9]&127L);if(header[3]==4&&(header[5]&16)!=0)size+=10;if(size>64*1024*1024)throw new IOException("Unsupported ID3 size");while(size>0){long n=in.skip(size);if(n<=0){if(in.read()==-1)throw new EOFException("Truncated MP3 tag");n=1;}size-=n;}}else in.reset();
 try(OutputStream rawOut=ctx.getContentResolver().openOutputStream(destination,"wt")){if(rawOut==null)throw new IOException("Destination unavailable");BufferedOutputStream out=new BufferedOutputStream(rawOut,65536);out.write(new byte[]{'I','D','3',3,0,0});synchsafe(out,frames.size());frames.writeTo(out);
 byte[] b=new byte[65536+128];int carry=0,n;long total=0;while((n=in.read(b,carry,65536))!=-1){int len=carry+n;total+=n;int send=Math.max(0,len-128);out.write(b,0,send);carry=len-send;System.arraycopy(b,send,b,0,carry);}if(total==0)throw new IOException("No MP3 audio data");if(!(carry==128&&b[0]=='T'&&b[1]=='A'&&b[2]=='G'))out.write(b,0,carry);out.flush();}}
 }
}
