package com.linencheck.app;
import javax.crypto.*;
import javax.crypto.spec.*;
import java.security.*;
import java.util.*;
import java.nio.*;
final class BackupCrypto{
 static final byte[] MAGIC={'F','C','J','7'};
 static final int MAX=16_000_000;
 static SecretKeySpec key(char[] pass,byte[] salt)throws Exception{if(pass.length<10||pass.length>256)throw new GeneralSecurityException();PBEKeySpec spec=new PBEKeySpec(pass,salt,210000,256);try{return new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(),"AES");}finally{spec.clearPassword();}}
 static byte[] encrypt(byte[] data,char[] pass)throws Exception{if(data.length>MAX)throw new GeneralSecurityException();byte[] salt=new byte[16],iv=new byte[12];SecureRandom rng=new SecureRandom();rng.nextBytes(salt);rng.nextBytes(iv);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key(pass,salt),new GCMParameterSpec(128,iv));c.updateAAD(MAGIC);return ByteBuffer.allocate(4+16+12+data.length+16).put(MAGIC).put(salt).put(iv).put(c.doFinal(data)).array();}
 static byte[] decrypt(byte[] data,char[] pass)throws Exception{if(data.length<48||data.length>MAX+48||!Arrays.equals(Arrays.copyOf(data,4),MAGIC))throw new GeneralSecurityException();byte[] salt=Arrays.copyOfRange(data,4,20),iv=Arrays.copyOfRange(data,20,32);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(pass,salt),new GCMParameterSpec(128,iv));c.updateAAD(MAGIC);return c.doFinal(Arrays.copyOfRange(data,32,data.length));}
}
