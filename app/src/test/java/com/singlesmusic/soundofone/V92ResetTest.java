package com.singlesmusic.soundofone;
import org.junit.Test;
import static org.junit.Assert.*;
public class V92ResetTest {
 @Test public void resetRemovesWetHistory(){StudioDsp d=new StudioDsp(48000,2);d.set(new AudioFx.Settings(90,30,50,300,0,1f),StudioDsp.Eq.flat());short[] f=new short[2];for(int i=0;i<48000;i++){f[0]=f[1]=(short)(i==0?20000:0);d.process(f);}d.set(AudioFx.Settings.neutral(1f),StudioDsp.Eq.flat());f[0]=12345;f[1]=-12345;d.process(f);assertEquals(12345,f[0]);assertEquals(-12345,f[1]);}
 @Test public void reusableHistoryClearsTail(){StudioDsp d=new StudioDsp(44100,2);AudioFx.Settings wet=new AudioFx.Settings(100,0,80,300,0,1f);d.set(wet,StudioDsp.Eq.flat());short[] f={16000,16000};d.process(f);d.clearHistory();for(int i=0;i<44100;i++){f[0]=f[1]=0;d.process(f);assertEquals(0,f[0]);assertEquals(0,f[1]);}}
}
