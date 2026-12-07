package com.singlesmusic.soundofone;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.media.MediaScannerConnection;
import ai.onnxruntime.*;
import java.io.*;
import java.nio.*;
import java.util.*;

final class StemEngine {
 static final String[] NAMES={"Drums","Bass","Other","Vocals"};
 static final int RATE=44100,N=343980,OVERLAP=N/4,HOP=N-OVERLAP;
 static final String MODEL_URL="https://huggingface.co/StemSplitio/htdemucs-onnx/resolve/main/htdemucs_fp16weights.onnx";
 interface Progress {void update(int percent,String status);}
 static File model(Context c){return new File(c.getFilesDir(),"htdemucs.onnx");}
 static void install(Context c,Uri uri,AudioFx.Cancel cancel,Progress progress)throws Exception{
  File dst=model(c),tmp=new File(c.getFilesDir(),"htdemucs.import");boolean ok=false;long total=0;
  try{try(InputStream in=c.getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(tmp)){if(in==null)throw new IOException("Model file unavailable");byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){AudioFx.check(cancel);total+=n;if(total>400_000_000L)throw new IOException("Model exceeds 400 MB");out.write(b,0,n);progress.update(-1,"Imported "+(total/1_000_000)+" MB");}out.getFD().sync();}
   if(total<100_000_000L)throw new IOException("Select the complete HT-Demucs ONNX model");
   AudioFx.check(cancel);
   if(!tmp.renameTo(dst))throw new IOException("Could not install model");ok=true;
  }finally{if(!ok)tmp.delete();}
 }
 static final class Source implements Closeable {
  final RandomAccessFile f;final int rate,ch;final long frames,length;final byte[] data=new byte[65536];long base=-1;int cached;
  Source(File wav)throws IOException{f=new RandomAccessFile(wav,"r");try{f.seek(22);ch=SoundInspector.u16(f);rate=(int)SoundInspector.u32(f);f.seek(40);frames=SoundInspector.u32(f)/(ch*2);if(ch<1||ch>2||rate<=0||frames<=0)throw new IOException("Unsupported source");length=Math.round(frames*(double)RATE/rate);if(length<=0||length>RATE*60L*60L)throw new IOException("Select audio up to 60 minutes");}catch(Exception e){f.close();throw e;}}
  float sample(long n,int c)throws IOException{if(n<0||n>=frames)return 0;if(base<0||n<base||n>=base+cached){base=n;cached=(int)Math.min(frames-base,data.length/(2*ch));f.seek(44+base*ch*2);f.readFully(data,0,cached*ch*2);}int i=(int)((n-base)*ch+Math.min(c,ch-1))*2;return (short)((data[i]&255)|((data[i+1]&255)<<8))/32768f;}
  void segment(long from,float[] input)throws IOException{Arrays.fill(input,0);int count=(int)Math.min(N,length-from);for(int i=0;i<count;i++){double x=(from+i)*(double)rate/RATE;long at=(long)x;float frac=(float)(x-at);for(int c=0;c<2;c++){float a=sample(at,c),b=sample(Math.min(frames-1,at+1),c);input[c*N+i]=a+(b-a)*frac;}}}
  public void close()throws IOException{f.close();}
 }
 static String[] separate(Context ctx,Track track,AudioFx.Cancel cancel,Progress progress)throws Exception{
  if(!model(ctx).isFile())throw new IOException("Install the HT-Demucs model first");
  if(!Arrays.asList(Build.SUPPORTED_64_BIT_ABIS).contains("arm64-v8a")&&!Arrays.asList(Build.SUPPORTED_64_BIT_ABIS).contains("x86_64"))throw new IOException("64-bit Android required");
  android.app.ActivityManager am=(android.app.ActivityManager)ctx.getSystemService(Context.ACTIVITY_SERVICE);android.app.ActivityManager.MemoryInfo mi=new android.app.ActivityManager.MemoryInfo();am.getMemoryInfo(mi);if(mi.lowMemory||mi.availMem<1100L*1024*1024)throw new IOException("Not enough free RAM. Close other apps and retry.");
  progress.update(0,"Decoding original audio");File decoded=null;File[] files=new File[4];AudioFx.Wav[] writers=new AudioFx.Wav[4];ArrayList<Uri> published=new ArrayList<>();ArrayList<File> legacy=new ArrayList<>();boolean success=false;
  try{
   decoded=AudioFx.render(ctx,track,AudioFx.Settings.neutral(1),false,cancel);
   try(Source src=new Source(decoded);OrtSession.SessionOptions opts=new OrtSession.SessionOptions()){
    opts.setIntraOpNumThreads(2);opts.setInterOpNumThreads(1);opts.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT);
    progress.update(1,"Loading offline AI model");OrtEnvironment env=OrtEnvironment.getEnvironment();
    try(OrtSession session=env.createSession(model(ctx).getAbsolutePath(),opts)){
     if(!session.getInputNames().contains("mix")||!session.getOutputNames().contains("stems"))throw new IOException("Wrong model: expected mix → stems");
     for(int j=0;j<4;j++){files[j]=File.createTempFile("stem-"+j+"-",".wav",ctx.getCacheDir());writers[j]=new AudioFx.Wav(files[j],RATE,2);}
     float[] input=new float[2*N];float[][][] previous=new float[4][2][OVERLAP];ByteBuffer buf=ByteBuffer.allocate(8192*4).order(ByteOrder.LITTLE_ENDIAN);
     for(long from=0;from<src.length;from+=HOP){AudioFx.check(cancel);src.segment(from,input);progress.update(2+(int)(88*from/src.length),"Separating four stems on device");
      try(OnnxTensor tensor=OnnxTensor.createTensor(env,FloatBuffer.wrap(input),new long[]{1,2,N});OrtSession.Result out=session.run(Collections.singletonMap("mix",tensor))){
       OnnxValue value=out.get("stems").orElseThrow(()->new IllegalStateException("No stems output"));Object raw=value.getValue();if(!(raw instanceof float[][][][]))throw new IOException("Unexpected model output");float[][][][] arr=(float[][][][])raw;if(arr.length!=1||arr[0].length!=4)throw new IOException("Expected four stems");
       int remaining=(int)Math.min(N,src.length-from);boolean last=remaining<=N&&from+N>=src.length;int emit=last?remaining:HOP;
       for(int j=0;j<4;j++){if(arr[0][j].length!=2||arr[0][j][0].length!=N||arr[0][j][1].length!=N)throw new IOException("Unexpected stem dimensions");for(int i=0;i<emit;i++){if((i&4095)==0)AudioFx.check(cancel);for(int c=0;c<2;c++){float v=arr[0][j][c][i];if(from>0&&i<OVERLAP){float w=(i+.5f)/OVERLAP;v=previous[j][c][i]*(1-w)+v*w;}buf.putShort(StudioDsp.pcm(v));}if(!buf.hasRemaining()){buf.flip();writers[j].write(buf);buf.clear();}}buf.flip();writers[j].write(buf);buf.clear();if(!last)for(int c=0;c<2;c++)System.arraycopy(arr[0][j][c],HOP,previous[j][c],0,OVERLAP);}
       if(last)break;
      }
     }
    }
   }
   for(int j=0;j<4;j++){writers[j].finish();writers[j].close();writers[j]=null;}
   AudioFx.check(cancel);String prefix=AudioFx.safeName(track.title)+" - "+System.currentTimeMillis();String[] names=new String[4];
   for(int j=0;j<4;j++){progress.update(92+j*2,"Saving "+NAMES[j]);names[j]=prefix+" - "+NAMES[j]+".wav";if(Build.VERSION.SDK_INT>=29){ContentValues v=new ContentValues();v.put(MediaStore.Audio.Media.DISPLAY_NAME,names[j]);v.put(MediaStore.Audio.Media.TITLE,prefix+" - "+NAMES[j]);v.put(MediaStore.Audio.Media.ARTIST,track.artist);v.put(MediaStore.Audio.Media.ALBUM,prefix+" - Stems");v.put(MediaStore.Audio.Media.MIME_TYPE,"audio/wav");v.put(MediaStore.Audio.Media.RELATIVE_PATH,Environment.DIRECTORY_MUSIC+"/Sound of One/Stems");v.put(MediaStore.Audio.Media.IS_PENDING,1);Uri uri=ctx.getContentResolver().insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),v);if(uri==null)throw new IOException("Could not create stem");published.add(uri);try(OutputStream stream=ctx.getContentResolver().openOutputStream(uri,"w")){if(stream==null)throw new IOException("Cannot save stem");AudioFx.copy(files[j],stream,cancel);}}
    else{File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),"Sound of One/Stems");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Storage access required");File dest=new File(dir,names[j]);legacy.add(dest);try(OutputStream stream=new FileOutputStream(dest)){AudioFx.copy(files[j],stream,cancel);}}}
   AudioFx.check(cancel);for(Uri uri:published){ContentValues v=new ContentValues();v.put(MediaStore.Audio.Media.IS_PENDING,0);if(ctx.getContentResolver().update(uri,v,null,null)<=0)throw new IOException("Could not publish stems");}for(File f:legacy)MediaScannerConnection.scanFile(ctx,new String[]{f.getAbsolutePath()},new String[]{"audio/wav"},null);
   success=true;progress.update(100,"Four stems saved");return names;
  }finally{for(AudioFx.Wav w:writers)if(w!=null)try{w.close();}catch(Exception ignored){}for(File f:files)if(f!=null)f.delete();if(decoded!=null)decoded.delete();if(!success){for(Uri u:published)try{ctx.getContentResolver().delete(u,null,null);}catch(Exception ignored){}for(File f:legacy)f.delete();}}
 }
}
