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
 private Camera camera;private SurfaceView surface;private TextView status;private Button torch;
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private volatile boolean busy,done;private int width,height;private boolean flash;
 private final MultiFormatReader reader=new MultiFormatReader();
 String tr(String s){return LocaleText.tr(getSharedPreferences("settings_v3",MODE_PRIVATE).getString("language","ru"),s);}
 @Override public void onCreate(Bundle b){super.onCreate(b);
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);getWindow().setStatusBarColor(0xff102f37);
  Map<DecodeHintType,Object> hints=new EnumMap<>(DecodeHintType.class);hints.put(DecodeHintType.POSSIBLE_FORMATS,Collections.singletonList(BarcodeFormat.QR_CODE));hints.put(DecodeHintType.TRY_HARDER,true);reader.setHints(hints);
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(1);layout.setBackgroundColor(0xff102f37);layout.setPadding(16,16,16,16);
  status=new TextView(this);status.setTextColor(Color.WHITE);status.setTextSize(20);status.setText(tr("scan_instruction"));layout.addView(status);
  surface=new SurfaceView(this);layout.addView(surface,new LinearLayout.LayoutParams(-1,0,1));surface.getHolder().addCallback(this);
  torch=new Button(this);torch.setText(tr("flash"));torch.setMinHeight(48);torch.setOnClickListener(v->toggle());layout.addView(torch);
  Button back=new Button(this);back.setText(tr("cancel"));back.setOnClickListener(v->finish());layout.addView(back);setContentView(layout);
  if(checkSelfPermission(android.Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.CAMERA},7);
 }
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==7){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)open();else status.setText(tr("camera_denied"));}}
 @Override public void surfaceCreated(SurfaceHolder h){open();}
 @Override public void surfaceChanged(SurfaceHolder h,int f,int w,int ht){}
 @Override public void surfaceDestroyed(SurfaceHolder h){close();}
 @Override protected void onResume(){super.onResume();if(surface!=null&&surface.getHolder().getSurface().isValid())open();}
 private void open(){if(camera!=null||done||surface==null||!surface.getHolder().getSurface().isValid()||checkSelfPermission(android.Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)return;
  try{int id=-1;Camera.CameraInfo info=new Camera.CameraInfo();for(int i=0;i<Camera.getNumberOfCameras();i++){Camera.getCameraInfo(i,info);if(info.facing==Camera.CameraInfo.CAMERA_FACING_BACK){id=i;break;}}if(id<0)throw new IllegalStateException();Camera.getCameraInfo(id,info);camera=Camera.open(id);
   Camera.Parameters p=camera.getParameters();List<String> focus=p.getSupportedFocusModes();if(focus!=null&&focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
   List<Camera.Size> sizes=p.getSupportedPreviewSizes();Camera.Size best=p.getPreviewSize();if(sizes!=null)for(Camera.Size s:sizes)if(s.width>=640&&s.width<=1920&&Math.abs(s.width-1280)<Math.abs(best.width-1280))best=s;
   p.setPreviewSize(best.width,best.height);p.setPreviewFormat(android.graphics.ImageFormat.NV21);camera.setParameters(p);
   int rot=getWindowManager().getDefaultDisplay().getRotation();int deg=rot==Surface.ROTATION_90?90:rot==Surface.ROTATION_180?180:rot==Surface.ROTATION_270?270:0;camera.setDisplayOrientation((info.orientation-deg+360)%360);
   width=best.width;height=best.height;camera.setPreviewDisplay(surface.getHolder());camera.setPreviewCallback(this);camera.startPreview();
   List<String> fl=camera.getParameters().getSupportedFlashModes();torch.setEnabled(fl!=null&&fl.contains(Camera.Parameters.FLASH_MODE_TORCH));
  }catch(Exception e){close();status.setText(tr("camera_failed"));}
 }
 private void toggle(){if(camera==null)return;try{Camera.Parameters p=camera.getParameters();flash=!flash;p.setFlashMode(flash?Camera.Parameters.FLASH_MODE_TORCH:Camera.Parameters.FLASH_MODE_OFF);camera.setParameters(p);}catch(Exception e){flash=false;}}
 @Override public void onPreviewFrame(byte[] data,Camera c){if(done||busy||data==null||data.length<width*height)return;busy=true;final int w=width,h=height;byte[] image=Arrays.copyOf(data,w*h);
  try{worker.execute(()->{try{
   PlanarYUVLuminanceSource l=new PlanarYUVLuminanceSource(image,w,h,0,0,w,h,false);
   Result r=reader.decodeWithState(new BinaryBitmap(new HybridBinarizer(l)));
   final String raw=r.getText();if(raw!=null&&!raw.isEmpty()&&!done){done=true;runOnUiThread(()->{if(isFinishing())return;close();setResult(RESULT_OK,new Intent().putExtra("qr",raw));finish();});}
  }catch(ReaderException|RuntimeException ignored){}finally{reader.reset();busy=false;}});}catch(RejectedExecutionException e){busy=false;}
 }
 private void close(){Camera c=camera;camera=null;if(c!=null){try{c.setPreviewCallback(null);c.stopPreview();}catch(Exception ignored){}try{c.release();}catch(Exception ignored){}}}
 @Override protected void onPause(){close();super.onPause();}
 @Override protected void onDestroy(){done=true;close();worker.shutdownNow();super.onDestroy();}
}
