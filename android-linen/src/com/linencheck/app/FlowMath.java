package com.linencheck.app;
import java.math.*;
import java.time.*;
import java.util.*;
final class FlowMath{
 static BigDecimal cash(BigDecimal income,BigDecimal paid){return income.subtract(paid);}
 static BigDecimal remaining(BigDecimal limit,BigDecimal total){return limit.subtract(total);}
 static BigDecimal afterBills(BigDecimal income,BigDecimal paid,BigDecimal due){return income.subtract(paid).subtract(due);}
 static int dueCount(String id,LocalDate due,LocalDate end,String period,int anchor,Set<String> paid){
  int count=0,steps=0;while(due!=null&&!due.isAfter(end)){if(++steps>11000)throw new IllegalArgumentException("Schedule too long");if(!paid.contains(PaymentMath.key(id,due.toString())))count++;due=PaymentMath.next(due,period,anchor);}return count;
 }
 static String limitKey(String month,String group){YearMonth.parse(month);if(group==null||group.trim().isEmpty()||group.length()>120||group.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException();return "limit:"+month+":"+group;}
 static boolean validLimitKey(String key){try{return key.startsWith("limit:")&&key.length()>14&&key.charAt(13)==':'&&limitKey(key.substring(6,13),key.substring(14)).equals(key);}catch(Exception e){return false;}}
 static BigDecimal difference(BigDecimal current,BigDecimal previous){return current.subtract(previous);}
}
