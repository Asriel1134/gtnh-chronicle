package dev.chronicle;

import java.lang.reflect.*;
import java.util.*;

public final class TechTest {
    private static int checked;
    private static void ok(boolean flag) {
        if (!flag) throw new AssertionError("tech check " + (checked+1));
        checked++;
    }
    private static Map<String,Object> data(Object... kv) {
        Map<String,Object> out = new LinkedHashMap<>();
        for(int i=0;i<kv.length;i+=2) out.put((String)kv[i],kv[i+1]);
        return out;
    }
    private static Map<String,?> rules(String field) throws Exception {
        Field f=Tech.class.getDeclaredField(field);f.setAccessible(true);
        @SuppressWarnings("unchecked") Map<String,?> rules=(Map<String,?>) f.get(null);
        return rules;
    }
    public static void main(String[] args) throws Exception {
        ok(rules("QUESTS").size()==50);
        ok(rules("ITEMS").size()==35);
        Set<Object> ids=new HashSet<>();
        for(String q:rules("QUESTS").keySet()) {
            ok(UUID.fromString(q).toString().equals(q));
            Map<String,Object> r=Tech.detect("quest_completion_observed",data("quest_id",q));
            ok(r!=null && ids.add(r.get("rule_id")));
            ok(r.get("source").toString().contains("3d40134d616edcde87d4d42d434e2b7d0617fdeb"));
            ok("quest_completion_visible_not_actual_completion_instant".equals(r.get("evidence_scope")));
            ok(Tech.detect("quest_baseline",data("quest_id",q))==null);
        }
        for(String key:rules("ITEMS").keySet()) {
            int at=key.lastIndexOf('@');
            String item=key.substring(0,at); int meta=Integer.parseInt(key.substring(at+1));
            Map<String,Object> argsMap=data("item",item,"meta",meta);
            Map<String,Object> r=Tech.detect("inventory_first_observed",argsMap);
            ok(r!=null && ids.add(r.get("rule_id")));
            ok("item_seen_not_stage_unlock_or_production_confirmation".equals(r.get("evidence_scope")));
            ok(Tech.detect("crafting_callback_observed",argsMap).get("rule_id").equals(r.get("rule_id")));
            ok(Tech.detect("inventory_stockpile_observed",argsMap)==null);
            ok(Tech.detect("inventory_first_observed",data("item",item,"meta",String.valueOf(meta)))==null);
            ok(Tech.detect("inventory_first_observed",data("item",item,"meta",Double.valueOf(meta+0.5)))==null);
            ok(Tech.detect("inventory_first_observed",data("item",item,"meta",Long.valueOf(meta+65536L)))==null);
        }
        ok(Tech.detect("quest_completion_observed",data("quest_id","00000000-0000-0000-0000-123456789012"))==null);
        ok(Tech.detect("inventory_first_observed",data("item","gregtech:gt.blockmachines","meta",99999))==null);
        ok(Tech.detect("inventory_first_observed",data("item","minecraft:dirt","meta",0,"display_name","Stargate Base"))==null);
        ok(Tech.detect("inventory_first_observed",data("item","gregtech:gt.blockmachines"))==null);
        ok(Tech.detect(null,null)==null);
        Map<String,Object> result=Tech.detect("inventory_first_observed",data("item","gregtech:gt.blockmachines","meta",106));
        try {result.put("extra",1);throw new AssertionError("mutable result");} catch (UnsupportedOperationException expected){checked++;}
        System.out.println("Tech tests passed: "+checked+" checks");
    }
}
