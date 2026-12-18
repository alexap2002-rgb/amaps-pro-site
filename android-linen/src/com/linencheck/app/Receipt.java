package com.linencheck.app;
import java.math.*;
import java.time.*;
import java.util.*;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
final class Receipt {
 final String type,recipient,purpose,account,period,date,identity;
 final BigDecimal amount;
 final boolean paid;
 private Receipt(String type,String recipient,String purpose,String account,String period,String date,BigDecimal amount,boolean paid,String identity){
 this.type=type;this.recipient=recipient;this.purpose=purpose;this.account=account;this.period=period;this.date=date;this.amount=amount;this.paid=paid;this.identity=identity;
 }
 static Receipt parse(String raw){
 if(raw==null||raw.length()>16000)throw new IllegalArgumentException("Invalid QR");
 raw=raw.trim();
 if(raw.matches("(?s)^ST0001[123]\\|.*")){
 Map<String,String> p=map(raw.substring(8),"\\|",false);
 String n=p.getOrDefault("name",""),a=p.getOrDefault("personalacc",""),bic=p.getOrDefault("bic","");
 if(n.isEmpty()||!a.matches("[0-9]{20}")||!bic.matches("[0-9]{9}"))throw new IllegalArgumentException("Incomplete payment QR");
 String s=p.get("sum");BigDecimal amount=null;
 if(s!=null&&!s.isEmpty()){if(!s.matches("[0-9]{1,14}"))throw new IllegalArgumentException("Invalid amount");amount=new BigDecimal(s).movePointLeft(2);}
 String period=p.getOrDefault("paymperiod",""),service=p.getOrDefault("purpose","");
 String ref=p.getOrDefault("docno","")+"|"+p.getOrDefault("persacc","")+"|"+period;
 // A QR hash catches identical scans; explicit identifiers are retained only as a hash.
 return new Receipt("payment",n,service,p.getOrDefault("persacc",""),period,"",amount,false,digest("PAY|"+a+"|"+bic+"|"+ref+"|"+amount+"|"+service));
 }
 if(raw.startsWith("t=")||raw.contains("&fn=")){
 Map<String,String> p=map(raw,"&",true);
 String f=p.getOrDefault("fn",""),i=p.getOrDefault("i",""),fp=p.getOrDefault("fp",""),t=p.getOrDefault("t",""),n=p.getOrDefault("n","");
 if(!f.matches("[0-9]{16}")||!i.matches("[0-9]{1,10}")||!fp.matches("[0-9]{1,12}")||!t.matches("[0-9]{8}T[0-9]{4}([0-9]{2})?")||!n.matches("[1-4]"))throw new IllegalArgumentException("Invalid fiscal QR");
 LocalDateTime.parse(t,java.time.format.DateTimeFormatter.ofPattern(t.length()==13?"uuuuMMdd'T'HHmm":"uuuuMMdd'T'HHmmss").withResolverStyle(java.time.format.ResolverStyle.STRICT));
 if(!n.equals("1"))throw new IllegalArgumentException("Non-purchase fiscal QR");
 BigDecimal amount=Finance.amount(p.getOrDefault("s",""));
 String date=LocalDate.parse(t.substring(0,8),java.time.format.DateTimeFormatter.BASIC_ISO_DATE).toString();
 return new Receipt("fiscal","","","","",date,amount,true,digest("FISCAL|"+f+"|"+i+"|"+fp));
 }
 throw new IllegalArgumentException("Unsupported QR");
 }
 static Map<String,String> map(String s,String sep,boolean url){
 Map<String,String> p=new HashMap<>();
 for(String part:s.split(sep,-1)){
 if(part.isEmpty())continue;
 int eq=part.indexOf('=');if(eq<1)throw new IllegalArgumentException("Invalid QR field");
 String k=part.substring(0,eq).trim().toLowerCase(Locale.ROOT),v=part.substring(eq+1).trim();
 if(url){try{v=URLDecoder.decode(v,"UTF-8");}catch(Exception e){throw new IllegalArgumentException("Invalid QR encoding");}}
 if(p.put(k,v)!=null)throw new IllegalArgumentException("Duplicate QR field");
 }
 return p;
 }
 static String digest(String s){try{byte[] b=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte x:b)out.append(String.format(Locale.ROOT,"%02x",x&255));return out.toString();}catch(Exception e){throw new IllegalStateException(e);}}
}
