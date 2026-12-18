package com.linencheck.app;
import android.content.*;
import android.graphics.*;
import android.hardware.*;
import android.view.*;
import android.widget.*;
import android.animation.ValueAnimator;
final class MeterMotionView extends FrameLayout implements SensorEventListener {
 final MainActivity a;final String type;final SensorManager manager;final Sensor sensor;final Paint paint=new Paint(3);float tilt=0,phase=0;boolean registered;
 MeterMotionView(MainActivity a,String type,ImageView image){super(a);this.a=a;this.type=type;manager=(SensorManager)a.getSystemService(Context.SENSOR_SERVICE);sensor=manager==null?null:manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);setBackground(a.bg(0xffe6edf7,14));setClipToOutline(true);addView(image,new FrameLayout.LayoutParams(-1,-1));setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
 boolean enabled(){return a.getSharedPreferences("settings_v3",0).getBoolean("motion",true)&&ValueAnimator.areAnimatorsEnabled();}
 void sync(){boolean want=isAttachedToWindow()&&getWindowVisibility()==VISIBLE&&isShown()&&enabled()&&sensor!=null;if(want&&!registered)registered=manager.registerListener(this,sensor,SensorManager.SENSOR_DELAY_UI);else if(!want&&registered){manager.unregisterListener(this);registered=false;tilt=0;invalidate();}}
 @Override protected void onAttachedToWindow(){super.onAttachedToWindow();sync();}
 @Override protected void onDetachedFromWindow(){if(registered){manager.unregisterListener(this);registered=false;}super.onDetachedFromWindow();}
 @Override protected void onWindowVisibilityChanged(int v){super.onWindowVisibilityChanged(v);sync();}
 @Override protected void onVisibilityChanged(View v,int vis){super.onVisibilityChanged(v,vis);if(a!=null)sync();}
 public void onAccuracyChanged(Sensor s,int accuracy){}
 public void onSensorChanged(SensorEvent event){if(!enabled()){sync();return;}float desired=Math.max(-1,Math.min(1,event.values[0]/7f));float delta=desired-tilt;tilt+=delta*.16f;if(Math.abs(delta)>.012f){phase+=Math.abs(delta)*.15f;postInvalidateOnAnimation();}}
 @Override protected void dispatchDraw(Canvas canvas){super.dispatchDraw(canvas);if(!enabled())return;float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;boolean water=type.equals("cold")||type.equals("hot");
 if(water){for(int layer=0;layer<2;layer++){Path p=new Path();p.moveTo(0,h);for(int i=0;i<=32;i++){float x=w*i/32f;float y=h*(.84f+layer*.065f)+tilt*(x-w*.5f)*.16f+(float)Math.sin(i*.27+phase+layer*1.6)*h*.038f;p.lineTo(x,y);}p.lineTo(w,h);p.close();paint.setColor(type.equals("cold")?(layer==0?0x9956b8eb:0xaa237ebc):(layer==0?0x99f4a668:0xaae06b43));canvas.drawPath(p,paint);}}
 else{paint.setColor(type.equals("electric")?0xccffd66d:0xccff955a);paint.setStrokeWidth(a.dp(2));paint.setStrokeCap(Paint.Cap.ROUND);for(int i=0;i<6;i++){float x=w*(.12f+.15f*i);float y=h*.86f+(float)Math.sin(i+phase)*h*.025f+tilt*h*.035f;canvas.drawLine(x,y,x+w*.055f,y-h*.043f,paint);}}
 }
}
