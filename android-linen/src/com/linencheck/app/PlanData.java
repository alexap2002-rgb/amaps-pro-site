package com.linencheck.app;
final class PlanData{
 static final String[] KEYS={"fc_plan_free","fc_plan_plus","fc_plan_business","fc_plan_pro"};
 static final String[] DESC={"fc_free_desc","fc_plus_desc","fc_business_desc","fc_pro_desc"};
 static final String[] PRICES={"0 ₽","199 ₽","1 490 ₽","4 990 ₽"};
 static int valid(int v){return v>=0&&v<KEYS.length?v:0;}
}
