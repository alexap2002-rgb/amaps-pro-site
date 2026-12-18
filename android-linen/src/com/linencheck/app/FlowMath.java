package com.linencheck.app;
import java.math.*;
final class FlowMath{
 static BigDecimal cash(BigDecimal income,BigDecimal paid){return income.subtract(paid);}
 static BigDecimal remaining(BigDecimal limit,BigDecimal total){return limit.subtract(total);}
 static BigDecimal difference(BigDecimal current,BigDecimal previous){return current.subtract(previous);}
}
