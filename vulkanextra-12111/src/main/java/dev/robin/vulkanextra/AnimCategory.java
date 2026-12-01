package dev.robin.vulkanextra;

public interface AnimCategory {
    void vulkanextra$setCategory(String key);

    static String of(String path) {
        if (path.contains("water") || path.contains("kelp") || path.contains("seagrass") || path.contains("sea_") || path.contains("prismarine") || path.contains("conduit")) return "a_water";
        if (path.contains("lava") || path.contains("magma")) return "a_lava";
        if (path.contains("fire") || path.contains("campfire")) return "a_fire";
        if (path.contains("portal") || path.contains("gateway")) return "a_portal";
        return "a_other";
    }
}
