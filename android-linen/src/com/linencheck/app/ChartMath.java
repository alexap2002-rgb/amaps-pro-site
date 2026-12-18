package com.linencheck.app;
import java.math.*;
final class ChartMath {
 private static BigDecimal positive(BigDecimal v){return v==null||v.signum()<0?BigDecimal.ZERO:v;}
 static double[] parts(BigDecimal[] values){BigDecimal total=BigDecimal.ZERO;for(BigDecimal v:values)total=total.add(positive(v));return scale(values,total);}
 static double[] normalized(BigDecimal[] values){BigDecimal max=BigDecimal.ZERO;for(BigDecimal v:values)max=max.max(positive(v));return scale(values,max);}
 private static double[] scale(BigDecimal[] v,BigDecimal denominator){double[] out=new double[v.length];if(denominator.signum()==0)return out;for(int i=0;i<v.length;i++)out[i]=positive(v[i]).divide(denominator,12,RoundingMode.HALF_UP).doubleValue();return out;}
}
