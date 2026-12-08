package com.singlesmusic.soundofone;
import androidx.media3.common.C;
import androidx.media3.common.audio.BaseAudioProcessor;
import androidx.media3.common.util.UnstableApi;
import java.nio.*;
@UnstableApi final class LiveFx extends BaseAudioProcessor {
 volatile AudioFx.Settings settings=AudioFx.Settings.neutral(1f);volatile StudioDsp.Eq eq=StudioDsp.Eq.flat();volatile int sampleRate=48000;volatile String fault="";volatile float level=0;volatile float[] waveform=new float[48];
 volatile boolean meterEnabled=false;volatile SoundLab.Mix mix=SoundLab.Mix.normal();private SoundLab lab;private StudioDsp dsp;private short[] frame,original;private int channels,n,at;private float peak;private final float[][] history={new float[48],new float[48]};private int historyIndex;private final float[] meter=new float[48];
 @Override protected AudioFormat onConfigure(AudioFormat f)throws UnhandledAudioFormatException{if(f.encoding!=C.ENCODING_PCM_16BIT)throw new UnhandledAudioFormatException(f);return f;}
 @Override protected void onFlush(){channels=inputAudioFormat.channelCount;int rate=inputAudioFormat.sampleRate;if(rate<=0||channels<=0)return;sampleRate=rate;if(dsp==null||dsp.rate!=rate||dsp.ch!=channels){dsp=new StudioDsp(rate,channels);frame=new short[channels];original=new short[channels];}else dsp.clearHistory();lab=new SoundLab(rate);fault="";n=at=0;peak=0;java.util.Arrays.fill(meter,0);waveform=meter.clone();}
 @Override protected void onReset(){dsp=null;lab=null;frame=null;level=0;}
 @Override public void queueInput(ByteBuffer input){ByteBuffer out=replaceOutputBuffer(input.remaining()).order(ByteOrder.nativeOrder());input.order(ByteOrder.nativeOrder());if(dsp==null){out.put(input);out.flip();return;}try{dsp.set(settings,eq);}catch(RuntimeException e){fault=e.toString();dsp=null;out.put(input);out.flip();return;}int interval=Math.max(1,inputAudioFormat.sampleRate/25);SoundLab.Mix activeMix=mix;boolean meterOn=meterEnabled;boolean useLab=lab!=null&&!lab.bypass(activeMix),useDsp=!dsp.bypass();if(!meterOn&&!useLab&&!useDsp){out.put(input);out.flip();return;}
 while(input.remaining()>=channels*2){for(int c=0;c<channels;c++)frame[c]=input.getShort();if(dsp!=null){System.arraycopy(frame,0,original,0,channels);try{if(useLab)lab.process(frame,activeMix);if(useDsp)dsp.process(frame);}catch(RuntimeException e){fault=e.toString();dsp=null;System.arraycopy(original,0,frame,0,channels);}}for(short v:frame){out.putShort(v);if(meterOn)peak=Math.max(peak,Math.abs(v/32768f));}if(meterOn&&++n>=interval){n=0;meter[at]=peak;at=(at+1)%meter.length;level=peak;peak=0;float[] ordered=history[historyIndex^=1];for(int j=0;j<meter.length;j++)ordered[j]=meter[(at+j)%meter.length];waveform=ordered;}}
 while(input.hasRemaining())out.put(input.get());out.flip();}
}
