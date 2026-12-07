package com.singlesmusic.soundofone;
import android.content.*;
import android.media.*;
import java.io.*;
import java.util.*;
final class SoundInspector {
 static final class Result {int rate,channels;long frames,clipped;double peak,rms,correlation,truePeak,loudness;double[] spectrum=new double[10];String mime="Unknown";int bitrate;boolean correlationAvailable;}
 static final class Filter {double b0,b1,b2,a1,a2,z1,z2;double run(double x){double y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;return y;}
 static Filter shelf(int rate){Filter f=new Filter();double k=Math.tan(Math.PI*1681.974450955533/rate),q=.7071752369554196,v=Math.pow(10,3.99984385397/20),vb=Math.pow(v,.499666774155),a=1+k/q+k*k;f.b0=(v+vb*k/q+k*k)/a;f.b1=2*(k*k-v)/a;f.b2=(v-vb*k/q+k*k)/a;f.a1=2*(k*k-1)/a;f.a2=(1-k/q+k*k)/a;return f;}
 static Filter highpass(int rate){Filter f=new Filter();double k=Math.tan(Math.PI*38.13547087602444/rate),q=.5003270373238773,a=1+k/q+k*k;f.b0=1;f.b1=-2;f.b2=1;f.a1=2*(k*k-1)/a;f.a2=(1-k/q+k*k)/a;return f;}}
 static double db(double amplitude){return amplitude>0?20*Math.log10(amplitude):Double.NEGATIVE_INFINITY;}
 static double lu(double energy){return energy>0?-.691+10*Math.log10(energy):Double.NEGATIVE_INFINITY;}
 static int u16(RandomAccessFile f)throws IOException{return f.readUnsignedByte()|(f.readUnsignedByte()<<8);}
 static long u32(RandomAccessFile f)throws IOException{return (long)u16(f)|((long)u16(f)<<16);}
 static double gated(ArrayList<Double> blocks){double sum=0;int n=0;for(double v:blocks)if(lu(v)>=-70){sum+=v;n++;}if(n==0)return Double.NEGATIVE_INFINITY;double threshold=Math.max(-70,lu(sum/n)-10);sum=0;n=0;for(double v:blocks)if(lu(v)>=threshold){sum+=v;n++;}return n==0?Double.NEGATIVE_INFINITY:lu(sum/n);}
 static Result inspect(Context ctx,Track t,AudioFx.Cancel cancel)throws Exception{Result r=new Result();MediaExtractor ex=new MediaExtractor();try{ex.setDataSource(ctx,t.uri,null);for(int i=0;i<ex.getTrackCount();i++){MediaFormat f=ex.getTrackFormat(i);String m=f.getString(MediaFormat.KEY_MIME);if(m!=null&&m.startsWith("audio/")){r.mime=m;if(f.containsKey(MediaFormat.KEY_BIT_RATE))r.bitrate=f.getInteger(MediaFormat.KEY_BIT_RATE);break;}}}finally{ex.release();}
 File wav=AudioFx.render(ctx,t,AudioFx.Settings.neutral(1),false,cancel);try(RandomAccessFile f=new RandomAccessFile(wav,"r")){f.seek(22);r.channels=u16(f);r.rate=(int)u32(f);f.seek(40);long bytes=u32(f);f.seek(44);r.frames=bytes/(r.channels*2);if(r.frames<=0)throw new IOException("No decoded audio");Filter[] sh=new Filter[r.channels],hp=new Filter[r.channels];for(int c=0;c<r.channels;c++){sh[c]=Filter.shelf(r.rate);hp[c]=Filter.highpass(r.rate);}
 int step=Math.max(1,r.rate/10),subCount=0,subIndex=0,filled=0;double[] sub=new double[4];double subEnergy=0,total=0,peak=0,truePeak=0,l2=0,r2=0,lr=0;ArrayList<Double> blocks=new ArrayList<>();double[][] hist=new double[r.channels][4];int nfft=2048,fftAt=0,fftCount=0;double[] re=new double[nfft],im=new double[nfft],bins=new double[10];int[] binCounts=new int[10];byte[] buffer=new byte[65536];long left=r.frames;
 while(left>0){AudioFx.check(cancel);int count=(int)Math.min(left,buffer.length/(2*r.channels));f.readFully(buffer,0,count*2*r.channels);int at=0;for(int i=0;i<count;i++){double a=0,b=0,weighted=0;for(int c=0;c<r.channels;c++){int sample=(short)((buffer[at]&255)|((buffer[at+1]&255)<<8));at+=2;double v=sample/32768.0;total+=v*v;peak=Math.max(peak,Math.abs(v));truePeak=Math.max(truePeak,Math.abs(v));if(sample==32767||sample==-32768)r.clipped++;if(c==0)a=v;else b=v;double k=hp[c].run(sh[c].run(v));weighted+=k*k;double[] h=hist[c];h[0]=h[1];h[1]=h[2];h[2]=h[3];h[3]=v;for(int q=1;q<4;q++){double x=q/4.0,y=.5*((2*h[1])+(-h[0]+h[2])*x+(2*h[0]-5*h[1]+4*h[2]-h[3])*x*x+(-h[0]+3*h[1]-3*h[2]+h[3])*x*x*x);truePeak=Math.max(truePeak,Math.abs(y));}}
 if(r.channels==2){l2+=a*a;r2+=b*b;lr+=a*b;}else b=a;
 subEnergy+=weighted;if(++subCount==step){sub[subIndex]=subEnergy/step;subIndex=(subIndex+1)%4;filled=Math.min(4,filled+1);if(filled==4){double sum=0;for(double v:sub)sum+=v;blocks.add(sum/4);}subCount=0;subEnergy=0;}
 // Sample one FFT window every ~0.5 second; mono mid spectrum.
 if(fftAt<nfft){re[fftAt]=(a+b)*.5*(.5-.5*Math.cos(2*Math.PI*fftAt/(nfft-1)));im[fftAt]=0;fftAt++;if(fftAt==nfft){fft(re,im);for(int k=1;k<nfft/2;k++){double hz=(double)k*r.rate/nfft;int band=(int)Math.round(Math.log(hz/31)/Math.log(2));if(band>=0&&band<10){bins[band]+=re[k]*re[k]+im[k]*im[k];binCounts[band]++;}}fftCount++;}}else if(++fftAt>=Math.max(nfft+1,r.rate/2))fftAt=0;
 }left-=count;}
 r.peak=db(peak);r.rms=db(Math.sqrt(total/(r.frames*r.channels)));r.truePeak=db(truePeak);r.correlationAvailable=r.channels==2&&l2>0&&r2>0;r.correlation=r.correlationAvailable?lr/Math.sqrt(l2*r2):0;r.loudness=gated(blocks);double max=0;for(int i=0;i<10;i++){r.spectrum[i]=binCounts[i]==0?0:bins[i]/binCounts[i];max=Math.max(max,r.spectrum[i]);}for(int i=0;i<10;i++)r.spectrum[i]=max>0&&r.spectrum[i]>0?Math.max(-60,10*Math.log10(r.spectrum[i]/max)):-60;return r;
 }finally{wav.delete();}}
 static void fft(double[] a,double[] b){int n=a.length;for(int i=1,j=0;i<n;i++){int bit=n>>1;for(;(j&bit)!=0;bit>>=1)j^=bit;j^=bit;if(i<j){double t=a[i];a[i]=a[j];a[j]=t;}}for(int len=2;len<=n;len<<=1){double ang=-2*Math.PI/len,wr0=Math.cos(ang),wi0=Math.sin(ang);for(int i=0;i<n;i+=len){double wr=1,wi=0;for(int j=0;j<len/2;j++){int u=i+j,v=u+len/2;double ar=a[v]*wr-b[v]*wi,ai=a[v]*wi+b[v]*wr;a[v]=a[u]-ar;b[v]=b[u]-ai;a[u]+=ar;b[u]+=ai;double next=wr*wr0-wi*wi0;wi=wr*wi0+wi*wr0;wr=next;}}}}
}
