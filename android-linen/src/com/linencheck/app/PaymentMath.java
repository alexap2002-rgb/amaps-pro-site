package com.linencheck.app;
import java.time.*;
final class PaymentMath {
 static final String[] PERIODS={"once","weekly","monthly","yearly"};
 static LocalDate next(LocalDate due,String period,int anchor){
  if(anchor<1||anchor>31)throw new IllegalArgumentException();
  switch(period){case "once":return null;case "weekly":return due.plusWeeks(1);case "monthly":{YearMonth m=YearMonth.from(due).plusMonths(1);return m.atDay(Math.min(anchor,m.lengthOfMonth()));}case "yearly":{YearMonth m=YearMonth.from(due).plusYears(1);return m.atDay(Math.min(anchor,m.lengthOfMonth()));}default:throw new IllegalArgumentException();}
 }
 static LocalDate unpaid(String id,LocalDate due,String period,int anchor,java.util.Set<String> paid){
  next(due,period,anchor);
  while(due!=null&&paid.contains(key(id,due.toString())))due=next(due,period,anchor);
  return due;
 }
 static String key(String id,String due){return id+"@"+due;}
 static String digit(String s,String k){if(k.equals("⌫"))return s.length()==0?"":s.substring(0,s.length()-1);if(k.equals("."))return s.contains(".")?s:(s.isEmpty()?"0.":s+".");if(!k.matches("[0-9]"))return s;int p=s.indexOf('.');if(p>=0&&s.length()-p>2||p<0&&s.length()>=12)return s;return s.equals("0")?k:s+k;}
}
