package com.linencheck.app;
public class ReceiptTest {
 static int count;static void ok(boolean b){if(!b)throw new AssertionError("case "+count);count++;}
 static void bad(Runnable r){boolean reject=false;try{r.run();}catch(RuntimeException e){reject=true;}ok(reject);}
 public static void main(String[] args){
 String p="ST00012|Name=Demo|PersonalAcc=00000000000000000000|BIC=000000000|Sum=12345|PersAcc=123|PaymPeriod=12.2026";
 Receipt a=Receipt.parse(p);ok(a.amount.toPlainString().equals("123.45"));ok(!a.paid);ok(a.account.equals("123"));ok(a.period.equals("12.2026"));
 ok(Receipt.parse(p.replace("|Sum=12345","")).amount==null);bad(()->Receipt.parse(p+"|SUM=9"));bad(()->Receipt.parse(p.replace("12345","-12345")));bad(()->Receipt.parse("https://example.com/payment"));
 String f="t=20261218T0830&s=456.70&fn=0000000000000000&i=1&fp=123456&n=1";
 Receipt b=Receipt.parse(f);ok(b.paid);ok(b.date.equals("2026-12-18"));ok(b.amount.toPlainString().equals("456.70"));ok(b.identity.equals(Receipt.parse(f.replace("456.70","1.00")).identity));
 bad(()->Receipt.parse(f.replace("n=1","n=2")));bad(()->Receipt.parse(f.replace("20261218","20260230")));bad(()->Receipt.parse(f.replace("s=456.70","s=-1")));
 ok(Receipt.gtin("4006381333931"));ok(!Receipt.gtin("4006381333932"));ok(Receipt.gtin("036000291452"));ok(Receipt.barcodeKey("4006381333931","EAN_13").length()==64);bad(()->Receipt.barcodeKey("4006381333932","EAN_13"));bad(()->Receipt.barcodeKey("https://example.com","CODE_128"));bad(()->Receipt.barcodeKey("4006381333931","QR_CODE"));
 ok(Receipt.suggested("Мосэнергосбыт","Электроэнергия за декабрь")[0].equals("ЖКХ"));ok(Receipt.suggested("","Электроэнергия")[1].equals("m_electric"));ok(Receipt.suggested("Аптека","")[0].equals("Здоровье"));ok(Receipt.suggested("","Интернет")[0].equals("Связь"));ok(Receipt.suggested("","Бензин")[1].equals("ui_fuel"));ok(Receipt.suggested("","123456789")[0].equals("Прочее"));ok(Receipt.suggested("Аптека","Интернет")[0].equals("Прочее"));ok(Receipt.suggested("","")[0].equals("Прочее"));
 String[] x={"RU","Region","City","Provider","Water","m3","Order No 1","2026-01","2026-12","2026-12","12.5","50.12345","700"};
 TariffCheck.Result r=check(x);ok(r.expected.toPlainString().equals("626.54"));ok(r.delta.toPlainString().equals("73.46"));
 x[9]="2027-01";bad(()->check(x));x[9]="2026-02";x[6]="";bad(()->check(x));x[6]="Order";x[10]="-1";bad(()->check(x));
 System.out.println("PASS: "+count+" QR and tariff checks");
 }
 static TariffCheck.Result check(String[]x){return TariffCheck.check(x[0],x[1],x[2],x[3],x[4],x[5],x[6],x[7],x[8],x[9],x[10],x[11],x[12]);}
}
