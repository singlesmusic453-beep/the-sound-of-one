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
  final boolean enabled;final float[] db;final float preamp,bass,treble;final boolean limiter;
  Eq(boolean enabled,float[] db,float preamp){this(enabled,db,preamp,0,0,true);}
  Eq(boolean enabled,float[] db,float preamp,float bass,float treble,boolean limiter){this.enabled=enabled;this.db=db.clone();this.preamp=preamp;this.bass=bass;this.treble=treble;this.limiter=limiter;}
  static Eq flat(){return new Eq(false,new float[10],0);}
 }
 static final class Biquad {
  double b0=1,b1,b2,a1,a2,z1,z2;boolean enabled=false;
  void config(int rate,int hz,float db){enabled=hz<rate*.48f&&Math.abs(db)>=.01f;if(!enabled){b0=1;b1=b2=a1=a2=0;z1=z2=0;return;}double w=2*Math.PI*hz/rate,A=Math.pow(10,db/40),alpha=Math.sin(w)/(2*1.4),c=-2*Math.cos(w),a0=1+alpha/A;b0=(float)((1+alpha*A)/a0);b1=(float)(c/a0);b2=(float)((1-alpha*A)/a0);a1=(float)(c/a0);a2=(float)((1-alpha/A)/a0);}
  void shelf(int rate,int hz,float db,boolean high){enabled=Math.abs(db)>=.01f&&hz<rate*.48f;if(!enabled){b0=1;b1=b2=a1=a2=z1=z2=0;return;}double A=Math.pow(10,db/40),w=2*Math.PI*hz/rate,c=Math.cos(w),q=Math.sqrt(2*A)*Math.sin(w),a0;
 if(high){a0=(A+1)-(A-1)*c+q;b0=A*((A+1)+(A-1)*c+q)/a0;b1=-2*A*((A-1)+(A+1)*c)/a0;b2=A*((A+1)+(A-1)*c-q)/a0;a1=2*((A-1)-(A+1)*c)/a0;a2=((A+1)-(A-1)*c-q)/a0;}
 else{a0=(A+1)+(A-1)*c+q;b0=A*((A+1)-(A-1)*c+q)/a0;b1=2*A*((A-1)-(A+1)*c)/a0;b2=A*((A+1)-(A-1)*c-q)/a0;a1=-2*((A-1)+(A+1)*c)/a0;a2=((A+1)+(A-1)*c-q)/a0;}}
  float step(float x){if(!enabled)return x;double y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;if(Math.abs(z1)<1e-30)z1=0;if(Math.abs(z2)<1e-30)z2=0;if(!Double.isFinite(y)){z1=z2=0;return x;}return (float)y;}
  double response(double w){double c=Math.cos(w),si=Math.sin(w),c2=Math.cos(2*w),s2=Math.sin(2*w);double nr=b0+b1*c+b2*c2,ni=b1*si+b2*s2,dr=1+a1*c+a2*c2,di=a1*si+a2*s2;return 10*Math.log10(Math.max(1e-20,(nr*nr+ni*ni)/Math.max(1e-20,dr*dr+di*di)));}

 }
 static final class Delay {
  final float[] data; int head;float filter,low;
  Delay(int size){data=new float[Math.max(4,size)];}
  void clear(){Arrays.fill(data,0);head=0;filter=low=0;}
  float read(float n){if(!Float.isFinite(n))n=1;n=Math.max(1,Math.min(data.length-2,n));int offset=(int)n;float fraction=n-offset;int i=head-offset;if(i<0)i+=data.length;int j=i==0?data.length-1:i-1;return data[i]+(data[j]-data[i])*fraction;}
  void write(float x){data[head]=x;if(++head==data.length)head=0;}
  float allpass(float x,float n,float g){float d=read(n);float y=d-g*x;write(x+g*y);return y;}
 }
 final int rate,ch; final Delay[] pre,echo,early;final Delay[][] comb,ap;final Biquad[][] filters;
 final float[] lowState,highState,wet,x,processed;final float[] combTime=new float[6],feedback=new float[6],bassFb=new float[6];final int[] activeFilters=new int[12];int filterCount;float preSamples,early1,early2,early3,ap1,ap2,diffGain,delaySamples,echoFeedback;
 final int[] base={29,37,43,53,61,71};AudioFx.Settings config;Eq eq;int modCounter;float modulation,lowCoeff,highCoeff,dampCoeff,crossCoeff,bassFeedback,phase,phaseStep,wetMix,delayMix,echoMix,dryMix=1,preGain=1,eqGain=1,earlyMix,width;boolean eqActive;
 StudioDsp(int rate,int ch){this.rate=rate;this.ch=ch;pre=new Delay[ch];echo=new Delay[ch];early=new Delay[ch];comb=new Delay[ch][6];ap=new Delay[ch][2];filters=new Biquad[ch][12];lowState=new float[ch];highState=new float[ch];wet=new float[ch];x=new float[ch];processed=new float[ch];for(int c=0;c<ch;c++){pre[c]=new Delay(rate/3+4);echo[c]=new Delay(rate+4);early[c]=new Delay(rate/5+4);for(int i=0;i<6;i++)comb[c][i]=new Delay(rate/5+4);for(int i=0;i<2;i++)ap[c][i]=new Delay(rate/15+4);for(int i=0;i<12;i++)filters[c][i]=new Biquad();}set(AudioFx.Settings.neutral(1),Eq.flat());}
 void clearHistory(){for(int c=0;c<ch;c++){pre[c].clear();echo[c].clear();early[c].clear();for(Delay z:comb[c])z.clear();for(Delay z:ap[c])z.clear();for(Biquad z:filters[c])z.z1=z.z2=0;}Arrays.fill(lowState,0);Arrays.fill(highState,0);Arrays.fill(wet,0);Arrays.fill(x,0);Arrays.fill(processed,0);phase=modulation=0;modCounter=0;wetMix=delayMix=echoMix=0;dryMix=config.room.dry/100f;preGain=eqGain;}
 float coeff(float hz){return (float)(1-Math.exp(-2*Math.PI*Math.max(10,Math.min(rate*.45,hz))/rate));}
 void set(AudioFx.Settings s,Eq e){if(config!=s){AudioFx.Settings old=config;boolean wasWet=old!=null&&old.wet();config=s;if(wasWet&&!s.wet()){clearHistory();}else if(old!=null){if(old.reverb>0&&s.reverb==0){wetMix=0;for(int c=0;c<ch;c++){pre[c].clear();early[c].clear();for(Delay z:comb[c])z.clear();for(Delay z:ap[c])z.clear();lowState[c]=highState[c]=0;}}if((old.delay>0||old.echo>0)&&s.delay==0&&s.echo==0){delayMix=echoMix=0;for(Delay z:echo)z.clear();}}Room r=s.room;lowCoeff=coeff(r.low);highCoeff=coeff(r.high);dampCoeff=coeff(1500+(100-r.damp)*135);crossCoeff=coeff(r.cross);float roomScale=.45f+r.size*.014f;for(int i=0;i<6;i++){combTime[i]=rate*base[i]*roomScale/1000f;feedback[i]=(float)Math.min(.965,Math.pow(10,-3*(combTime[i]/rate)/Math.max(.15,r.decay/100.0)));}bassFeedback=(r.bass-100)*.0018f;for(int i=0;i<6;i++)bassFb[i]=Math.max(-.2f,Math.min(.985f-feedback[i],bassFeedback));preSamples=rate*r.pre/1000f;early1=rate*(.008f+.0002f*r.size);early2=rate*(.021f+.0003f*r.size);early3=rate*(.037f+.0004f*r.size);ap1=rate*.004f;ap2=rate*.011f;diffGain=r.diff*.0065f;delaySamples=rate*s.delayMs/1000f;echoFeedback=s.echo*.0055f;phaseStep=(float)(2*Math.PI*(.1+r.modSpeed*.019)/rate);earlyMix=r.early*.0035f;width=r.width/100f;}
 if(eq!=e){eq=e;for(int c=0;c<ch;c++){for(int i=0;i<10;i++)filters[c][i].config(rate,FREQ[i],e.enabled?e.db[i]:0);filters[c][10].shelf(rate,100,e.enabled?e.bass:0,false);filters[c][11].shelf(rate,6500,e.enabled?e.treble:0,true);}filterCount=0;for(int i=0;i<12;i++)if(filters[0][i].enabled)activeFilters[filterCount++]=i;eqActive=e.enabled;eqGain=(float)Math.pow(10,(e.enabled?e.preamp:0)/20f);}}
 static double response(Eq e,int rate,double hz){if(!e.enabled)return 0;double w=2*Math.PI*hz/rate,sum=e.preamp;Biquad b=new Biquad();for(int i=0;i<10;i++){b.config(rate,FREQ[i],e.db[i]);sum+=b.response(w);}b.shelf(rate,100,e.bass,false);sum+=b.response(w);b.shelf(rate,6500,e.treble,true);return sum+b.response(w);}
 static short pcm(float y){if(!Float.isFinite(y))return 0;if(y>1)y=1;if(y< -1)y=-1;return (short)Math.max(-32768,Math.min(32767,Math.round(y*32768)));}
 static float limit(float y){float a=Math.abs(y);if(a<=.96f)return y;return Math.copySign(.96f+.04f*(1f-1f/(1f+(a-.96f)*25f)),y);}
 boolean bypass(){return config!=null&&!config.wet()&&!eqActive&&config.room.dry==100&&wetMix<.0001f&&delayMix<.0001f&&echoMix<.0001f&&Math.abs(dryMix-1)<.0001f&&Math.abs(preGain-1)<.0001f;}
 void process(short[] frame){AudioFx.Settings s=config;Room r=s.room;wetMix+=(s.reverb/100f-wetMix)*.003f;delayMix+=(s.delay*.007f-delayMix)*.003f;echoMix+=(s.echo*.006f-echoMix)*.003f;dryMix+=(r.dry/100f-dryMix)*.003f;preGain+=(eqGain-preGain)*.002f;boolean roomActive=s.reverb>0||wetMix>.0001f,echoActive=s.delay>0||s.echo>0||delayMix>.0001f||echoMix>.0001f;if(roomActive&&(modCounter++&31)==0){modulation=(float)Math.sin(phase)*r.mod*.000025f*rate;phase+=phaseStep*32;if(phase>6.2831853f)phase-=6.2831853f;}
 boolean transparent=!roomActive&&!echoActive&&!eqActive&&Math.abs(preGain-1)<.0001f&&Math.abs(dryMix-1)<.0001f&&r.dry==100;
 if(transparent){dryMix=1;return;}
 for(int c=0;c<ch;c++){float v=frame[c]/32768f;if(eqActive)for(int i=0;i<filterCount;i++)v=filters[c][activeFilters[i]].step(v);v*=preGain;x[c]=v;float rev=0,er=0,d=0;
 if(roomActive){lowState[c]+=lowCoeff*(v-lowState[c]);float h=v-lowState[c];highState[c]+=highCoeff*(h-highState[c]);float input=highState[c];float pd=r.pre==0?input:pre[c].read(preSamples);pre[c].write(input);er=.55f*early[c].read(early1)+.3f*early[c].read(early2)+.15f*early[c].read(early3);early[c].write(pd);
 float z=ap[c][0].allpass(pd,ap1+c*rate*.001f,diffGain);z=ap[c][1].allpass(z,ap2+c*rate*.002f,diffGain);
 for(int i=0;i<6;i++){Delay l=comb[c][i];float t=combTime[i]+c*rate*.0023f+modulation*((i&1)==0?1:-1);float sample=l.read(t);l.filter+=dampCoeff*(sample-l.filter);l.low+=crossCoeff*(l.filter-l.low);float fb=feedback[i]*l.filter+bassFb[i]*l.low;fb=Math.max(-2,Math.min(2,fb));l.write(Math.max(-3,Math.min(3,z*.35f+fb)));rev+=sample;}rev*=.48f;}
 if(echoActive){d=echo[c].read(delaySamples);echo[c].write(Math.max(-2,Math.min(2,v+d*echoFeedback)));}
 wet[c]=rev+er*earlyMix;processed[c]=v*dryMix+d*(delayMix+echoMix);}
 for(int c=0;c<ch;c++){float w=wet[c];if(roomActive&&ch==2){float mid=(wet[0]+wet[1])*.5f;w=mid+(w-mid)*width;}float sum=processed[c]+wetMix*w;frame[c]=pcm(eq.limiter?limit(sum):sum);}
 }
}
