package com.linencheck.app;
import java.math.*;
import java.time.*;
final class TariffCheck {
 static final class Result {final BigDecimal expected,delta;Result(BigDecimal e,BigDecimal d){expected=e;delta=d;}}
 static Result check(String country,String region,String city,String provider,String service,String unit,String source,String from,String to,String month,String qty,String rate,String billed){
 for(String k:new String[]{country,region,city,provider,service,unit,source})if(k==null||k.trim().isEmpty())throw new IllegalArgumentException("Missing tariff context");
 YearMonth m=YearMonth.parse(month),a=YearMonth.parse(from),b=YearMonth.parse(to);
 if(b.isBefore(a)||m.isBefore(a)||m.isAfter(b))throw new IllegalArgumentException("Tariff outside validity period");
 BigDecimal expected=Finance.value(qty,3).multiply(Finance.value(rate,5)).setScale(2,RoundingMode.HALF_UP);
 return new Result(expected,Finance.amount(billed).subtract(expected));
 }
}
