package com.linencheck.app;
import java.math.*;
import java.time.*;
import java.util.*;
final class MeterLogic {
 static final String[] TYPES={"electric","cold","hot","gas"};
 static String required(String value){String v=value==null?"":value.trim();if(v.isEmpty()||v.length()>250)throw new IllegalArgumentException("Required field");return v;}
 static String country(String value){String v=required(value).toUpperCase(Locale.ROOT);if(!Arrays.asList(Locale.getISOCountries()).contains(v))throw new IllegalArgumentException("Country");return v;}
 static String email(String value){String v=required(value);if(!v.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")||v.length()>254)throw new IllegalArgumentException("Email");return v;}
 static String address(String country,String region,String city,String street,String house,String unit){return country(country)+", "+required(region)+", "+required(city)+", "+required(street)+", "+required(house)+(unit==null||unit.trim().isEmpty()?"":", "+required(unit));}
 static String type(String value){if(!Arrays.asList(TYPES).contains(value))throw new IllegalArgumentException("Meter type");return value;}
 static String unit(String type){return type(type).equals("electric")?"kWh":"m³";}
 static String identity(String objectId,String type,String serial){return required(objectId)+"|"+type(type)+"|"+required(serial).toUpperCase(Locale.ROOT);}
 static BigDecimal reading(String value){return Finance.value(value,3);}
 static class Result {final BigDecimal current,usage;final LocalDate date;Result(BigDecimal c,BigDecimal u,LocalDate d){current=c;usage=u;date=d;}}
 static Result read(String previous,String previousDate,String current,String date,LocalDate today){
   LocalDate d=LocalDate.parse(Finance.date(date));if(d.isAfter(today))throw new IllegalArgumentException("Future date");
   BigDecimal c=reading(current);if(previous==null||previous.isEmpty())return new Result(c,null,d);
   LocalDate pd=LocalDate.parse(Finance.date(previousDate));if(!d.isAfter(pd))throw new IllegalArgumentException("Duplicate or earlier date");
   BigDecimal start=reading(previous);if(c.compareTo(start)<0)throw new IllegalArgumentException("Lower reading; register replacement as new meter");
   return new Result(c,c.subtract(start),d);
 }
 static BigDecimal estimate(String objectId,String meterObject,String type,String tariffType,String provider,String source,String rate,String from,String through,String previousDate,Result result){
   if(!required(objectId).equals(required(meterObject))||!type(type).equals(type(tariffType)))throw new IllegalArgumentException("Wrong object or service");
   required(provider);required(source);if(result.usage==null)throw new IllegalArgumentException("No baseline");
   LocalDate lo=LocalDate.parse(Finance.date(from)),hi=LocalDate.parse(Finance.date(through)),pd=LocalDate.parse(Finance.date(previousDate));
   if(hi.isBefore(lo)||!result.date.isAfter(pd)||pd.isBefore(lo)||pd.isAfter(hi)||result.date.isBefore(lo)||result.date.isAfter(hi))throw new IllegalArgumentException("Rate does not cover the whole measurement interval");
   return result.usage.multiply(Finance.value(rate,5)).setScale(2,RoundingMode.HALF_UP);
 }
}
