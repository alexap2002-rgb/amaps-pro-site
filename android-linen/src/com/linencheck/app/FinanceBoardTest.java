package com.linencheck.app;
import java.math.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
public class FinanceBoardTest{
 static int n;static void check(boolean v){if(!v)throw new AssertionError("case "+n);n++;}
 static BigDecimal b(String s){return new BigDecimal(s);}
 public static void main(String[] args)throws Exception{
 check(FlowMath.cash(b("100"),b("20")).compareTo(b("80"))==0);
 check(FlowMath.cash(b("0"),b("20")).compareTo(b("-20"))==0);
 check(FlowMath.remaining(b("100"),b("120")).compareTo(b("-20"))==0);
 check(FlowMath.remaining(b("100"),b("20")).compareTo(b("80"))==0);
 check(FlowMath.difference(b("12"),b("15")).compareTo(b("-3"))==0);
 check(PlanData.valid(-1)==0);check(PlanData.valid(10)==0);check(PlanData.valid(3)==3);
 for(String key:PlanData.KEYS)for(String lang:LocaleText.CODES)check(!LocaleText.tr(lang,key).equals(key));
 char[] pass="test-password-123".toCharArray();byte[] raw="journal 100 ₽".getBytes(StandardCharsets.UTF_8);byte[] enc=BackupCrypto.encrypt(raw,pass);
 check(Arrays.equals(raw,BackupCrypto.decrypt(enc,pass)));check(!Arrays.equals(enc,BackupCrypto.encrypt(raw,pass)));check(!new String(enc,StandardCharsets.UTF_8).contains("journal"));
 try{BackupCrypto.decrypt(enc,"wrong-pass-123".toCharArray());throw new AssertionError();}catch(java.security.GeneralSecurityException ok){n++;}
 enc[enc.length-1]^=1;try{BackupCrypto.decrypt(enc,pass);throw new AssertionError();}catch(java.security.GeneralSecurityException ok){n++;}
 try{BackupCrypto.encrypt(raw,"short".toCharArray());throw new AssertionError();}catch(java.security.GeneralSecurityException ok){n++;}
 System.out.println("PASS: "+n+" finance dashboard, tariff selection and encrypted backup scenarios");
 }
}
