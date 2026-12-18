package com.linencheck.app;
import java.math.BigDecimal;
public final class AuditTest {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static String[] d(){return Audit.SAMPLE.clone();}
 public static void main(String[] args){
  Audit.Result r=Audit.check(d());check(r.over.compareTo(new BigDecimal("875"))==0&&r.comparable==2&&r.issues==2,"demo");
  String[] s=d();s[2]+="\nЛаванда;2026-11;простыни;кг;С1-1;105;75;7875";r=Audit.check(s);check(r.comparable==1&&r.over.signum()==0,"duplicate");
  s=d();s[2]=s[2].replace("7875","7876");check(Audit.check(s).comparable==1,"multiply");
  s=d();s[0]+="\nЛаванда;2026-11;простыни;кг;70";check(Audit.check(s).comparable==1,"duplicate rate");
  s=d();s[1]=s[1].replace("\nЛаванда;2026-11;простыни;кг;Н1-1;100","");check(Audit.check(s).comparable==1,"missing delivery");
  s=d();s[2]=s[2].replace("105;75;7875","100;70;7000");r=Audit.check(s);check(r.over.signum()==0&&r.issues==1,"match");
  s=d();s[2]=s[2].replace("105;75;7875","100;60;6000");r=Audit.check(s);check(r.under.compareTo(new BigDecimal("1000"))==0,"negative delta");
  s=d();s[2]=s[2].replace("105;75;7875","0;75;100");check(Audit.check(s).comparable==1,"zero");
  s=d();s[2]=s[2].replace("105;75;7875","100;xx;7000");check(Audit.check(s).comparable==1,"invalid value");
  s=d();s[2]=s[2].replace("простыни;кг","простыни;т");check(Audit.check(s).comparable==1,"unit");
  s=d();s[2]=s[2].replace("2026-11;простыни","2026-12;простыни");check(Audit.check(s).comparable==1,"period");
  check(Audit.parse(Audit.HEAD[0]+"\n\"A;B\";2026-11;item;кг;12,50",0).get(0)[0].equals("A;B"),"CSV quoted");
  check(Audit.export(Audit.check(d()),true).contains("ДЕМО")&&Audit.export(Audit.check(d()),true).contains("Н1-1"),"report trace");
  System.out.println("PASS: 13 financial and input scenarios");
 }
}
