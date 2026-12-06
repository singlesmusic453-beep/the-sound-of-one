package com.singlesmusic.soundofone;
import androidx.media3.common.C;
import androidx.media3.common.audio.BaseAudioProcessor;
import androidx.media3.common.util.UnstableApi;
import java.nio.*;
@UnstableApi final class LiveFx extends BaseAudioProcessor {
 volatile AudioFx.Settings settings=AudioFx.Settings.neutral(1f);volatile StudioDsp.Eq eq=StudioDsp.Eq.flat();volatile float level=0;volatile float[] waveform=new float[48];
 private StudioDsp dsp;private short[] frame;private int channels,n,at;private float peak;private final float[] meter=new float[48];
 @Override protected AudioFormat onConfigure(AudioFormat f)throws UnhandledAudioFormatException{if(f.encoding!=C.ENCODING_PCM_16BIT)throw new UnhandledAudioFormatException(f);return f;}
 @Override protected void onFlush(){channels=inputAudioFormat.channelCount;int rate=inputAudioFormat.sampleRate;if(rate<=0||channels<=0)return;dsp=new StudioDsp(rate,channels);frame=new short[channels];n=at=0;peak=0;java.util.Arrays.fill(meter,0);waveform=meter.clone();}
 @Override protected void onReset(){dsp=null;frame=null;level=0;}
 @Override public void queueInput(ByteBuffer input){ByteBuffer out=replaceOutputBuffer(input.remaining()).order(ByteOrder.nativeOrder());input.order(ByteOrder.nativeOrder());if(dsp==null){out.put(input);out.flip();return;}dsp.set(settings,eq);int interval=Math.max(1,inputAudioFormat.sampleRate/40);
 while(input.remaining()>=channels*2){for(int c=0;c<channels;c++)frame[c]=input.getShort();dsp.process(frame);for(short v:frame){out.putShort(v);peak=Math.max(peak,Math.abs(v/32768f));}if(++n>=interval){n=0;meter[at]=peak;at=(at+1)%meter.length;level=peak;peak=0;float[] ordered=new float[meter.length];for(int j=0;j<meter.length;j++)ordered[j]=meter[(at+j)%meter.length];waveform=ordered;}}
 while(input.hasRemaining())out.put(input.get());out.flip();}
}
