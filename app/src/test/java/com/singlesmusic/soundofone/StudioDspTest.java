package com.singlesmusic.soundofone;
import org.junit.Test;
import static org.junit.Assert.*;
public class StudioDspTest {
 @Test public void flatIsTransparent(){StudioDsp d=new StudioDsp(48000,2);short[] s={12345,-23456};d.process(s);assertEquals(12345,s[0]);assertEquals(-23456,s[1]);}
 @Test public void responseMatchesCenter(){float[] gains=new float[10];gains[5]=6;StudioDsp.Eq e=new StudioDsp.Eq(true,gains,-2,0,0,false);assertEquals(4,StudioDsp.response(e,48000,1000),.01);}
 @Test public void impulseAndParameterChangesRemainBounded(){for(int rate:new int[]{44100,48000,96000}){StudioDsp d=new StudioDsp(rate,2);StudioDsp.Eq flat=StudioDsp.Eq.flat();short[] sample=new short[2];long sum=0;for(int i=0;i<rate*2;i++){if(i%4096==0){int n=(i/4096)%101;d.set(new AudioFx.Settings(70,25,40,100+n*7,0,1,new StudioDsp.Room(n*2,n,100,30,80,12000,70,150,100,100,40,170,350,900)),flat);}sample[0]=(short)(i==0?20000:0);sample[1]=sample[0];d.process(sample);if(i>rate/50)sum+=Math.abs((int)sample[0]);}assertTrue(sum>0);}}
 @Test public void delayWrapSafe(){StudioDsp.Delay d=new StudioDsp.Delay(65536);for(int i=0;i<200000;i++){float n=(i%65533)+.9999f;assertTrue(Float.isFinite(d.read(n)));d.write(i%10);}}
}
