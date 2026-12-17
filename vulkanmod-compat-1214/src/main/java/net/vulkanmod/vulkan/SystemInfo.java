package net.vulkanmod.vulkan;

import oshi.hardware.CentralProcessor;

public class SystemInfo {
    public static final String cpuInfo;

    static {
        // compat: oshi reads restricted sysfs paths (e.g. /sys/devices/system/cpu/cpufreq/...) to get CPU info.
        // On some Android/launcher sandboxes those reads throw AccessDeniedException, which previously crashed
        // this static initializer (ExceptionInInitializerError) and took the whole game down before it could
        // even open a window. Fall back to a generic label instead of letting that propagate.
        String name;
        try {
            CentralProcessor centralProcessor = new oshi.SystemInfo().getHardware().getProcessor();
            name = String.format("%s", centralProcessor.getProcessorIdentifier().getName()).replaceAll("\\s+", " ");
        } catch (Throwable t) {
            name = "Unknown CPU";
        }
        cpuInfo = name;
    }
}
