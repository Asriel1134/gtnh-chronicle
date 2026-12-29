package dev.chronicle;

import java.util.*;

/**
 * Curated documentary candidates, not an age or a server-state detector.
 * Exact quest UUID or exact registered item + meta only; no localized-name
 * matching, no NBT access, no inferred machine structure or recipes.
 */
final class Tech {
    private static final String SOURCE_ROOT =
        "https://github.com/GTNewHorizons/GT-New-Horizons-Modpack/blob/3d40134d616edcde87d4d42d434e2b7d0617fdeb/config/betterquesting/DefaultQuests/Quests/";
    private static final class Rule {
        final String id,title,tier,source;
        Rule(String id,String title,String tier,String path) {
            this.id=id; this.title=title; this.tier=tier; this.source=SOURCE_ROOT+path;
        }
    }
    private static final Map<String,Rule> QUESTS = new HashMap<>();
    private static final Map<String,Rule> ITEMS = new HashMap<>();
    private static void quest(String uuid,String id,String title,String tier,String source) {
        if (QUESTS.put(uuid, new Rule("quest:"+id,title,tier,source))!=null)
            throw new IllegalArgumentException("Duplicate quest rule");
    }
    private static void item(String item,int meta,String id,String title,String tier,String source) {
        if (ITEMS.put(item+"@"+meta, new Rule("item:"+id,title,tier,source))!=null)
            throw new IllegalArgumentException("Duplicate item rule");
    }
    static {
        // BEGIN pinned catalog
        quest("04a27f21-d9c7-47a8-9d78-b0ba367cb23e","ae2","任务：AE2 存储网络起步","AE2","AppliedEnergisti-AAAAAAAAAAAAAAAAAAAAIw==/StartingYourAE2J-BKJ_IdnHR6ideLC6NnyyPg==.json");
        quest("00000000-0000-0000-0000-000000000a0e","stargate_base","任务：星门基座","Endgame","EndgameGoals-AAAAAAAAAAAAAAAAAAAAHQ==/StargateBase-AAAAAAAAAAAAAAAAAAAKDg==.json");
        item("SGCraft:stargateBase",0,"stargate_base","物品线索：星门基座","Endgame","EndgameGoals-AAAAAAAAAAAAAAAAAAAAHQ==/StargateBase-AAAAAAAAAAAAAAAAAAAKDg==.json");
        quest("00000000-0000-0000-0000-000000000a25","stargate_control","任务：星门控制装置","Endgame","EndgameGoals-AAAAAAAAAAAAAAAAAAAAHQ==/StargateCommand-AAAAAAAAAAAAAAAAAAAKJQ==.json");
        quest("ef023b56-e2ca-45ee-a5a8-0269b9828a26","tier_uxv","任务：UXV 阶段任务","UXV","EndgameGoals-AAAAAAAAAAAAAAAAAAAAHQ==/Tier13UXV-7wI7VuLKRe6lqAJpuYKKJg==.json");
        item("gregtech:gt.blockmachines",11233,"tier_uxv","物品线索：UXV 阶段任务所需机器","UXV","EndgameGoals-AAAAAAAAAAAAAAAAAAAAHQ==/Tier13UXV-7wI7VuLKRe6lqAJpuYKKJg==.json");
        quest("00000000-0000-0000-0000-000000000584","assembly_line","任务：装配线控制器","IV","MultiblockGoals-AAAAAAAAAAAAAAAAAAAADA==/AssemblyLine-AAAAAAAAAAAAAAAAAAAFhA==.json");
        item("gregtech:gt.blockmachines",1170,"assembly_line","物品线索：装配线控制器","IV","MultiblockGoals-AAAAAAAAAAAAAAAAAAAADA==/AssemblyLine-AAAAAAAAAAAAAAAAAAAFhA==.json");
        quest("00000000-0000-0000-0000-000000000230","railcraft_steam","任务：Railcraft 大型锅炉","Steam","MultiblockGoals-AAAAAAAAAAAAAAAAAAAADA==/RailcraftSteamPo-AAAAAAAAAAAAAAAAAAACMA==.json");
        quest("00000000-0000-0000-0000-0000000002bb","coke_array","任务：焦炉阵列规划","Steam","MultiblockGoals-AAAAAAAAAAAAAAAAAAAADA==/WhyOneCokeOvenWh-AAAAAAAAAAAAAAAAAAACuw==.json");
        quest("00000000-0000-0000-0000-000000000430","moon_arrival","任务：月球探索任务","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/MoonArrival-AAAAAAAAAAAAAAAAAAAEMA==.json");
        quest("00000000-0000-0000-0000-00000000032a","rocket_1","任务：1 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier1-AAAAAAAAAAAAAAAAAAADKg==.json");
        item("GalacticraftCore:item.spaceship",0,"rocket_1","物品线索：1 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier1-AAAAAAAAAAAAAAAAAAADKg==.json");
        quest("00000000-0000-0000-0000-000000000595","rocket_2","任务：2 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier2-AAAAAAAAAAAAAAAAAAAFlQ==.json");
        item("GalacticraftMars:item.spaceshipTier2",0,"rocket_2","物品线索：2 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier2-AAAAAAAAAAAAAAAAAAAFlQ==.json");
        quest("00000000-0000-0000-0000-0000000005ae","rocket_3","任务：3 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier3-AAAAAAAAAAAAAAAAAAAFrg==.json");
        item("GalacticraftMars:item.itemTier3Rocket",0,"rocket_3","物品线索：3 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier3-AAAAAAAAAAAAAAAAAAAFrg==.json");
        quest("00000000-0000-0000-0000-0000000005ff","rocket_4","任务：4 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier4-AAAAAAAAAAAAAAAAAAAF_w==.json");
        item("GalaxySpace:item.Tier4Rocket",0,"rocket_4","物品线索：4 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier4-AAAAAAAAAAAAAAAAAAAF_w==.json");
        quest("00000000-0000-0000-0000-0000000006be","rocket_5","任务：5 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier5-AAAAAAAAAAAAAAAAAAAGvg==.json");
        item("GalaxySpace:item.Tier5Rocket",0,"rocket_5","物品线索：5 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier5-AAAAAAAAAAAAAAAAAAAGvg==.json");
        quest("00000000-0000-0000-0000-000000000a50","rocket_6","任务：6 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier6-AAAAAAAAAAAAAAAAAAAKUA==.json");
        item("GalaxySpace:item.Tier6Rocket",0,"rocket_6","物品线索：6 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier6-AAAAAAAAAAAAAAAAAAAKUA==.json");
        quest("00000000-0000-0000-0000-000000000a52","rocket_7","任务：7 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier7-AAAAAAAAAAAAAAAAAAAKUg==.json");
        item("GalaxySpace:item.Tier7Rocket",0,"rocket_7","物品线索：7 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier7-AAAAAAAAAAAAAAAAAAAKUg==.json");
        quest("00000000-0000-0000-0000-000000000a54","rocket_8","任务：8 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier8-AAAAAAAAAAAAAAAAAAAKVA==.json");
        item("GalaxySpace:item.Tier8Rocket",0,"rocket_8","物品线索：8 阶火箭","Space","SpaceRace-AAAAAAAAAAAAAAAAAAAAIg==/RocketTier8-AAAAAAAAAAAAAAAAAAAKVA==.json");
        quest("00000000-0000-0000-0000-000000000041","steel","任务：炼钢里程碑","Steam","Tier05Steam-AAAAAAAAAAAAAAAAAAAAAg==/Blastoff-AAAAAAAAAAAAAAAAAAAAQQ==.json");
        item("gregtech:gt.metaitem.01",11305,"steel","物品线索：钢锭","Steam","Tier05Steam-AAAAAAAAAAAAAAAAAAAAAg==/Blastoff-AAAAAAAAAAAAAAAAAAAAQQ==.json");
        quest("00000000-0000-0000-0000-000000000032","steam_macerator","任务：蒸汽研磨机","Steam","Tier05Steam-AAAAAAAAAAAAAAAAAAAAAg==/Maceratorv10-AAAAAAAAAAAAAAAAAAAAMg==.json");
        item("gregtech:gt.blockmachines",106,"steam_macerator","物品线索：蒸汽研磨机","Steam","Tier05Steam-AAAAAAAAAAAAAAAAAAAAAg==/Maceratorv10-AAAAAAAAAAAAAAAAAAAAMg==.json");
        quest("00000000-0000-0000-0000-00000000003f","steam_furnace","任务：蒸汽熔炉","Steam","Tier05Steam-AAAAAAAAAAAAAAAAAAAAAg==/UsingSteamtoCook-AAAAAAAAAAAAAAAAAAAAPw==.json");
        item("gregtech:gt.blockmachines",103,"steam_furnace","物品线索：蒸汽熔炉","Steam","Tier05Steam-AAAAAAAAAAAAAAAAAAAAAg==/UsingSteamtoCook-AAAAAAAAAAAAAAAAAAAAPw==.json");
        quest("00000000-0000-0000-0000-00000000002c","steam","任务：蒸汽时代入门","Steam","Tier05Steam-AAAAAAAAAAAAAAAAAAAAAg==/WelcometoTier05S-AAAAAAAAAAAAAAAAAAAALA==.json");
        item("gregtech:gt.blockmachines",100,"steam","物品线索：蒸汽时代任务所需机器","Steam","Tier05Steam-AAAAAAAAAAAAAAAAAAAAAg==/WelcometoTier05S-AAAAAAAAAAAAAAAAAAAALA==.json");
        quest("5c004ad6-5942-4e86-ba28-a705e59ebd18","coke_automation","任务：焦炉自动化","Stone","Tier0StoneAge-AAAAAAAAAAAAAAAAAAAAAQ==/AutomatedCokeOve-XABK1llCToa6KKcF5Z69GA==.json");
        item("gregtech:gt.blockmachines",237,"coke_automation","物品线索：焦炉自动化任务所需机器","Stone","Tier0StoneAge-AAAAAAAAAAAAAAAAAAAAAQ==/AutomatedCokeOve-XABK1llCToa6KKcF5Z69GA==.json");
        quest("00000000-0000-0000-0000-00000000001b","charcoal","任务：木炭燃料","Stone","Tier0StoneAge-AAAAAAAAAAAAAAAAAAAAAQ==/FinallySomePower-AAAAAAAAAAAAAAAAAAAAGw==.json");
        quest("00000000-0000-0000-0000-000000000023","bronze","任务：青铜冶炼","Stone","Tier0StoneAge-AAAAAAAAAAAAAAAAAAAAAQ==/MakingBronze-AAAAAAAAAAAAAAAAAAAAIw==.json");
        item("gregtech:gt.metaitem.01",11300,"bronze","物品线索：青铜冶炼","Stone","Tier0StoneAge-AAAAAAAAAAAAAAAAAAAAAQ==/MakingBronze-AAAAAAAAAAAAAAAAAAAAIw==.json");
        quest("93d3c0dd-bba1-4ef2-b510-9a4f7c0f1902","tier_uev","任务：UEV 阶段任务","UEV","Tier10UEV-D_aFb1hFQH2PDkN0_KvAEQ==/Tier10UEV-k9PA3buhTvK1EJpPfA8ZAg==.json");
        item("gregtech:gt.blockmachines",11230,"tier_uev","物品线索：UEV 阶段任务所需机器","UEV","Tier10UEV-D_aFb1hFQH2PDkN0_KvAEQ==/Tier10UEV-k9PA3buhTvK1EJpPfA8ZAg==.json");
        quest("bbed58f9-e43e-4cbc-b0f9-61a2e4412754","tier_uiv","任务：UIV 阶段任务","UIV","Tier11UIV-ytf2QCzUSk6ihcYeRbwblw==/Tier11UIV-u-1Y-eQ-TLyw-WGi5EEnVA==.json");
        item("gregtech:gt.blockmachines",11231,"tier_uiv","物品线索：UIV 阶段任务所需机器","UIV","Tier11UIV-ytf2QCzUSk6ihcYeRbwblw==/Tier11UIV-u-1Y-eQ-TLyw-WGi5EEnVA==.json");
        quest("8e55efaa-a808-43f0-ab85-adad5b480442","tier_umv","任务：UMV 阶段任务","UMV","Tier12UMV-l37V2WvbSHGZQ5oMgAfBuw==/Tier12UMV-jlXvqqgIQ_Crha2tW0gEQg==.json");
        item("gregtech:gt.blockmachines",11232,"tier_umv","物品线索：UMV 阶段任务所需机器","UMV","Tier12UMV-l37V2WvbSHGZQ5oMgAfBuw==/Tier12UMV-jlXvqqgIQ_Crha2tW0gEQg==.json");
        quest("00000000-0000-0000-0000-00000000031b","circuit_assembler","任务：基础电路组装机","LV","Tier1LV-AAAAAAAAAAAAAAAAAAAAAw==/BasicCircuitAsse-AAAAAAAAAAAAAAAAAAADGw==.json");
        item("gregtech:gt.blockmachines",1180,"circuit_assembler","物品线索：基础电路组装机","LV","Tier1LV-AAAAAAAAAAAAAAAAAAAAAw==/BasicCircuitAsse-AAAAAAAAAAAAAAAAAAADGw==.json");
        quest("00000000-0000-0000-0000-00000000005e","electric_macerator","任务：电动研磨","LV","Tier1LV-AAAAAAAAAAAAAAAAAAAAAw==/ElectricMacerato-AAAAAAAAAAAAAAAAAAAAXg==.json");
        quest("00000000-0000-0000-0000-000000000297","electric_steel","任务：钢材规模化生产任务","LV","Tier1LV-AAAAAAAAAAAAAAAAAAAAAw==/FasterSteelProdu-AAAAAAAAAAAAAAAAAAAClw==.json");
        quest("00000000-0000-0000-0000-000000000058","lv","任务：LV 电气时代入门","LV","Tier1LV-AAAAAAAAAAAAAAAAAAAAAw==/WelcometoTier1LV-AAAAAAAAAAAAAAAAAAAAWA==.json");
        quest("00000000-0000-0000-0000-000000000229","diesel","任务：柴油制备","MV","Tier2MV-AAAAAAAAAAAAAAAAAAAABA==/DieselFuel-AAAAAAAAAAAAAAAAAAACKQ==.json");
        item("gregtech:gt.metaitem.01",30708,"diesel","物品线索：柴油制备","MV","Tier2MV-AAAAAAAAAAAAAAAAAAAABA==/DieselFuel-AAAAAAAAAAAAAAAAAAACKQ==.json");
        quest("00000000-0000-0000-0000-0000000002f7","polyethylene","任务：聚乙烯化工","MV","Tier2MV-AAAAAAAAAAAAAAAAAAAABA==/MoltenPolyethyle-AAAAAAAAAAAAAAAAAAAC9w==.json");
        item("gregtech:gt.metaitem.99",874,"polyethylene","物品线索：聚乙烯化工","MV","Tier2MV-AAAAAAAAAAAAAAAAAAAABA==/MoltenPolyethyle-AAAAAAAAAAAAAAAAAAAC9w==.json");
        quest("00000000-0000-0000-0000-0000000002f1","stainless","任务：高炉不锈钢","MV","Tier2MV-AAAAAAAAAAAAAAAAAAAABA==/StainlessSteelEB-AAAAAAAAAAAAAAAAAAAC8Q==.json");
        item("gregtech:gt.metaitem.01",11306,"stainless","物品线索：高炉不锈钢","MV","Tier2MV-AAAAAAAAAAAAAAAAAAAABA==/StainlessSteelEB-AAAAAAAAAAAAAAAAAAAC8Q==.json");
        quest("00000000-0000-0000-0000-0000000005d6","ebf_upgrade","任务：高炉加速改造","MV","Tier2MV-AAAAAAAAAAAAAAAAAAAABA==/StainlessTakingT-AAAAAAAAAAAAAAAAAAAF1g==.json");
        quest("00000000-0000-0000-0000-00000000047c","tier_mv","任务：MV 阶段任务","MV","Tier2MV-AAAAAAAAAAAAAAAAAAAABA==/Tier2MV-AAAAAAAAAAAAAAAAAAAEfA==.json");
        item("gregtech:gt.blockmachines",12,"tier_mv","物品线索：MV 阶段任务所需机器","MV","Tier2MV-AAAAAAAAAAAAAAAAAAAABA==/Tier2MV-AAAAAAAAAAAAAAAAAAAEfA==.json");
        quest("00000000-0000-0000-0000-0000000000a0","tier_hv","任务：HV 阶段任务","HV","Tier3HV-AAAAAAAAAAAAAAAAAAAABQ==/Tier3HV-AAAAAAAAAAAAAAAAAAAAoA==.json");
        item("gregtech:gt.blockmachines",13,"tier_hv","物品线索：HV 阶段任务所需机器","HV","Tier3HV-AAAAAAAAAAAAAAAAAAAABQ==/Tier3HV-AAAAAAAAAAAAAAAAAAAAoA==.json");
        quest("00000000-0000-0000-0000-00000000035c","titanium","任务：钛冶炼","HV","Tier3HV-AAAAAAAAAAAAAAAAAAAABQ==/TitaniumFinally-AAAAAAAAAAAAAAAAAAADXA==.json");
        item("gregtech:gt.metaitem.01",11028,"titanium","物品线索：钛冶炼","HV","Tier3HV-AAAAAAAAAAAAAAAAAAAABQ==/TitaniumFinally-AAAAAAAAAAAAAAAAAAADXA==.json");
        quest("00000000-0000-0000-0000-0000000000b0","tier_ev","任务：EV 阶段任务","EV","Tier4EV-AAAAAAAAAAAAAAAAAAAABg==/Tier4EV-AAAAAAAAAAAAAAAAAAAAsA==.json");
        item("gregtech:gt.blockmachines",14,"tier_ev","物品线索：EV 阶段任务所需机器","EV","Tier4EV-AAAAAAAAAAAAAAAAAAAABg==/Tier4EV-AAAAAAAAAAAAAAAAAAAAsA==.json");
        quest("00000000-0000-0000-0000-00000000035d","tungstensteel","任务：钨钢冶炼","EV","Tier4EV-AAAAAAAAAAAAAAAAAAAABg==/Tungstensteel-AAAAAAAAAAAAAAAAAAADXQ==.json");
        item("gregtech:gt.metaitem.01",11316,"tungstensteel","物品线索：钨钢冶炼","EV","Tier4EV-AAAAAAAAAAAAAAAAAAAABg==/Tungstensteel-AAAAAAAAAAAAAAAAAAADXQ==.json");
        quest("00000000-0000-0000-0000-0000000000d5","tier_iv","任务：IV 阶段任务","IV","Tier5IV-AAAAAAAAAAAAAAAAAAAABw==/Tier5IV-AAAAAAAAAAAAAAAAAAAA1Q==.json");
        item("gregtech:gt.blockmachines",15,"tier_iv","物品线索：IV 阶段任务所需机器","IV","Tier5IV-AAAAAAAAAAAAAAAAAAAABw==/Tier5IV-AAAAAAAAAAAAAAAAAAAA1Q==.json");
        quest("00000000-0000-0000-0000-000000000683","naquadah","任务：硅岩锭","IV","Tier5IV-AAAAAAAAAAAAAAAAAAAABw==/YourFirstNaquada-AAAAAAAAAAAAAAAAAAAGgw==.json");
        item("gregtech:gt.metaitem.01",11324,"naquadah","物品线索：硅岩锭","IV","Tier5IV-AAAAAAAAAAAAAAAAAAAABw==/YourFirstNaquada-AAAAAAAAAAAAAAAAAAAGgw==.json");
        quest("00000000-0000-0000-0000-0000000004bc","fusion_start","任务：核聚变装置","LuV","Tier6LuV-AAAAAAAAAAAAAAAAAAAACA==/StartingFusion-AAAAAAAAAAAAAAAAAAAEvA==.json");
        quest("00000000-0000-0000-0000-0000000005d5","tier_luv","任务：LuV 阶段任务","LuV","Tier6LuV-AAAAAAAAAAAAAAAAAAAACA==/Tier6LuV-AAAAAAAAAAAAAAAAAAAF1Q==.json");
        item("gregtech:gt.blockmachines",16,"tier_luv","物品线索：LuV 阶段任务所需机器","LuV","Tier6LuV-AAAAAAAAAAAAAAAAAAAACA==/Tier6LuV-AAAAAAAAAAAAAAAAAAAF1Q==.json");
        quest("00000000-0000-0000-0000-0000000004ad","fusion_mk2","任务：第二代核聚变反应堆","ZPM","Tier7ZPM-AAAAAAAAAAAAAAAAAAAAHg==/FusionReactorMKI-AAAAAAAAAAAAAAAAAAAErQ==.json");
        quest("00000000-0000-0000-0000-000000000a32","tier_zpm","任务：ZPM 阶段任务","ZPM","Tier7ZPM-AAAAAAAAAAAAAAAAAAAAHg==/Tier7ZPM-AAAAAAAAAAAAAAAAAAAKMg==.json");
        item("gregtech:gt.blockmachines",17,"tier_zpm","物品线索：ZPM 阶段任务所需机器","ZPM","Tier7ZPM-AAAAAAAAAAAAAAAAAAAAHg==/Tier7ZPM-AAAAAAAAAAAAAAAAAAAKMg==.json");
        quest("00000000-0000-0000-0000-0000000004b2","fusion_advanced","任务：高级聚变产物","UV","Tier8UV-AAAAAAAAAAAAAAAAAAAALQ==/IPutFusioninYour-AAAAAAAAAAAAAAAAAAAEsg==.json");
        quest("00000000-0000-0000-0000-000000000a35","tier_uv","任务：UV 阶段任务","UV","Tier8UV-AAAAAAAAAAAAAAAAAAAALQ==/Tier8UV-AAAAAAAAAAAAAAAAAAAKNQ==.json");
        item("gregtech:gt.blockmachines",18,"tier_uv","物品线索：UV 阶段任务所需机器","UV","Tier8UV-AAAAAAAAAAAAAAAAAAAALQ==/Tier8UV-AAAAAAAAAAAAAAAAAAAKNQ==.json");
        quest("00000000-0000-0000-0000-000000000a38","tier_uhv","任务：UHV 阶段任务","UHV","Tier9UHV-AAAAAAAAAAAAAAAAAAAALg==/Tier9UHV-AAAAAAAAAAAAAAAAAAAKOA==.json");
        item("gregtech:gt.blockmachines",19,"tier_uhv","物品线索：UHV 阶段任务所需机器","UHV","Tier9UHV-AAAAAAAAAAAAAAAAAAAALg==/Tier9UHV-AAAAAAAAAAAAAAAAAAAKOA==.json");
        quest("00000000-0000-0000-0000-000000000bac","distillation","任务：蒸馏塔任务","Oil","WorkingwithOil-AAAAAAAAAAAAAAAAAAAADw==/DistillationTowe-AAAAAAAAAAAAAAAAAAALrA==.json");
        quest("00000000-0000-0000-0000-000000000bab","oil_drill","任务：石油钻机任务","Oil","WorkingwithOil-AAAAAAAAAAAAAAAAAAAADw==/OilDrillingRig-AAAAAAAAAAAAAAAAAAALqw==.json");
        // END pinned catalog
    }
    static Map<String,Object> detect(String eventType,Map<String,Object> d) {
        if (d==null || eventType==null) return null;
        Rule r=null;
        Map<String,Object> out=new LinkedHashMap<>();
        if ("quest_completion_observed".equals(eventType)) {
            Object q=d.get("quest_id");
            if (!(q instanceof String)) return null;
            r=QUESTS.get(q);
            out.put("quest_id",q);
            out.put("evidence","newly_visible_in_client_sync");
            out.put("evidence_scope","quest_completion_visible_not_actual_completion_instant");
        } else if ("inventory_first_observed".equals(eventType) || "crafting_callback_observed".equals(eventType) || "crafting_transaction_observed".equals(eventType)) {
            Object i=d.get("item"), meta=d.get("meta");
            if (!(i instanceof String)|| !(meta instanceof Byte || meta instanceof Short || meta instanceof Integer || meta instanceof Long)) return null;
            long n=((Number)meta).longValue();
            if (n<0 || n>32767) return null;
            r=ITEMS.get(i+"@"+n);
            out.put("item",i);
            out.put("meta",(int)n);
            out.put("evidence","inventory_first_observed".equals(eventType)?"client_inventory":"client_fml_crafting_callback");
            out.put("evidence_scope","item_seen_not_stage_unlock_or_production_confirmation");
        }
        if(r==null) return null;
        out.put("rule_id",r.id);
        out.put("title",r.title);
        out.put("tier",r.tier);
        out.put("source",r.source);
        out.put("source_pack","GTNH 2.9.3 upstream questbook");
        out.put("source_event_type",eventType);
        return Collections.unmodifiableMap(out);
    }
    private Tech(){}
}
