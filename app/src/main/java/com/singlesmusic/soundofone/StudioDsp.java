package com.singlesmusic.soundofone;
import java.util.Arrays;

/** Original, shared streaming DSP. All controls operate on PCM, independent of Android audio effects. */
final class StudioDsp {
 static final int[] FREQ={31,62,125,250,500,1000,2000,4000,8000,16000};
 static final class Room {
  final int pre,size,diff,damp,low,high,early,width,dry,mod,modSpeed,bass,cross,decay;
  Room(int pre,int size,int diff,int damp,int low,int high,int early,int width,int dry,int mod,int modSpeed,int bass,int cross,int decay){this.pre=pre;this.size=size;this.diff=diff;this.damp=damp;this.low=low;this.high=high;this.early=early;this.width=width;this.dry=dry;this.mod=mod;this.modSpeed=modSpeed;this.bass=bass;this.cross=cross;this.decay=decay;}
  static Room defaults(){return new Room(20,55,75,45,100,12000,25,100,100,12,40,100,350,220);}
 }
 static final class Eq {
  final boolean enabled;final float[] db;final float preamp;
  Eq(boolean enabled,float[] db,float preamp){this.enabled=enabled;this.db=db.clone();this.preamp=preamp;}
  static Eq flat(){return new Eq(false,new float[10],0);}
 }
 static final class Biquad {
  float b0=1,b1,b2,a1,a2,z1,z2;
  void config(int rate,int hz,float db){if(hz>=rate*.48f||Math.abs(db)<.01f){b0=1;b1=b2=a1=a2=0;z1=z2=0;return;}double w=2*Math.PI*hz/rate,A=Math.pow(10,db/40),alpha=Math.sin(w)/(2*1.4),c=-2*Math.cos(w),a0=1+alpha/A;b0=(float)((1+alpha*A)/a0);b1=(float)(c/a0);b2=(float)((1-alpha*A)/a0);a1=(float)(c/a0);a2=(float)((1-alpha/A)/a0);}
  float step(float x){float y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;return y;}
 }
 static final class Delay {
  final float[] data; int head;float filter,low;
  Delay(int size){data=new float[Math.max(4,size)];}
  float read(float n){float p=head-Math.max(1,Math.min(data.length-2,n));if(p<0)p+=data.length;int i=(int)p;float f=p-i;return data[i]*(1-f)+data[(i+1)%data.length]*f;}
  void write(float x){data[head]=x;if(++head==data.length)head=0;}
  float allpass(float x,float n,float g){float d=read(n);float y=d-g*x;write(x+g*y);return y;}
 }
 final int rate,ch; final Delay[] pre,echo,early;final Delay[][] comb,ap;final Biquad[][] filters;
 final float[] lowState,highState,wet,x,processed;final float[] combTime=new float[6],feedback=new float[6];
 final int[] base={29,37,43,53,61,71};AudioFx.Settings config;Eq eq;float lowCoeff,highCoeff,dampCoeff,crossCoeff,bassFeedback,phase,phaseStep,wetMix,delayMix,echoMix,dryMix,preGain=1,eqGain=1,earlyMix,width;boolean eqActive;
 StudioDsp(int rate,int ch){this.rate=rate;this.ch=ch;pre=new Delay[ch];echo=new Delay[ch];early=new Delay[ch];comb=new Delay[ch][6];ap=new Delay[ch][2];filters=new Biquad[ch][10];lowState=new float[ch];highState=new float[ch];wet=new float[ch];x=new float[ch];processed=new float[ch];for(int c=0;c<ch;c++){pre[c]=new Delay(rate/3+4);echo[c]=new Delay(rate+4);early[c]=new Delay(rate/5+4);for(int i=0;i<6;i++)comb[c][i]=new Delay(rate/5+4);for(int i=0;i<2;i++)ap[c][i]=new Delay(rate/15+4);for(int i=0;i<10;i++)filters[c][i]=new Biquad();}set(AudioFx.Settings.neutral(1),Eq.flat());}
 float coeff(float hz){return (float)(1-Math.exp(-2*Math.PI*Math.max(10,Math.min(rate*.45,hz))/rate));}
 void set(AudioFx.Settings s,Eq e){if(config!=s){config=s;Room r=s.room;lowCoeff=coeff(r.low);highCoeff=coeff(r.high);dampCoeff=coeff(1500+(100-r.damp)*135);crossCoeff=coeff(r.cross);float roomScale=.45f+r.size*.014f;for(int i=0;i<6;i++){combTime[i]=rate*base[i]*roomScale/1000f;feedback[i]=(float)Math.min(.965,Math.pow(10,-3*(combTime[i]/rate)/Math.max(.15,r.decay/100.0)));}bassFeedback=(r.bass-100)*.0018f;phaseStep=(float)(2*Math.PI*(.1+r.modSpeed*.019)/rate);earlyMix=r.early*.0035f;width=r.width/100f;}
 if(eq!=e){eq=e;float max=0;for(int i=0;i<10;i++){float db=e.enabled?e.db[i]:0;max=Math.max(max,db);for(int c=0;c<ch;c++)filters[c][i].config(rate,FREQ[i],db);}eqActive=e.enabled;eqGain=(float)Math.pow(10,(e.enabled?e.preamp-Math.max(0,max)*.7f:0)/20f);}}
 static short pcm(float y){if(y>1)y=1;if(y< -1)y=-1;return (short)Math.max(-32768,Math.min(32767,Math.round(y*32768)));}
 static float limit(float y){float a=Math.abs(y);if(a<=.96f)return y;return Math.copySign(.96f+.04f*(1f-1f/(1f+(a-.96f)*25f)),y);}
 void process(short[] frame){AudioFx.Settings s=config;Room r=s.room;wetMix+=(s.reverb/100f-wetMix)*.003f;delayMix+=(s.delay*.007f-delayMix)*.003f;echoMix+=(s.echo*.006f-echoMix)*.003f;dryMix+=(r.dry/100f-dryMix)*.003f;preGain+=(eqGain-preGain)*.002f;float modulation=(float)Math.sin(phase)*r.mod*.000025f*rate;phase+=phaseStep;if(phase>6.2831853f)phase-=6.2831853f;
 boolean active=s.wet()||wetMix>.0001f||delayMix>.0001f||echoMix>.0001f;boolean transparent=!active&&!eqActive&&Math.abs(preGain-1)<.0001f&&r.dry==100;
 if(transparent){dryMix=1;return;}
 for(int c=0;c<ch;c++){float v=frame[c]/32768f;if(eqActive)for(int i=0;i<10;i++)v=filters[c][i].step(v);v*=preGain;x[c]=v;float rev=0,er=0,d=0;
 if(active){lowState[c]+=lowCoeff*(v-lowState[c]);float h=v-lowState[c];highState[c]+=highCoeff*(h-highState[c]);float input=highState[c];float pd=r.pre==0?input:pre[c].read(rate*r.pre/1000f);pre[c].write(input);er=.55f*early[c].read(rate*(.008f+.0002f*r.size))+.3f*early[c].read(rate*(.021f+.0003f*r.size))+.15f*early[c].read(rate*(.037f+.0004f*r.size));early[c].write(pd);
 float g=r.diff*.0065f;float z=ap[c][0].allpass(pd,rate*(.004f+c*.001f),g);z=ap[c][1].allpass(z,rate*(.011f+c*.002f),g);
 for(int i=0;i<6;i++){Delay l=comb[c][i];float t=combTime[i]+c*rate*.0023f+modulation*((i&1)==0?1:-1);float sample=l.read(t);l.filter+=dampCoeff*(sample-l.filter);l.low+=crossCoeff*(l.filter-l.low);float fb=feedback[i]*l.filter+bassFeedback*l.low;fb=Math.max(-2,Math.min(2,fb));l.write(Math.max(-3,Math.min(3,z*.35f+fb)));rev+=sample;}rev*=.48f;
 d=echo[c].read(rate*s.delayMs/1000f);echo[c].write(Math.max(-2,Math.min(2,v+d*(s.echo*.0055f))));}
 wet[c]=rev+er*earlyMix;processed[c]=v*dryMix+d*(delayMix+echoMix);}
 for(int c=0;c<ch;c++){float w=wet[c];if(ch==2){float mid=(wet[0]+wet[1])*.5f;w=mid+(w-mid)*width;}frame[c]=pcm(limit(processed[c]+wetMix*w));}
 }
}
