package com.singlesmusic.soundofone;
/** Stereo matrix tools, not instrument or AI stem separation. */
final class SoundLab {
 static final class Mix {final int center,sides,bass;Mix(int c,int s,int b){center=Math.max(0,Math.min(100,c));sides=Math.max(0,Math.min(100,s));bass=Math.max(0,Math.min(100,b));}boolean neutral(){return center==100&&sides==100&&bass==100;}static Mix normal(){return new Mix(100,100,100);}}
 final float coeff;float leftLow,rightLow,center=1,sides=1,bass=1;
 SoundLab(int rate){coeff=(float)(1-Math.exp(-2*Math.PI*180/rate));}
 boolean bypass(Mix m){return m.neutral()&&Math.abs(center-1)+Math.abs(sides-1)+Math.abs(bass-1)<.0001f;}
 void process(short[] frame,Mix m){if(frame.length<1)return;center+=(m.center/100f-center)*.006f;sides+=(m.sides/100f-sides)*.006f;bass+=(m.bass/100f-bass)*.006f;float l=frame[0]/32768f,r=frame.length==2?frame[1]/32768f:l;leftLow+=coeff*(l-leftLow);rightLow+=coeff*(r-rightLow);if(m.neutral()&&Math.abs(center-1)+Math.abs(sides-1)+Math.abs(bass-1)<.0001f)return;l+=(bass-1)*leftLow;r+=(bass-1)*rightLow;if(frame.length==2){float mid=(l+r)*.5f*center,side=(l-r)*.5f*sides;frame[0]=StudioDsp.pcm(mid+side);frame[1]=StudioDsp.pcm(mid-side);}else if(frame.length==1)frame[0]=StudioDsp.pcm(l);}
}
