package com.linencheck.app;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import java.util.*;
/** Same decoder for live camera frames and JVM image tests. No network or photo capture. */
final class ScanCodec {
 private final MultiFormatReader reader=new MultiFormatReader();
 ScanCodec(){Map<DecodeHintType,Object> hints=new EnumMap<>(DecodeHintType.class);hints.put(DecodeHintType.POSSIBLE_FORMATS,Arrays.asList(BarcodeFormat.QR_CODE,BarcodeFormat.EAN_13,BarcodeFormat.EAN_8,BarcodeFormat.UPC_A,BarcodeFormat.UPC_E,BarcodeFormat.CODE_128,BarcodeFormat.CODE_39,BarcodeFormat.ITF,BarcodeFormat.DATA_MATRIX,BarcodeFormat.PDF_417,BarcodeFormat.AZTEC));hints.put(DecodeHintType.TRY_HARDER,true);reader.setHints(hints);}
 Result decode(byte[] image,int w,int h)throws ReaderException{if(image==null||w<1||h<1||(long)w*h>image.length)throw new IllegalArgumentException();try{byte[] frame=image;int fw=w,fh=h;for(int i=0;i<4;i++){try{return one(frame,fw,fh);}catch(ReaderException e){reader.reset();if(i<3){frame=rotate(frame,fw,fh);int swap=fw;fw=fh;fh=swap;}}}throw NotFoundException.getNotFoundInstance();}finally{reader.reset();}}
 private Result one(byte[] image,int w,int h)throws ReaderException{return reader.decodeWithState(new BinaryBitmap(new HybridBinarizer(new PlanarYUVLuminanceSource(image,w,h,0,0,w,h,false))));}
 static byte[] rotate(byte[] pixels,int w,int h){byte[] r=new byte[w*h];for(int y=0;y<h;y++)for(int x=0;x<w;x++)r[x*h+(h-1-y)]=pixels[y*w+x];return r;}
}
