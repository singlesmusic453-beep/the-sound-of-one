package com.singlesmusic.soundofone;
import org.junit.Test;
import static org.junit.Assert.*;
public class V9AudioTest {
 @Test public void normalLabIsTransparent(){SoundLab lab=new SoundLab(48000);short[] f={23001,-12500};lab.process(f,SoundLab.Mix.normal());assertEquals(23001,f[0]);assertEquals(-12500,f[1]);}
 @Test public void sidesRejectIdenticalStereo(){SoundLab lab=new SoundLab(48000);short[] f=new short[2];for(int i=0;i<5000;i++){f[0]=f[1]=12000;lab.process(f,new SoundLab.Mix(0,100,100));}assertEquals(0,f[0],2);assertEquals(0,f[1],2);}
 @Test public void centerRejectsOppositeStereo(){SoundLab lab=new SoundLab(48000);short[] f=new short[2];for(int i=0;i<5000;i++){f[0]=12000;f[1]=-12000;lab.process(f,new SoundLab.Mix(100,0,100));}assertEquals(0,f[0],2);assertEquals(0,f[1],2);}
 @Test public void fftFindsTone(){double[] a=new double[1024],b=new double[1024];for(int i=0;i<a.length;i++)a[i]=Math.sin(2*Math.PI*i*32/a.length);SoundInspector.fft(a,b);int best=1;for(int i=2;i<512;i++)if(Math.hypot(a[i],b[i])>Math.hypot(a[best],b[best]))best=i;assertEquals(32,best);}
 @Test public void loudnessGateExcludesSilence(){java.util.ArrayList<Double> x=new java.util.ArrayList<>();x.add(0.01);x.add(0.0);assertEquals(-20.691,SoundInspector.gated(x),.001);}
}
