package com.linencheck.app;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

/** Approved concept 1: champagne-gold wallet/profile rims; gold and chrome wordmark. */
final class PremiumHeader extends LinearLayout {
 final MainActivity a;final LinearLayout wallet,profile;final TextView caption; final Wordmark brand;
 final float density;final LinearLayout.LayoutParams left,center,right,captionParams;
 PremiumHeader(MainActivity a){
  super(a);this.a=a;density=getResources().getDisplayMetrics().density;
  setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);setPadding(a.dp(5),a.dp(5),a.dp(5),a.dp(5));
  GradientDrawable panel=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff303133,0xff1b1c1e,0xff141516});
  panel.setCornerRadius(a.dp(18));panel.setStroke(a.dp(1),0xff8c7041);setBackground(panel);Visuals.keepColors(this);
  wallet=Visuals.iconBadge(a,"wallet",MainActivity.GOLD,MainActivity.TEAL,40);
  Visuals.headerButton(a,wallet,14);wallet.setContentDescription(a.tr("ui_menu"));wallet.setOnClickListener(v->a.walletMenu(wallet));
  left=new LinearLayout.LayoutParams(a.dp(58),a.dp(66));addView(wallet,left);
  brand=new Wordmark(a);center=new LinearLayout.LayoutParams(0,a.dp(66),1);addView(brand,center);
  profile=a.col();profile.setGravity(Gravity.CENTER);Visuals.headerButton(a,profile,14);
  profile.setPadding(a.dp(8),a.dp(8),a.dp(8),a.dp(8));profile.setContentDescription(a.tr("nav_profile"));
  profile.setOnClickListener(v->a.meterUI.profile());
  ProfileGlyph glyph=new ProfileGlyph(a);glyph.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  profile.addView(glyph,new LinearLayout.LayoutParams(a.dp(32),a.dp(30)));
  caption=new TextView(a);caption.setText(a.tr("nav_profile"));caption.setTextColor(0xfffaf7ef);
  caption.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));caption.setTextSize(13);
  caption.setGravity(Gravity.CENTER);caption.setIncludeFontPadding(false);caption.setMaxLines(1);
  caption.setSingleLine(true);caption.setHorizontallyScrolling(false);caption.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  caption.setAutoSizeTextTypeUniformWithConfiguration(9,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  captionParams=new LinearLayout.LayoutParams(-1,a.dp(18));captionParams.topMargin=a.dp(3);profile.addView(caption,captionParams);
  right=new LinearLayout.LayoutParams(a.dp(76),a.dp(66));addView(profile,right);
 }
 @Override protected void onMeasure(int widthSpec,int heightSpec){
  int width=MeasureSpec.getSize(widthSpec)-getPaddingLeft()-getPaddingRight();
  // Measure the full label at preferred text size, not the previously auto-fitted size.
  Paint preferred=new Paint(caption.getPaint());preferred.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,13,getResources().getDisplayMetrics()));
  Paint.FontMetrics f=preferred.getFontMetrics();HeaderLayout g=new HeaderLayout(Math.round(width/density),preferred.measureText(caption.getText().toString())/density,(f.bottom-f.top)/density);
  left.width=a.dp(g.wallet);left.height=center.height=right.height=a.dp(g.height);
  right.width=a.dp(g.profile);center.leftMargin=center.rightMargin=a.dp(g.gap);captionParams.height=a.dp(g.caption);
  super.onMeasure(widthSpec,heightSpec);
 }
 static final class Wordmark extends View {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);final float d;
  Wordmark(Context c){super(c);d=getResources().getDisplayMetrics().density;p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));setContentDescription("ФинКонтроль");setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);Visuals.keepColors(this);}
  @Override protected void onDraw(Canvas c){super.onDraw(c);float available=getWidth()-2*d;if(available<=0||getHeight()<=0)return;
   float preferred=android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,25,getResources().getDisplayMetrics());
   p.setTextSize(preferred);float total=p.measureText("Фин")+p.measureText("Контроль");
   if(total>available)p.setTextSize(preferred*available/total);
   Paint.FontMetrics f=p.getFontMetrics();float base=(getHeight()-f.ascent-f.descent)/2f;
   total=p.measureText("Фин")+p.measureText("Контроль");float x=(getWidth()-total)/2f;
   float top=base+f.ascent,bottom=base+f.descent;
   p.setShader(null);p.setColor(0xff080808);c.drawText("ФинКонтроль",x,base+1.3f*d,p);
   p.setShader(new LinearGradient(0,top,0,bottom,new int[]{0xfffff0b4,0xfff0ce84,0xffb57c30,0xfff5cc7e},new float[]{0f,.40f,.69f,1f},Shader.TileMode.CLAMP));c.drawText("Фин",x,base,p);
   float goldWidth=p.measureText("Фин");p.setShader(new LinearGradient(0,top,0,bottom,new int[]{0xffffffff,0xffe6e5e3,0xff9d9e9f,0xffe9e9e6},new float[]{0f,.39f,.68f,1f},Shader.TileMode.CLAMP));c.drawText("Контроль",x+goldWidth,base,p);p.setShader(null);
  }
 }
 /** Readable gold person silhouette. No enclosing miniature badge and no text inside the artwork. */
 static final class ProfileGlyph extends View {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);ProfileGlyph(Context c){super(c);Visuals.keepColors(this);}
  @Override protected void onDraw(Canvas c){super.onDraw(c);float k=Math.min(getWidth(),getHeight())/36f;
   c.save();c.translate((getWidth()-36*k)/2,(getHeight()-36*k)/2);c.scale(k,k);
   RectF head=new RectF(10.5f,1.8f,25.5f,19);Path shoulders=new Path();
   shoulders.moveTo(18,19.5f);shoulders.cubicTo(9,19.5f,3.8f,25f,3.8f,32);shoulders.quadTo(3.8f,34,6.3f,34);shoulders.lineTo(29.7f,34);shoulders.quadTo(32.2f,34,32.2f,32);shoulders.cubicTo(32.2f,25f,27,19.5f,18,19.5f);shoulders.close();
   p.setStyle(Paint.Style.FILL);p.setShader(null);p.setColor(0xff090909);c.save();c.translate(0,1.2f);c.drawOval(head,p);c.drawPath(shoulders,p);c.restore();
   p.setShader(new LinearGradient(4,1,29,34,new int[]{0xfffff5c5,0xffedc978,0xffbd8236,0xffdba94f},new float[]{0f,.38f,.76f,1f},Shader.TileMode.CLAMP));c.drawOval(head,p);c.drawPath(shoulders,p);p.setShader(null);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.65f);p.setColor(0xffffd990);c.drawOval(head,p);c.drawPath(shoulders,p);p.setStyle(Paint.Style.FILL);c.restore();
  }
 }
}
