package com.linencheck.app;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Camera;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import java.util.*;
import java.util.concurrent.*;
@SuppressWarnings("deprecation")
public final class ScanActivity extends Activity implements SurfaceHolder.Callback, Camera.PreviewCallback {
 private Camera camera;private SurfaceView surface;private TextView status;private TextView torch;
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private volatile boolean busy,done;private volatile int width,height;private boolean flash;
 private final ScanCodec codec=new ScanCodec();
 String tr(String s){return LocaleText.tr(getSharedPreferences("settings_v3",MODE_PRIVATE).getString("language","ru"),s);}
 @Override public void onCreate(Bundle b){super.onCreate(b);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);getWindow().setStatusBarColor(0xff18191a);
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(1);layout.setBackgroundColor(0xff171818);layout.setPadding(dp(14),dp(10),dp(14),dp(14));Visuals.keepColors(layout);
  TextView title=new TextView(this);title.setText(tr("scan_title"));title.setTextColor(0xffffe4a0);title.setTextSize(23);title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);title.setGravity(Gravity.CENTER);layout.addView(title);
  status=new TextView(this);status.setTextColor(Color.WHITE);status.setTextSize(16);status.setGravity(Gravity.CENTER);status.setPadding(0,dp(8),0,dp(10));status.setText(tr("scan_instruction"));layout.addView(status);
  FrameLayout frame=new FrameLayout(this);surface=new SurfaceView(this);frame.addView(surface,new FrameLayout.LayoutParams(-1,-1));frame.addView(new ScanGuide(this),new FrameLayout.LayoutParams(-1,-1));layout.addView(frame,new LinearLayout.LayoutParams(-1,0,1));surface.getHolder().addCallback(this);
  LinearLayout controls=new LinearLayout(this);controls.setPadding(0,dp(10),0,0);
  torch=control("flash",this::toggle);torch.setEnabled(false);TextView back=control("cancel",this::finish);LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,-2,1);left.setMarginEnd(dp(6));controls.addView(torch,left);controls.addView(back,new LinearLayout.LayoutParams(0,-2,1));layout.addView(controls);setContentView(layout);
  if(checkSelfPermission(android.Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.CAMERA},7);
 }
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 TextView control(String label,Runnable task){TextView v=new TextView(this);v.setText(tr(label));v.setTextSize(17);v.setTextColor(0xfff5f0e6);v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);v.setGravity(Gravity.CENTER);v.setPadding(dp(10),dp(14),dp(10),dp(14));v.setMinHeight(dp(52));android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff413629,0xff1a1b1d});bg.setCornerRadius(dp(14));bg.setStroke(dp(2),0xffd8b66b);v.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x44e6c47b),bg,null));v.setOnClickListener(w->task.run());return v;}
 private final class ScanGuide extends View{
  final android.graphics.Paint p=new android.graphics.Paint(3);ScanGuide(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight(),fw=Math.min(w*.88f,h*.8f),fh=Math.min(h*.60f,fw*.75f),l=(w-fw)/2,t=(h-fh)/2,r=l+fw,b=t+fh;
   p.setStyle(android.graphics.Paint.Style.FILL);p.setColor(0x990c0e0f);c.drawRect(0,0,w,t,p);c.drawRect(0,b,w,h,p);c.drawRect(0,t,l,b,p);c.drawRect(r,t,w,b,p);
   p.setColor(0xfff1d59a);p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(dp(3));p.setStrokeCap(android.graphics.Paint.Cap.ROUND);float len=Math.min(dp(30),fw*.15f);for(int j=0;j<4;j++){float x=(j%2==0?l:r),y=(j<2?t:b),dx=(j%2==0?len:-len),dy=(j<2?len:-len);android.graphics.Path path=new android.graphics.Path();path.moveTo(x+dx,y);path.lineTo(x,y);path.lineTo(x,y+dy);c.drawPath(path,p);}p.setStrokeWidth(dp(1));p.setColor(0xaaffd77d);c.drawLine(l+dp(8),(t+b)/2,r-dp(8),(t+b)/2,p);
  }
 }
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==7){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)open();else status.setText(tr("camera_denied"));}}
 @Override public void surfaceCreated(SurfaceHolder h){open();}
 @Override public void surfaceChanged(SurfaceHolder h,int f,int w,int ht){}
 @Override public void surfaceDestroyed(SurfaceHolder h){close();}
 @Override protected void onResume(){super.onResume();if(surface!=null&&surface.getHolder().getSurface().isValid())open();}
 private void open(){if(camera!=null||done||surface==null||!surface.getHolder().getSurface().isValid()||checkSelfPermission(android.Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)return;
  try{int id=-1;Camera.CameraInfo info=new Camera.CameraInfo();for(int i=0;i<Camera.getNumberOfCameras();i++){Camera.getCameraInfo(i,info);if(info.facing==Camera.CameraInfo.CAMERA_FACING_BACK){id=i;break;}}if(id<0)throw new IllegalStateException();Camera.getCameraInfo(id,info);camera=Camera.open(id);
   Camera.Parameters p=camera.getParameters();List<String> focus=p.getSupportedFocusModes();if(focus!=null&&focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO))p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO);else if(focus!=null&&focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
   List<Camera.Size> sizes=p.getSupportedPreviewSizes();Camera.Size best=p.getPreviewSize();if(sizes!=null)for(Camera.Size s:sizes)if(s.width>=640&&s.width<=1920&&Math.abs(s.width-1280)<Math.abs(best.width-1280))best=s;
   p.setPreviewSize(best.width,best.height);p.setPreviewFormat(android.graphics.ImageFormat.NV21);camera.setParameters(p);
   int rot=getWindowManager().getDefaultDisplay().getRotation();int deg=rot==Surface.ROTATION_90?90:rot==Surface.ROTATION_180?180:rot==Surface.ROTATION_270?270:0;camera.setDisplayOrientation((info.orientation-deg+360)%360);
   width=best.width;height=best.height;camera.setPreviewDisplay(surface.getHolder());flash=false;camera.setPreviewCallback(this);camera.startPreview();
   List<String> fl=camera.getParameters().getSupportedFlashModes();torch.setEnabled(fl!=null&&fl.contains(Camera.Parameters.FLASH_MODE_TORCH));
  }catch(Exception e){close();status.setText(tr("camera_failed"));}
 }
 private void toggle(){if(camera==null)return;try{Camera.Parameters p=camera.getParameters();flash=!flash;p.setFlashMode(flash?Camera.Parameters.FLASH_MODE_TORCH:Camera.Parameters.FLASH_MODE_OFF);camera.setParameters(p);}catch(Exception e){flash=false;}}
 @Override public void onPreviewFrame(byte[] data,Camera c){if(done||busy||data==null||data.length<width*height)return;busy=true;final int w=width,h=height;byte[] image=Arrays.copyOf(data,w*h);
  try{worker.execute(()->{try{
   Result r=codec.decode(image,w,h);
   final String raw=r.getText(),format=r.getBarcodeFormat().name();if(raw!=null&&!raw.isEmpty()&&raw.length()<=16000&&!done){done=true;runOnUiThread(()->{if(isFinishing())return;close();setResult(RESULT_OK,new Intent().putExtra("qr",raw).putExtra("format",format));finish();});}
  }catch(ReaderException|RuntimeException ignored){}finally{busy=false;}});}catch(RejectedExecutionException e){busy=false;}
 }
 private void close(){Camera c=camera;camera=null;if(c!=null){try{c.setPreviewCallback(null);c.stopPreview();}catch(Exception ignored){}try{c.release();}catch(Exception ignored){}}}
 @Override protected void onPause(){close();super.onPause();}
 @Override protected void onDestroy(){done=true;close();worker.shutdownNow();super.onDestroy();}
}
