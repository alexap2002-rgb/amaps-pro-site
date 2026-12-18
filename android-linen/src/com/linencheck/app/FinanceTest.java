package com.linencheck.app;
import java.math.*;
public class FinanceTest {
 static void eq(BigDecimal a,String b){if(a.compareTo(new BigDecimal(b))!=0)throw new AssertionError(a+" != "+b);}
 static void bad(Runnable r){try{r.run();throw new AssertionError("invalid accepted");}catch(IllegalArgumentException|java.time.DateTimeException e){}}
 public static void main(String[] args){
  BigDecimal[] a=Finance.vat(Finance.amount("1000"),Finance.rate("22"),false);eq(a[0],"1000");eq(a[1],"220");eq(a[2],"1220");
  a=Finance.vat(Finance.amount("1220"),Finance.rate("22"),true);eq(a[0],"1000");eq(a[1],"220");eq(a[2],"1220");
  a=Finance.vat(Finance.amount("100"),Finance.rate("0"),true);eq(a[1],"0");eq(a[0],"100");
  eq(Finance.mul(Finance.amount("10,05"),Finance.rate("10")),"1.01");
  bad(()->Finance.rate("101"));bad(()->Finance.amount("-1"));bad(()->Finance.rate("abc"));bad(()->Finance.date("2026-02-30"));
  if(!Finance.date("2028-02-29").equals("2028-02-29"))throw new AssertionError("date");eq(Finance.amount("1 249,50"),"1249.50");
  System.out.println("PASS: 10 VAT, tax arithmetic, and personal expense validation scenarios");
 }
}
