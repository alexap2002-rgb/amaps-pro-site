package com.linencheck.app;
import com.google.zxing.*;
import com.google.zxing.common.BitMatrix;
import java.util.*;
public class ScanCodecTest {
 static int n;static void check(boolean ok){if(!ok)throw new AssertionError("case "+n);n++;}
 static void roundTrip(ScanCodec codec,String value,BarcodeFormat format,int w,int h)throws Exception{
  BitMatrix m=new MultiFormatWriter().encode(value,format,w,h);int pad=24,width=m.getWidth()+pad*2,height=m.getHeight()+pad*2;byte[] image=new byte[width*height];Arrays.fill(image,(byte)255);for(int y=0;y<m.getHeight();y++)for(int x=0;x<m.getWidth();x++)image[(y+pad)*width+x+pad]=(byte)(m.get(x,y)?0:255);
  System.out.println("Testing "+format+" landscape");Result r=codec.decode(image,width,height);check(r.getText().equals(value)&&r.getBarcodeFormat()==format);
  System.out.println("Testing "+format+" rotated");Result rotated=codec.decode(ScanCodec.rotate(image,width,height),height,width);check(rotated.getText().equals(value)&&rotated.getBarcodeFormat()==format);
 }
 public static void main(String[] args)throws Exception{
  ScanCodec codec=new ScanCodec();
  String fiscal="t=20261218T0830&s=456.70&fn=0000000000000000&i=1&fp=123456&n=1";
  roundTrip(codec,fiscal,BarcodeFormat.QR_CODE,360,360);
  roundTrip(codec,"4006381333931",BarcodeFormat.EAN_13,400,160);
  roundTrip(codec,"123456789012",BarcodeFormat.CODE_128,480,160);
  roundTrip(codec,"ST00012|Name=Demo|PersonalAcc=00000000000000000000|BIC=000000000|Sum=12345",BarcodeFormat.DATA_MATRIX,320,320);
  byte[] empty=new byte[320*240];Arrays.fill(empty,(byte)255);boolean rejected=false;try{codec.decode(empty,320,240);}catch(ReaderException e){rejected=true;}check(rejected);
  System.out.println("PASS: "+n+" real ZXing decode and rotated-frame scenarios");
 }
}
