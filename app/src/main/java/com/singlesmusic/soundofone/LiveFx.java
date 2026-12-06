package com.singlesmusic.soundofone;
import androidx.media3.common.C;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.audio.BaseAudioProcessor;
import androidx.media3.common.util.UnstableApi;
import java.nio.*;
import java.util.Arrays;

/** Continuous PCM processing. UI changes publish immutable parameters, not whole-track renders. */
@UnstableApi final class LiveFx extends BaseAudioProcessor {
 volatile AudioFx.Settings settings=AudioFx.Settings.neutral(1f);
 private float[][] history; private AudioFx.Line[][] room; private float[] feedback;
 private int rate,channels,head,capacity; private float rw,dw,ew,delaySamples;
 @Override protected AudioFormat onConfigure(AudioFormat format)throws UnhandledAudioFormatException{
  if(format.encoding!=C.ENCODING_PCM_16BIT)throw new UnhandledAudioFormatException(format);
  return format;
 }
 @Override protected void onFlush(){rate=inputAudioFormat.sampleRate;channels=inputAudioFormat.channelCount;if(rate<=0||channels<=0)return;capacity=Math.max(2,(int)(rate*.85)+2);history=new float[channels][capacity];room=new AudioFx.Line[channels][4];feedback=new float[channels];int[] ms={29,37,43,53};for(int c=0;c<channels;c++)for(int j=0;j<4;j++)room[c][j]=new AudioFx.Line(rate*(ms[j]+c*3)/1000);head=0;rw=dw=ew=0;delaySamples=rate*settings.delayMs/1000f;}
 @Override protected void onReset(){history=null;room=null;feedback=null;}
 private float read(float[] h,float samples){float at=head-Math.max(1,Math.min(capacity-2,samples));if(at<0)at+=capacity;int i=(int)at;float f=at-i;return h[i]*(1-f)+h[(i+1)%capacity]*f;}
 @Override public void queueInput(ByteBuffer input){ByteBuffer out=replaceOutputBuffer(input.remaining()).order(ByteOrder.nativeOrder());input.order(ByteOrder.nativeOrder());
 if(history==null){out.put(input);out.flip();return;}AudioFx.Settings s=settings;float targetR=s.reverb*.0055f,targetD=s.delay*.006f,targetE=s.echo*.005f,targetTime=rate*s.delayMs/1000f;
 while(input.remaining()>=channels*2){rw+=(targetR-rw)*.003f;dw+=(targetD-dw)*.003f;ew+=(targetE-ew)*.003f;delaySamples+=(targetTime-delaySamples)*.001f;for(int c=0;c<channels;c++){float x=input.getShort()/32768f;float d=read(history[c],delaySamples),e=feedback[c];feedback[c]=.48f*e+.52f*d;history[c][head]=Math.max(-2f,Math.min(2f,x+ew*.7f*e));float r=0;for(AudioFx.Line l:room[c])r+=l.step(x,.73f,.28f);r*=.25f;float y=(x+rw*r+dw*d+ew*e)/(1+rw*1.3f+dw+ew*1.5f);out.putShort((short)Math.max(-32768,Math.min(32767,Math.round(y*32768))));}if(++head==capacity)head=0;}while(input.hasRemaining())out.put(input.get());out.flip();}
}
