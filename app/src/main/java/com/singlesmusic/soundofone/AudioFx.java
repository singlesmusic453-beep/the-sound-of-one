package com.singlesmusic.soundofone;

import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import androidx.media3.common.C;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.audio.SonicAudioProcessor;
import java.io.*;
import java.nio.*;
import java.util.Locale;
import java.util.concurrent.CancellationException;

/** Bounded-memory offline PCM processor; source media is always opened read-only. */
final class AudioFx {
 static final class Settings {
  final int reverb,delay,echo,delayMs,pitch; final float tempo; final StudioDsp.Room room; final SoundLab.Mix lab;
  Settings(int r,int d,int e,int ms,int p,float t){this(r,d,e,ms,p,t,StudioDsp.Room.defaults());}
  Settings(int r,int d,int e,int ms,int p,float t,StudioDsp.Room room){this(r,d,e,ms,p,t,room,SoundLab.Mix.normal());}
  Settings(int r,int d,int e,int ms,int p,float t,StudioDsp.Room room,SoundLab.Mix lab){reverb=r;delay=d;echo=e;delayMs=ms;pitch=p;tempo=t;this.room=room;this.lab=lab;}
  static Settings neutral(float tempo){return new Settings(0,0,0,300,0,tempo);}
  boolean wet(){return reverb!=0||delay!=0||echo!=0||room.dry!=100;}
  float pitchRatio(){return (float)Math.pow(2,pitch/12.0);}
  Settings wetOnly(){return new Settings(reverb,delay,echo,delayMs,0,1,room);}
 }
 interface Cancel {boolean cancelled();}
 static void check(Cancel c){if(Thread.currentThread().isInterrupted()||c.cancelled())throw new CancellationException();}
 static final class Line {
  final float[] a; int pos; float damp;
  Line(int n){a=new float[Math.max(1,n)];}
  float step(float x,float feedback,float damping){float y=a[pos];damp+=damping*(y-damp);a[pos]=x+feedback*damp;if(++pos==a.length)pos=0;return y;}
 }
 static final class Wet {
  final Settings s;final StudioDsp dsp;final SoundLab lab;final short[] frame;
  Wet(Settings s,int rate,int ch){this.s=s;dsp=new StudioDsp(rate,ch);lab=new SoundLab(rate);dsp.set(s,StudioDsp.Eq.flat());frame=new short[ch];}
  void process(ByteBuffer input,ByteBuffer out,int width){for(int c=0;c<frame.length;c++)frame[c]=width==2?input.getShort():(short)Math.max(-32768,Math.min(32767,Math.round(input.getFloat()*32768)));if(!s.lab.neutral())lab.process(frame,s.lab);dsp.process(frame);for(short x:frame)out.putShort(x);}
  void silence(ByteBuffer out){java.util.Arrays.fill(frame,(short)0);dsp.process(frame);for(short x:frame)out.putShort(x);}
 }
 static void le16(RandomAccessFile f,int n)throws IOException{f.write(n&255);f.write((n>>>8)&255);}
 static void le32(RandomAccessFile f,long n)throws IOException{for(int i=0;i<4;i++)f.write((int)(n>>>(8*i))&255);}
 static final class Wav implements Closeable {
  final RandomAccessFile f; final int rate,ch; long bytes; boolean done=false;
  Wav(File file,int rate,int ch)throws IOException{this.rate=rate;this.ch=ch;f=new RandomAccessFile(file,"rw");try{f.setLength(0);f.write(new byte[44]);}catch(IOException e){f.close();throw e;}}
  void write(ByteBuffer data)throws IOException{byte[] b=new byte[Math.min(32768,Math.max(1,data.remaining()))];while(data.hasRemaining()){int n=Math.min(b.length,data.remaining());data.get(b,0,n);bytes+=n;if(bytes>0x7ffff000L)throw new IOException("Version exceeds WAV size limit");f.write(b,0,n);}}
  void finish()throws IOException{if(bytes==0)throw new IOException("No audio decoded");f.seek(0);f.writeBytes("RIFF");le32(f,36+bytes);f.writeBytes("WAVEfmt ");le32(f,16);le16(f,1);le16(f,ch);le32(f,rate);le32(f,(long)rate*ch*2);le16(f,ch*2);le16(f,16);f.writeBytes("data");le32(f,bytes);done=true;}
  public void close()throws IOException{f.close();}
 }
 static final class Pipeline implements Closeable {
  final int rate,ch,encoding; final Wet wet; final Wav wav; final SonicAudioProcessor sonic;
  Pipeline(File out,MediaFormat format,Settings s)throws Exception{
   rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE);ch=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
   encoding=format.containsKey(MediaFormat.KEY_PCM_ENCODING)?format.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
   if(ch<1||ch>2||rate<8000||rate>192000)throw new IOException("Only mono/stereo audio at 8–192 kHz is supported");
   if(encoding!=AudioFormat.ENCODING_PCM_16BIT&&encoding!=AudioFormat.ENCODING_PCM_FLOAT)throw new IOException("Unsupported decoder PCM format");
   wet=new Wet(s,rate,ch);
   if(Math.abs(s.tempo-1)>.001||s.pitch!=0){sonic=new SonicAudioProcessor();sonic.setSpeed(s.tempo);sonic.setPitch(s.pitchRatio());sonic.configure(new AudioProcessor.AudioFormat(rate,ch,C.ENCODING_PCM_16BIT));sonic.flush();}else sonic=null;
   wav=new Wav(out,rate,ch);
  }
  void input(ByteBuffer b,Cancel cancel)throws Exception{
   b.order(ByteOrder.LITTLE_ENDIAN);int width=encoding==AudioFormat.ENCODING_PCM_FLOAT?4:2;
   if(b.remaining()%(width*ch)!=0)throw new IOException("Unaligned PCM");
   while(b.hasRemaining()){check(cancel);int count=Math.min(b.remaining()/width,4096*ch);ByteBuffer pcm=ByteBuffer.allocateDirect(count*2).order(ByteOrder.nativeOrder());
    for(int i=0;i<count;i+=ch)wet.process(b,pcm,width);pcm.flip();push(pcm);}
  }
  void push(ByteBuffer pcm)throws IOException{if(sonic==null){wav.write(pcm);return;}while(pcm.hasRemaining()){int before=pcm.remaining();sonic.queueInput(pcm);drain();if(pcm.remaining()==before)throw new IOException("Time stretch stalled");}}
  void drain()throws IOException{ByteBuffer b;while((b=sonic.getOutput()).hasRemaining())wav.write(b);}
  void finish(boolean tail,Cancel cancel)throws Exception{
   if(tail&&wet.s.wet()){int frames=(int)(rate*Math.max(2,Math.min(12,wet.s.room.decay/100f+1)));while(frames>0){check(cancel);int n=Math.min(frames,4096);ByteBuffer pcm=ByteBuffer.allocateDirect(n*ch*2).order(ByteOrder.nativeOrder());for(int i=0;i<n;i++)wet.silence(pcm);pcm.flip();push(pcm);frames-=n;}}
   if(sonic!=null){sonic.queueEndOfStream();drain();if(!sonic.isEnded())throw new IOException("Time stretch did not finish");}wav.finish();
  }
  public void close()throws IOException{try{wav.close();}finally{if(sonic!=null)sonic.reset();}}
 }
 static File render(Context ctx,Track t,Settings s,boolean tail,Cancel cancel)throws Exception{
  File out=File.createTempFile("soundfx-",".wav",ctx.getCacheDir());MediaExtractor ex=new MediaExtractor();MediaCodec codec=null;Pipeline pipe=null;boolean success=false,started=false;
  try{ex.setDataSource(ctx,t.uri,null);MediaFormat fmt=null;String mime=null;
   for(int i=0;i<ex.getTrackCount();i++){MediaFormat f=ex.getTrackFormat(i);String m=f.getString(MediaFormat.KEY_MIME);if(m!=null&&m.startsWith("audio/")){ex.selectTrack(i);fmt=f;mime=m;break;}}
   if(fmt==null)throw new IOException("No audio stream");
   if("audio/raw".equals(mime)){
    pipe=new Pipeline(out,fmt,s);ByteBuffer raw=ByteBuffer.allocateDirect(262144);
    while(true){check(cancel);raw.clear();int n=ex.readSampleData(raw,0);if(n<0)break;raw.position(0);raw.limit(n);pipe.input(raw,cancel);ex.advance();}
   }else{
    fmt.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT);
    codec=MediaCodec.createDecoderByType(mime);codec.configure(fmt,null,null,0);codec.start();started=true;
    MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();boolean inputEnd=false,outputEnd=false;long last=android.os.SystemClock.elapsedRealtime();
    while(!outputEnd){check(cancel);if(!inputEnd){int in=codec.dequeueInputBuffer(5000);if(in>=0){ByteBuffer b=codec.getInputBuffer(in);if(b==null)throw new IOException("Decoder input unavailable");b.clear();int n=ex.readSampleData(b,0);if(n<0){codec.queueInputBuffer(in,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnd=true;}else{codec.queueInputBuffer(in,0,n,Math.max(0,ex.getSampleTime()),0);ex.advance();}last=android.os.SystemClock.elapsedRealtime();}}
     int idx=codec.dequeueOutputBuffer(info,5000);
     if(idx==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat actual=codec.getOutputFormat();if(pipe==null)pipe=new Pipeline(out,actual,s);else if(actual.getInteger(MediaFormat.KEY_SAMPLE_RATE)!=pipe.rate||actual.getInteger(MediaFormat.KEY_CHANNEL_COUNT)!=pipe.ch||(actual.containsKey(MediaFormat.KEY_PCM_ENCODING)&&actual.getInteger(MediaFormat.KEY_PCM_ENCODING)!=pipe.encoding))throw new IOException("Audio format changes are unsupported");last=android.os.SystemClock.elapsedRealtime();}
     else if(idx>=0){try{if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){if(pipe==null)pipe=new Pipeline(out,codec.getOutputFormat(),s);ByteBuffer b=codec.getOutputBuffer(idx);if(b==null)throw new IOException("Decoder output unavailable");b.position(info.offset);b.limit(info.offset+info.size);pipe.input(b,cancel);}outputEnd=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;}finally{codec.releaseOutputBuffer(idx,false);}last=android.os.SystemClock.elapsedRealtime();}
     if(android.os.SystemClock.elapsedRealtime()-last>15000)throw new IOException("Decoder timed out");
    }
   }
   if(pipe==null)throw new IOException("No decoded audio");pipe.finish(tail,cancel);pipe.close();pipe=null;success=true;return out;
  }finally{if(pipe!=null)try{pipe.close();}catch(Exception ignored){}if(codec!=null){if(started)try{codec.stop();}catch(Exception ignored){}try{codec.release();}catch(Exception ignored){}}ex.release();if(!success)out.delete();}
 }
 static String safeName(String name){String n=name.replaceAll("[^\\p{L}\\p{N} ._-]","_").trim();return n.isEmpty()?"Track":n.length()>80?n.substring(0,80):n;}
 static void copy(File src,OutputStream out,Cancel cancel)throws IOException{try(InputStream in=new BufferedInputStream(new FileInputStream(src))){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){check(cancel);out.write(b,0,n);}}}
 static String saveVersion(Context ctx,Track t,Settings s,String version,Cancel cancel)throws Exception{
  File out=render(ctx,t,s,true,cancel);String title=safeName(t.title)+" - "+safeName(version)+" - "+System.currentTimeMillis();String filename=title+".wav";
  try{check(cancel);if(Build.VERSION.SDK_INT>=29){ContentResolver resolver=ctx.getContentResolver();ContentValues v=new ContentValues();v.put(MediaStore.Audio.Media.DISPLAY_NAME,filename);v.put(MediaStore.Audio.Media.TITLE,title);v.put(MediaStore.Audio.Media.ARTIST,t.artist);v.put(MediaStore.Audio.Media.ALBUM,t.album);v.put(MediaStore.Audio.Media.MIME_TYPE,"audio/wav");v.put(MediaStore.Audio.Media.RELATIVE_PATH,Environment.DIRECTORY_MUSIC+"/Sound of One/Versions");v.put(MediaStore.Audio.Media.IS_PENDING,1);
    Uri dest=resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),v);if(dest==null)throw new IOException("Cannot create version");boolean saved=false;
    try{try(OutputStream stream=resolver.openOutputStream(dest,"w")){if(stream==null)throw new IOException("Cannot open version");copy(out,stream,cancel);}check(cancel);ContentValues ready=new ContentValues();ready.put(MediaStore.Audio.Media.IS_PENDING,0);if(resolver.update(dest,ready,null,null)<=0)throw new IOException("Cannot publish version");saved=true;}finally{if(!saved)try{resolver.delete(dest,null,null);}catch(Exception ignored){}}
   }else{File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),"Sound of One/Versions");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Storage permission required");File dest=new File(dir,filename);boolean saved=false;try{try(OutputStream stream=new FileOutputStream(dest)){copy(out,stream,cancel);}saved=true;}finally{if(!saved)dest.delete();}MediaScannerConnection.scanFile(ctx,new String[]{dest.getAbsolutePath()},new String[]{"audio/wav"},null);}
   return filename;
  }finally{out.delete();}
 }
}
