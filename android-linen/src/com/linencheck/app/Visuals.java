package com.linencheck.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

final class Visuals {
 static final int PLUM=0xffe6c47b, LILAC=0xff35332e, MINT=0xff30302d, TEAL=0xffe6c47b, PEACH=0xff382e28, RUST=0xffffa76e, SUN=0xff3b3426, BLUE=0xffe6c47b;
 static final int[] CATEGORY={0xffdfba70,0xffad946c,0xffe7a36f,0xffa7a5a2,0xffd7c6a5,0xffa9c5b7,0xff777d83};
 static GradientDrawable gradient(MainActivity a,int start,int end,int radius) {GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{start,end});d.setCornerRadius(a.dp(radius));return d;}
 static GradientDrawable surface(MainActivity a,int color,int stroke,int radius){GradientDrawable d=a.bg(color,radius);if(stroke!=0)d.setStroke(a.dp(1),stroke);return d;}
 static void ripple(MainActivity a,View v,android.graphics.drawable.Drawable background){v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55e6c47b),background,null));v.setClickable(true);v.setFocusable(true);}
 // Shared embossed controls. Rim, shadow and face are drawn inside bounds, so sizes never change on press.
 static void metalButton(MainActivity a,View v,boolean gold,int radius){applyMetal(a,v,gold,radius,false);}
 static void headerButton(MainActivity a,View v,int radius){applyMetal(a,v,true,radius,true);}
 private static void applyMetal(MainActivity a,View v,boolean gold,int radius,boolean graphite){
  StateListDrawable states=new StateListDrawable();
  states.addState(new int[]{android.R.attr.state_pressed},new MetalFace(a,gold,radius,true,graphite));
  states.addState(new int[]{android.R.attr.state_focused},new MetalFace(a,gold,radius,true,graphite));
  states.addState(new int[]{},new MetalFace(a,gold,radius,false,graphite));
  v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24f8d78e),states,null));keepColors(v);v.setClickable(true);v.setFocusable(true);
 }
 static final class MetalFace extends Drawable {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final float d,radius;final boolean gold,pressed,graphite;int opacity=255;ColorFilter filter;
  MetalFace(MainActivity a,boolean g,int r,boolean down,boolean dark){graphite=dark;d=a.getResources().getDisplayMetrics().density;radius=r*d;gold=g;pressed=down;}
  void solid(Canvas c,RectF r,float rad,int color){p.setShader(null);p.setColor(color);p.setAlpha(opacity);p.setColorFilter(filter);c.drawRoundRect(r,rad,rad,p);}
  void grad(Canvas c,RectF r,float rad,int[] colors,float[] at){p.setColor(0xffffffff);p.setAlpha(opacity);p.setColorFilter(filter);p.setShader(new LinearGradient(r.left,r.top,r.left,r.bottom,colors,at,Shader.TileMode.CLAMP));c.drawRoundRect(r,rad,rad,p);p.setShader(null);}
  @Override public void draw(Canvas c){Rect b=getBounds();if(b.width()<8*d||b.height()<8*d)return;float shift=pressed?d:0;
   RectF shadow=new RectF(b.left+d,b.top+2*d,b.right-d,b.bottom-d);solid(c,shadow,radius,0xff0c0d0e);
   RectF rim=new RectF(b.left+d,b.top+d+shift,b.right-d,b.bottom-3*d+shift);
   int[] metal=gold?new int[]{0xffffe4a0,0xffc28d3d,0xff8a5a20,0xffedc477,0xff9b6829}:new int[]{0xffd0d2d3,0xff777b7e,0xff45494b,0xff9c9fa0,0xff515356};
   grad(c,rim,radius,metal,new float[]{0f,.23f,.58f,.88f,1f});
   RectF inner=new RectF(rim);inner.inset(2*d,2*d);
   solid(c,inner,Math.max(d,radius-2*d),gold?0xff73501f:0xff535759);
   inner.inset(.8f*d,.8f*d);
   int[] face=pressed?(gold?new int[]{0xff554221,0xff3d2e16,0xff201a11}:new int[]{0xff4b4d50,0xff313336,0xff202123}):(gold?new int[]{0xff40311e,0xff211d18,0xff302518}:new int[]{0xff414345,0xff232526,0xff1a1b1d});
   if(graphite)face=pressed?new int[]{0xff303135,0xff1d1e20,0xff111213}:new int[]{0xff343537,0xff171819,0xff111213};
   grad(c,inner,Math.max(d,radius-3*d),face,new float[]{0f,.48f,1f});
  }
  @Override public void setAlpha(int a){opacity=a;invalidateSelf();}
  @Override public void setColorFilter(ColorFilter f){filter=f;invalidateSelf();}
  @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
  @Override public void getOutline(Outline o){Rect b=getBounds();if(!b.isEmpty())o.setRoundRect(b,radius);}
 }
 static LinearLayout row(MainActivity a){LinearLayout r=new LinearLayout(a);r.setOrientation(LinearLayout.HORIZONTAL);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
 static void weight(MainActivity a,LinearLayout row,View v,int gap){boolean vertical=a.getResources().getConfiguration().screenWidthDp<360||a.getResources().getConfiguration().fontScale>1.2f;if(vertical)row.setOrientation(LinearLayout.VERTICAL);LinearLayout.LayoutParams lp=vertical?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-1,1);if(vertical)lp.topMargin=a.dp(gap);else lp.leftMargin=a.dp(gap);row.addView(v,lp);}
 static TextView label(MainActivity a,String s,int size,int color,boolean bold){return a.t(s,size,color,bold);}
 static View dot(MainActivity a,int color){View v=new View(a);v.setBackground(a.bg(color,5));v.setLayoutParams(new LinearLayout.LayoutParams(a.dp(10),a.dp(10)));return v;}
 static final int ICON_LIGHT=0xfffff2ce, ICON_BACK=0xff1b1d1f;
 static void keepColors(View v){if(android.os.Build.VERSION.SDK_INT>=29)v.setForceDarkAllowed(false);}
 static LinearLayout iconBadge(MainActivity a,String kind,int fg,int bg,int size){LinearLayout icon=new LinearLayout(a);icon.setGravity(Gravity.CENTER);keepColors(icon);int resource=a.getResources().getIdentifier("fc_icon_"+kind,"drawable",a.getPackageName());View picture;if(resource!=0){ImageView image=new ImageView(a);image.setImageResource(resource);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);keepColors(image);picture=image;}else{icon.setBackground(surface(a,ICON_BACK,0xff796746,12));picture=new Glyph(a,kind,ICON_LIGHT);}icon.addView(picture,new LinearLayout.LayoutParams(a.dp(size),a.dp(size)));return icon;}
 static void iconIn(MainActivity a,LinearLayout row,String kind,int fg,int bg){LinearLayout icon=iconBadge(a,kind,fg,bg,44);row.addView(icon,new LinearLayout.LayoutParams(a.dp(50),a.dp(50)));}
 static LinearLayout hero(MainActivity a,LinearLayout parent,int start,int end){LinearLayout c=a.col();c.setPadding(a.dp(20),a.dp(20),a.dp(20),a.dp(20));GradientDrawable g=gradient(a,start,end,25);g.setStroke(a.dp(1),0xff77603d);c.setBackground(g);a.add(parent,c,12);return c;}
 static void actionPair(MainActivity a,LinearLayout parent,String first,String firstIcon,Runnable one,String second,String secondIcon,Runnable two){LinearLayout r=row(a);r.setGravity(Gravity.TOP);LinearLayout x=actionTile(a,first,firstIcon,TEAL,MINT,one),y=actionTile(a,second,secondIcon,PLUM,LILAC,two);weight(a,r,x,0);weight(a,r,y,10);a.add(parent,r,12);}
 static LinearLayout actionTile(MainActivity a,String title,String kind,int fg,int pale,Runnable onClick){
 LinearLayout tile=a.col();tile.setPadding(a.dp(14),a.dp(14),a.dp(14),a.dp(14));tile.setMinimumHeight(a.dp(114));tile.setGravity(Gravity.CENTER_HORIZONTAL);
 metalButton(a,tile,true,16);tile.setOnClickListener(v->onClick.run());tile.setContentDescription(a.tr(title));
 LinearLayout icon=iconBadge(a,kind,ICON_LIGHT,ICON_BACK,64);tile.addView(icon,new LinearLayout.LayoutParams(a.dp(66),a.dp(66)));TextView titleView=a.t(title,16,MainActivity.INK,true);titleView.setGravity(Gravity.CENTER);titleView.setShadowLayer(a.dp(1),0,a.dp(1),0xff08090a);a.add(tile,titleView,6);return tile;}
 static void section(MainActivity a,LinearLayout parent,String title,String detail,String icon,int color,int pale,Runnable open){LinearLayout card=row(a);card.setGravity(Gravity.CENTER_VERTICAL);card.setPadding(a.dp(15),a.dp(15),a.dp(15),a.dp(15));metalButton(a,card,true,16);card.setOnClickListener(v->open.run());iconIn(a,card,icon,color,pale);LinearLayout text=a.col();LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(0,-2,1);l.leftMargin=a.dp(13);l.rightMargin=a.dp(10);card.addView(text,l);a.add(text,a.t(title,20,MainActivity.INK,true),0);a.add(text,a.t(detail,14,MainActivity.MUTED,false),5);card.addView(new Glyph(a,"chevron",color),new LinearLayout.LayoutParams(a.dp(19),a.dp(19)));a.add(parent,card,10);}
 // Home actions stay compact at large font sizes; labels retain the selected device font scale.
 static void compactPair(MainActivity a,LinearLayout parent,String first,String firstIcon,Runnable one,String second,String secondIcon,Runnable two){
  boolean stack=a.getResources().getConfiguration().screenWidthDp<340||a.getResources().getConfiguration().fontScale>1.45f;
  LinearLayout r=a.col();if(!stack)r.setOrientation(LinearLayout.HORIZONTAL);r.setGravity(Gravity.CENTER_VERTICAL);
  String[] labels={first,second},icons={firstIcon,secondIcon};Runnable[] actions={one,two};
  for(int i=0;i<2;i++){LinearLayout t=a.col();if(stack)t.setOrientation(LinearLayout.HORIZONTAL);t.setGravity(Gravity.CENTER);t.setPadding(a.dp(10),a.dp(8),a.dp(10),a.dp(8));t.setMinimumHeight(a.dp(stack?64:86));metalButton(a,t,true,15);final Runnable action=actions[i];t.setOnClickListener(v->action.run());t.setContentDescription(a.tr(labels[i]));LinearLayout im=iconBadge(a,icons[i],ICON_LIGHT,ICON_BACK,48);t.addView(im,new LinearLayout.LayoutParams(a.dp(50),a.dp(50)));TextView name=a.t(labels[i],16,MainActivity.INK,true);name.setGravity(stack?Gravity.START|Gravity.CENTER_VERTICAL:Gravity.CENTER);LinearLayout.LayoutParams np=stack?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,-2);if(stack)np.setMarginStart(a.dp(8));else np.topMargin=a.dp(2);t.addView(name,np);LinearLayout.LayoutParams lp=stack?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-1,1);if(i==1){if(stack)lp.topMargin=a.dp(7);else lp.setMarginStart(a.dp(7));}r.addView(t,lp);}
  a.add(parent,r,7);
 }
 static void navigation(MainActivity a,LinearLayout parent,int selected){LinearLayout row=row(a);row.setBackground(surface(a,0xff232526,0xff50463a,0));row.setPadding(a.dp(3),a.dp(4),a.dp(3),a.dp(4));int[] pages={MainActivity.HOME,MainActivity.PERSONAL,MainActivity.PLANNED,MainActivity.ANALYSIS};String[] labels={"fc_back_home","nav_ops","nav_payments","nav_analytics"},icons={"home","receipt","calendar","chart"};
  for(int i=0;i<pages.length;i++){final int target=pages[i];boolean active=selected==target;LinearLayout tile=a.col();tile.setGravity(Gravity.CENTER);tile.setMinimumHeight(a.dp(58));tile.setPadding(a.dp(2),a.dp(2),a.dp(2),a.dp(2));metalButton(a,tile,active,9);tile.setSelected(active);tile.setContentDescription(a.tr(labels[i]));tile.setOnClickListener(v->{if(a.page!=target){if(target==MainActivity.PERSONAL||target==MainActivity.ANALYSIS)a.personalMonth=java.time.YearMonth.now().toString();a.show(target);}});LinearLayout icon=iconBadge(a,icons[i],ICON_LIGHT,ICON_BACK,26);tile.addView(icon,new LinearLayout.LayoutParams(a.dp(30),a.dp(30)));TextView text=a.t(labels[i],11,active?MainActivity.GOLD:MainActivity.INK,true);text.setGravity(Gravity.CENTER);tile.addView(text,new LinearLayout.LayoutParams(-1,-2));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(a.dp(2),0,a.dp(2),0);row.addView(tile,lp);}
 parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
 }
 static void metric(MainActivity a,LinearLayout parent,String title,String value,int color,int bg){metric(a,parent,title,value,color,bg,0);}
 static void metric(MainActivity a,LinearLayout parent,String title,String value,int color,int bg,int stroke){LinearLayout c=a.col();c.setPadding(a.dp(12),a.dp(12),a.dp(12),a.dp(12));GradientDrawable field=a.bg(bg,16);if(stroke!=0)field.setStroke(a.dp(1.5f),stroke);c.setBackground(field);a.add(c,a.t(title,13,color,true),0);a.add(c,a.t(value,19,color,true),5);weight(a,parent,c,parent.getChildCount()==0?0:8);}
 static void indicator(MainActivity a,LinearLayout parent,BigDecimal first,BigDecimal second,int firstColor,int secondColor){Segments v=new Segments(a,new BigDecimal[]{first,second},new int[]{firstColor,secondColor});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,a.dp(10));lp.topMargin=a.dp(12);parent.addView(v,lp);v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
 static void donut(MainActivity a,LinearLayout parent,BigDecimal[] values,int[] colors,String center,String subtitle){FrameLayout f=new FrameLayout(a);Ring r=new Ring(a,values,colors);f.addView(r,new FrameLayout.LayoutParams(-1,-1));LinearLayout inside=a.col();inside.setGravity(Gravity.CENTER);TextView number=a.t(center,24,MainActivity.INK,true);number.setGravity(Gravity.CENTER);number.setMaxLines(2);number.setAutoSizeTextTypeUniformWithConfiguration(12,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);inside.addView(number,new LinearLayout.LayoutParams(-1,a.dp(58)));TextView sub=a.t(subtitle,13,MainActivity.MUTED,false);sub.setGravity(Gravity.CENTER);inside.addView(sub,new LinearLayout.LayoutParams(-1,-2));FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(a.dp(130),-2,Gravity.CENTER);f.addView(inside,ip);LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,a.dp(200));fp.topMargin=a.dp(10);parent.addView(f,fp);r.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
 static void legend(MainActivity a,LinearLayout parent,String name,String val,int color){LinearLayout row=row(a);row.setPadding(0,a.dp(6),0,a.dp(6));row.addView(dot(a,color),new LinearLayout.LayoutParams(a.dp(11),a.dp(11)));TextView l=a.t(name,14,MainActivity.MUTED,false);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=a.dp(9);lp.rightMargin=a.dp(8);row.addView(l,lp);TextView r=a.t(val,15,MainActivity.INK,true);r.setGravity(Gravity.END);row.addView(r,new LinearLayout.LayoutParams(0,-2,1));a.add(parent,row,0);}
 static void bars(MainActivity a,LinearLayout parent,BigDecimal[] values,String[] ticks,int[] colors){if(values.length==0)return;Bars chart=new Bars(a,values,ticks,colors);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,a.dp(158));lp.topMargin=a.dp(8);parent.addView(chart,lp);chart.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
 static void horizontal(MainActivity a,LinearLayout parent,String label,String val,BigDecimal value,BigDecimal max,int color){a.line(parent,label,val,MainActivity.INK);Segments bar=new Segments(a,new BigDecimal[]{value,max.subtract(value).max(BigDecimal.ZERO)},new int[]{color,0xff3f3d37});LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,a.dp(10));p.topMargin=a.dp(6);parent.addView(bar,p);bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
 static class Glyph extends View {
 final String kind;final int color;final Paint p=new Paint(3),imagePaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);Bitmap icon;Glyph(Context c,String k,int fg){super(c);kind=k;color=fg;keepColors(this);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
 void line(Canvas c,float... xy){Path z=new Path();z.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)z.lineTo(xy[i],xy[i+1]);c.drawPath(z,p);}
 @Override protected void onDraw(Canvas c){super.onDraw(c);float size=Math.min(getWidth(),getHeight());if(size<=0)return;if(icon==null){icon=Bitmap.createBitmap(144,144,Bitmap.Config.ARGB_8888);Canvas bitmapCanvas=new Canvas(icon);bitmapCanvas.scale(6f,6f);paintSymbol(bitmapCanvas);}float x=(getWidth()-size)/2,y=(getHeight()-size)/2;c.drawBitmap(icon,null,new RectF(x,y,x+size,y+size),imagePaint);}
 void paintSymbol(Canvas c){c.save();p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.4f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
 switch(kind){
 case "wash":
  p.setStrokeWidth(1.7f);p.setColor(0xfff0ce84);line(c,3,14,5,10,7,9,17,9,19,10,21,14);c.drawRoundRect(3,14,21,20,2,2,p);line(c,6,20,6,22);line(c,18,20,18,22);
  p.setStyle(Paint.Style.FILL);c.drawCircle(7,17,1.3f,p);c.drawCircle(17,17,1.3f,p);p.setColor(0xffa4d8f6);c.drawCircle(6,5,1.3f,p);c.drawCircle(12,3,1.5f,p);c.drawCircle(18,5,1.3f,p);break;
 case "gym":p.setStrokeWidth(2f);line(c,3,12,21,12);p.setStyle(Paint.Style.FILL);c.drawRoundRect(4,6,7,18,1,1,p);c.drawRoundRect(8,8,10,16,.8f,.8f,p);c.drawRoundRect(14,8,16,16,.8f,.8f,p);c.drawRoundRect(17,6,20,18,1,1,p);break;
 case "pool":p.setStyle(Paint.Style.FILL);c.drawCircle(17.5f,5.5f,2.4f,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.1f);line(c,5,10,10,8,15,12);line(c,10,8,7,4);p.setColor(0xffa4d8f6);for(int y=15;y<=20;y+=5){line(c,2,y,6,y-2,10,y,14,y-2,18,y,22,y-2);}break;
 case "massage":p.setStrokeWidth(1.8f);line(c,2,16,22,16);line(c,5,16,5,21);line(c,19,16,19,21);p.setStyle(Paint.Style.FILL);c.drawCircle(5,12,2.3f,p);c.drawRoundRect(8,10,21,15,2,2,p);p.setStyle(Paint.Style.STROKE);line(c,10,5,13,8,16,5);break;
 case "sport":p.setStyle(Paint.Style.FILL);c.drawCircle(15,4,2.3f,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.2f);line(c,13,8,10,13,15,16,20,15);line(c,10,13,7,19,3,20);line(c,13,8,17,11,21,9);line(c,12,8,8,8,4,12);break;
 case "medical":c.drawRoundRect(3,4,21,21,3,3,p);p.setStyle(Paint.Style.FILL);c.drawRoundRect(10,8,14,17,1,1,p);c.drawRoundRect(7.5f,10.5f,16.5f,14.5f,1,1,p);break;
 case "scan":line(c,3,8,3,3,8,3);line(c,16,3,21,3,21,8);line(c,21,16,21,21,16,21);line(c,8,21,3,21,3,16);p.setStyle(Paint.Style.FILL);c.drawRoundRect(6.5f,6.5f,11,11,.5f,.5f,p);c.drawRoundRect(13,6.5f,17.5f,11,.5f,.5f,p);c.drawRoundRect(6.5f,13,11,17.5f,.5f,.5f,p);c.drawRect(13,13,15.5f,15.5f,p);c.drawRect(15.5f,15.5f,18,18,p);break;
 case "meter":c.drawArc(3,3,21,21,180,180,false,p);line(c,3,12,3,18,21,18,21,12);line(c,12,12,17,7);p.setStyle(Paint.Style.FILL);c.drawCircle(12,12,2,p);c.drawRoundRect(7,14.5f,17,16.5f,1,1,p);break;
 case "home":line(c,2.5f,11,12,3,21.5f,11);line(c,5,10,5,21,10,21,10,15,14,15,14,21,19,21,19,10);break;
 case "chart":line(c,3,4,3,21,21,21);p.setStyle(Paint.Style.FILL);c.drawRoundRect(6,13,10,18.5f,0.7f,0.7f,p);c.drawRoundRect(11.5f,9,15.5f,18.5f,0.7f,0.7f,p);c.drawRoundRect(17,4,21,18.5f,0.7f,0.7f,p);break;
 case "briefcase":c.drawRoundRect(3,7,21,20,3,3,p);c.drawRoundRect(8,3,16,7,1,1,p);line(c,3,12,21,12);line(c,10,12,10,15,14,15,14,12);break;
 case "wallet":c.drawRoundRect(3,5,21,20,3,3,p);line(c,3,8,17,8);c.drawRoundRect(15,11,22,16,2,2,p);c.drawCircle(17.5f,13.5f,0.5f,p);break;
 case "profile":c.drawCircle(12,7,3.8f,p);c.drawArc(4,13,20,24,180,180,false,p);break;
 case "globe":c.drawCircle(12,12,9,p);c.drawOval(8,3,16,21,p);line(c,3,12,21,12);break;
 case "chevron":line(c,9,6,15,12,9,18);break;
 case "plus":line(c,12,5,12,19);line(c,5,12,19,12);break;
 case "calendar":c.drawRoundRect(3,5,21,21,2,2,p);line(c,3,10,21,10);line(c,8,3,8,7);line(c,16,3,16,7);p.setStyle(Paint.Style.FILL);c.drawRect(7,13,10,16,p);c.drawRect(14,13,17,16,p);break;
 case "receipt":line(c,5,3,19,3,19,21,16,18,12,21,8,18,5,21,5,3);line(c,9,8,15,8);line(c,9,12,15,12);break;
 default:c.drawCircle(12,12,9,p);line(c,9,12,11,14,16,9);
 }c.restore();}
 }
 static class Ring extends View {
 final BigDecimal[] values;final int[] colors;final Paint p=new Paint(3);Ring(Context c,BigDecimal[] v,int[] colors){super(c);this.values=v.clone();this.colors=colors.clone();}
 @Override protected void onDraw(Canvas c){super.onDraw(c);float sz=Math.min(getWidth(),getHeight())*.94f,cx=getWidth()/2f,cy=getHeight()/2f,stroke=sz*.13f,rad=(sz-stroke)/2;RectF r=new RectF(cx-rad,cy-rad,cx+rad,cy+rad);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.BUTT);p.setColor(0xff3f3d37);c.drawOval(r,p);float start=-90;double[] parts=ChartMath.parts(values);int count=0;for(double v:parts)if(v>0)count++;for(int i=0;i<parts.length;i++){float sweep=(float)(parts[i]*360);if(sweep<=0)continue;float gap=count>1?Math.min(3,sweep*.18f):0;p.setColor(colors[i%colors.length]);c.drawArc(r,start+gap/2,sweep-gap,false,p);start+=sweep;}}
 }
 static class Segments extends View {
 final BigDecimal[] values;final int[] colors;Paint p=new Paint(3);Segments(Context c,BigDecimal[] v,int[] colors){super(c);values=v.clone();this.colors=colors.clone();}
 @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;Path clip=new Path();clip.addRoundRect(0,0,w,h,h/2,h/2,Path.Direction.CW);c.save();c.clipPath(clip);p.setColor(0xff3f3d37);c.drawRect(0,0,w,h,p);float x=0;double[] fractions=ChartMath.parts(values);for(int i=0;i<fractions.length;i++){float bw=(float)(w*fractions[i]);if(bw>0){p.setColor(colors[i%colors.length]);c.drawRect(x,0,x+bw,h,p);}x+=bw;}c.restore();}
 }
 static class Bars extends View {
 final BigDecimal[] values;final String[] ticks;final int[] colors;final Paint p=new Paint(3);Bars(Context c,BigDecimal[] v,String[] t,int[] colors){super(c);values=v.clone();ticks=t.clone();this.colors=colors.clone();}
 @Override protected void onDraw(Canvas c){super.onDraw(c);float den=getResources().getDisplayMetrics().density,scale=getResources().getDisplayMetrics().scaledDensity;float w=getWidth(),h=getHeight();float top=10*den,bottom=Math.max(top,h-28*den),margin=4*den,area=w-2*margin;if(area<=0||values.length==0)return;float cell=area/values.length;float bw=Math.min(32*den,cell*.55f);double[] f=ChartMath.normalized(values);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(den);p.setColor(0xff3f3d37);for(int i=0;i<4;i++){float y=top+(bottom-top)*i/3;c.drawLine(margin,y,w-margin,y,p);}p.setStyle(Paint.Style.FILL);for(int i=0;i<values.length;i++){float cx=margin+cell*(i+.5f);float bar=(float)(f[i]*(bottom-top));p.setColor(0xff34332e);c.drawRoundRect(cx-bw/2,top,cx+bw/2,bottom,6*den,6*den,p);if(bar>0){p.setColor(colors[i%colors.length]);c.drawRoundRect(cx-bw/2,bottom-bar,cx+bw/2,bottom,Math.min(6*den,bar/2),Math.min(6*den,bar/2),p);}if(i<ticks.length){p.setColor(MainActivity.MUTED);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(Math.min(11*scale,cell/3.2f));c.drawText(ticks[i],cx,h-8*den,p);}}}
 }
}
