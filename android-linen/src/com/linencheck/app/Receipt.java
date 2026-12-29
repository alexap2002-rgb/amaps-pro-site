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
 return new Receipt("fiscal",p.getOrDefault("name",""),p.getOrDefault("purpose",""),"","",date,amount,true,digest("FISCAL|"+f+"|"+i+"|"+fp));
 }
 throw new IllegalArgumentException("Unsupported QR");
 }
 // Product barcodes identify an item; they do not carry a reliable purchase price.
 static String barcodeKey(String raw,String format){
  if(raw==null||format==null)throw new IllegalArgumentException();String code=raw.trim();
  if(format.equals("EAN_13")||format.equals("EAN_8")||format.equals("UPC_A")){int length=format.equals("EAN_13")?13:format.equals("EAN_8")?8:12;if(code.length()!=length||!gtin(code))throw new IllegalArgumentException();}
  else if(format.equals("UPC_E")){if(!code.matches("[01][0-9]{7}"))throw new IllegalArgumentException();}
  else if(format.equals("ITF")){if(!code.matches("[0-9]{6,80}")||code.length()%2!=0)throw new IllegalArgumentException();}
  else if(format.equals("CODE_128")||format.equals("CODE_39")){if(!code.matches("[A-Za-z0-9][A-Za-z0-9 ._+/-]{1,79}"))throw new IllegalArgumentException();}
  else throw new IllegalArgumentException();
  return digest("BARCODE|"+format+"|"+code);
 }
 static boolean gtin(String code){if(code==null||!code.matches("[0-9]+")||!Arrays.asList(8,12,13,14).contains(code.length()))return false;int sum=0;boolean triple=true;for(int j=code.length()-2;j>=0;j--){sum+=(code.charAt(j)-'0')*(triple?3:1);triple=!triple;}return (10-sum%10)%10==code.charAt(code.length()-1)-'0';}
 // Conservative dictionary: only explicit descriptions, never infer from fiscal numbers, URL or bare product ID.
 static String[] suggested(String recipient,String purpose){
  String t=((recipient==null?"":recipient)+" "+(purpose==null?"":purpose)).toLowerCase(Locale.ROOT);
  String[][] rules={
  {"ЖКХ","m_electric","электроэнерг|электроснабж|electricity|stromrechnung|électricité|electricidad|elettricità|电费"},
  {"ЖКХ","m_cold","холодная вода|водоснабжен|водоканал|water supply|water bill|wasserrechnung|factura de agua|facture d’eau|bolletta acqua|水费"},
  {"ЖКХ","m_hot","горячая вода|горячее водоснабжен"},
  {"ЖКХ","m_gas","газоснабжен|газовый счёт|gas bill|gasrechnung|factura de gas|燃气费"},
  {"ЖКХ","ui_heating","отоплен|теплоснабж|heating bill|heizkosten|calefacción|chauffage|riscaldamento|供暖"},
  {"ЖКХ","","коммунальн|услуги жкх|квартплата|utility bill|небенкостен|物业费"},
  {"Связь","ui_internet","интернет|broadband|internet|宽带"},
  {"Связь","ui_phone","мобильная связь|сотовая связь|mobile phone|mobilfunk|telefonía móvil|手机费"},
  {"Транспорт","ui_fuel","бензин|топливо|заправка|gasoline|petrol|diesel|carburant|gasolina|benzina|汽油"},
  {"Транспорт","ui_parking","парковка|parking|parkgebühr|parcheggio|停车费"},
  {"Продукты","ui_shop","супермаркет|продуктовый|продукты питания|supermarket|supermercado|supermarché|supermercato|超市"},
  {"Здоровье","ui_medicine","аптека|лекарств|pharmacy|apotheke|farmacia|pharmacie|药房"},
  {"ui_personal_cat","ui_restaurant","ресторан|restaurant|restaurante|ristorante|餐厅"},
  {"ui_obligations","ui_taxes","налог|tax payment|steuerbescheid|impuesto|impôt|imposta|税款"}};
  String group="",sub="";for(String[] rule:rules){boolean match=false;for(String term:rule[2].split("\\|"))if(t.contains(term)){match=true;break;}if(!match)continue;if(group.isEmpty()){group=rule[0];sub=rule[1];}else if(!group.equals(rule[0]))return new String[]{"Прочее",""};else if(!sub.equals(rule[1]))sub="";}
  return group.isEmpty()?new String[]{"Прочее",""}:new String[]{group,sub};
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
