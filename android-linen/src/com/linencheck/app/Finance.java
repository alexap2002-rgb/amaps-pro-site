package com.linencheck.app;
import java.math.*;
import java.time.LocalDate;
public final class Finance {
 static BigDecimal value(String raw,int scale){String s=raw.trim().replace(" ","").replace(',','.');if(!s.matches("[0-9]{1,12}(\\.[0-9]{1,"+scale+"})?"))throw new IllegalArgumentException("Введите неотрицательное число");return new BigDecimal(s);}
 static BigDecimal amount(String raw){return value(raw,2).setScale(2);}
 static BigDecimal rate(String raw){BigDecimal r=value(raw,3);if(r.compareTo(new BigDecimal("100"))>0)throw new IllegalArgumentException("Ставка от 0 до 100%");return r;}
 static BigDecimal mul(BigDecimal a,BigDecimal r){return a.multiply(r).divide(new BigDecimal("100"),2,RoundingMode.HALF_UP);}
 static BigDecimal[] vat(BigDecimal a,BigDecimal r,boolean included){BigDecimal tax=included?a.multiply(r).divide(new BigDecimal("100").add(r),2,RoundingMode.HALF_UP):mul(a,r);return included?new BigDecimal[]{a.subtract(tax),tax,a}:new BigDecimal[]{a,tax,a.add(tax)};}
 static String date(String s){if(!s.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))throw new IllegalArgumentException("Дата ГГГГ-ММ-ДД");return LocalDate.parse(s).toString();}
}
