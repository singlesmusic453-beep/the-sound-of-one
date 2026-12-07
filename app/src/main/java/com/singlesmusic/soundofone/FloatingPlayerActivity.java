package com.singlesmusic.soundofone;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.drawable.Icon;
import android.os.*;
import android.util.Rational;
import android.widget.*;
import java.util.*;
public class FloatingPlayerActivity extends Activity {
 PlayerService service;boolean bound;TextView title,sub;final Handler h=new Handler(Looper.getMainLooper());
 final ServiceConnection connection=new ServiceConnection(){public void onServiceConnected(ComponentName n,IBinder b){service=((PlayerService.LocalBinder)b).service();bound=true;update();if(service.current()!=null){try{enterPictureInPictureMode(params());}catch(Exception e){finish();}}else finish();}public void onServiceDisconnected(ComponentName n){service=null;bound=false;finish();}};
 RemoteAction action(String command,int icon,String label,int id){PendingIntent p=PendingIntent.getService(this,id,new Intent(this,PlayerService.class).setAction(command),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);return new RemoteAction(Icon.createWithResource(this,icon),label,label,p);}
 PictureInPictureParams params(){return new PictureInPictureParams.Builder().setAspectRatio(new Rational(16,9)).setActions(Arrays.asList(action("previous",android.R.drawable.ic_media_previous,"Previous",81),action("toggle",service!=null&&service.wantsPlay?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,"Play / Pause",82),action("next",android.R.drawable.ic_media_next,"Next",83))).build();}
 public void onCreate(Bundle b){super.onCreate(b);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setGravity(17);l.setPadding(12,12,12,12);l.setBackgroundColor(0xff0b101b);title=new TextView(this);title.setTextColor(0xffa9f7d2);title.setTextSize(18);title.setGravity(17);title.setMaxLines(2);sub=new TextView(this);sub.setTextColor(Color.WHITE);sub.setGravity(17);l.addView(title);l.addView(sub);setContentView(l);bindService(new Intent(this,PlayerService.class),connection,BIND_AUTO_CREATE);h.post(tick);}
 void update(){if(service==null||service.current()==null)return;title.setText(service.current().title);sub.setText(service.current().artist+" • "+(service.wantsPlay?"Playing":"Paused"));if(isInPictureInPictureMode())setPictureInPictureParams(params());}
 final Runnable tick=new Runnable(){public void run(){update();h.postDelayed(this,850);}};
 public void onDestroy(){h.removeCallbacksAndMessages(null);if(bound)unbindService(connection);super.onDestroy();}
}
