package com.antipulse.mod.modules;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ModuleManager {
    public static final Map<String, Boolean> MODULES = new LinkedHashMap<>();

    static {
        MODULES.put("AntiPulse Hub", true);
        MODULES.put("TargetHUD", true);
        MODULES.put("ArrayList", true);
        MODULES.put("Keystrokes", true);
        MODULES.put("ArmorHUD", true);
        MODULES.put("PulseHit", true);
        MODULES.put("SwingAnimation", true);
        MODULES.put("ChinaHat", true);
        MODULES.put("Trails", true);
        MODULES.put("PotatoMode", false);
    }

    public static boolean isEnabled(String name) {
        return MODULES.getOrDefault(name, false);
    }

    public static void toggle(String name) {
        if (MODULES.containsKey(name)) {
            MODULES.put(name, !MODULES.get(name));
        }
    }

    public static List<String> getEnabledModules() {
        return MODULES.entrySet().stream()
                .filter(Map.Entry::getValue)
                .map(Map.Entry::getKey)
                .toList();
    }
}
