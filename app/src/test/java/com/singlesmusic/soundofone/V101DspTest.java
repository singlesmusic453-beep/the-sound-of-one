package com.singlesmusic.soundofone;
import org.junit.Test;
import static org.junit.Assert.*;
public class V101DspTest {
 @Test public void delayDoesNotRunRoom(){StudioDsp d=new StudioDsp(44100,2);d.set(new AudioFx.Settings(0,50,20,300,0,1f),StudioDsp.Eq.flat());short[] f={12000,12000};for(int i=0;i<10000;i++){d.process(f);f[0]=f[1]=0;}assertEquals(0,d.pre[0].head);assertEquals(0,d.comb[0][0].head);assertTrue(d.echo[0].head>0);}
 @Test public void roomDoesNotRunDelay(){StudioDsp d=new StudioDsp(44100,2);d.set(new AudioFx.Settings(50,0,0,300,0,1f),StudioDsp.Eq.flat());short[] f={12000,12000};for(int i=0;i<10000;i++){d.process(f);f[0]=f[1]=0;}assertEquals(0,d.echo[0].head);assertTrue(d.comb[0][0].head>0);}
 @Test public void neutralEventuallyBypasses(){StudioDsp d=new StudioDsp(48000,2);short[] f={1000,-1000};for(int i=0;i<5000;i++){f[0]=1000;f[1]=-1000;d.process(f);}assertTrue(d.bypass());assertEquals(1000,f[0]);assertEquals(-1000,f[1]);}
 @Test public void inactiveEqBandsSkipped(){float[] db=new float[10];db[4]=4;StudioDsp d=new StudioDsp(48000,2);d.set(AudioFx.Settings.neutral(1),new StudioDsp.Eq(true,db,0));assertEquals(1,d.filterCount);}
}
