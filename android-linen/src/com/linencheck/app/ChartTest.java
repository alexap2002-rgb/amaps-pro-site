package com.linencheck.app;
import java.math.*;
public class ChartTest {
 static int count;static void check(boolean v){if(!v)throw new AssertionError("Chart scenario "+count);count++;}
 static BigDecimal[] a(String... v){BigDecimal[] b=new BigDecimal[v.length];for(int i=0;i<v.length;i++)b[i]=v[i]==null?null:new BigDecimal(v[i]);return b;}
 static boolean eq(double a,double b){return Math.abs(a-b)<0.0000001;}
 public static void main(String[] args){
  check(ChartMath.parts(a()).length==0);check(eq(ChartMath.parts(a("0","0"))[0],0));check(eq(ChartMath.parts(a("10","30"))[0],.25));check(eq(ChartMath.parts(a("10","30"))[1],.75));check(eq(ChartMath.parts(a("-2","8",null))[1],1));check(eq(ChartMath.normalized(a("1","4","0"))[0],.25));check(eq(ChartMath.normalized(a("1","4","0"))[1],1));check(eq(ChartMath.normalized(a("0","0"))[1],0));check(eq(ChartMath.normalized(a("99999999999999999999","49999999999999999999"))[1],.5));check(eq(ChartMath.parts(a("0.01","0.02","0.07"))[2],.7));System.out.println("PASS: "+count+" chart scaling scenarios");
 }
}
