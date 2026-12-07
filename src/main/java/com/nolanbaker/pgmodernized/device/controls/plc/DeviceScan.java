package com.nolanbaker.pgmodernized.device.controls.plc;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The PLC's scan of its networks. The computer section is every device the bridge sees with its
 * alias, type, position and methods, each method with its OpenComputers documentation, and for
 * the read methods, the value a call returns right now. The controls section, built by the
 * cabinet with {@link #group}, {@link #tag} and {@link #note}, is every station, port, panel,
 * drive and HMI on the controls jack with the PLC tags that reach it, each read live and marked
 * writable. Built on the server on request and sent to the scan screen as NBT, so the screen
 * needs no computer mod on the client.
 * <p>
 * A method is read on the scan only when it takes no arguments, returns something by its
 * documentation and is named like a getter ({@code get…}, {@code is…}, {@code has…},
 * {@code read…}, {@code can…}); a scan must never press a button or reset a panel by calling it.
 */
public final class DeviceScan {
    private DeviceScan() {}

    public static CompoundTag report(@Nullable DeviceBridge bridge) {
        var report = new CompoundTag();
        var devices = new ListTag();
        if(bridge != null) {
            for(var device : bridge.devices()) {
                var d = new CompoundTag();
                d.putString("Alias", device.alias());
                d.putString("Type", device.type());
                if(device.pos() != null)
                    d.putIntArray("Pos", new int[] {device.pos().getX(), device.pos().getY(), device.pos().getZ()});
                var methods = new ListTag();
                for(int i = 0; i < device.methods().size(); ++i) {
                    String name = device.methods().get(i);
                    String doc = i < device.docs().size() ? device.docs().get(i) : "";
                    var m = new CompoundTag();
                    m.putString("Name", name);
                    m.putString("Doc", doc);
                    if(readable(name, doc)) {
                        String value;
                        try {
                            value = format(bridge.call(device.alias(), name, List.of()));
                        } catch(Exception e) {
                            value = "error: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                        }
                        m.putString("Value", value);
                    }
                    methods.add(m);
                }
                d.put("Methods", methods);
                devices.add(d);
            }
        }
        report.put("Devices", devices);
        return report;
    }

    /** A group in the controls section: a station, a port, the fire alarm panel, a drive, an HMI. Its tags follow with {@link #tag}. */
    public static CompoundTag group(ListTag into, String name, @Nullable String label, @Nullable BlockPos pos) {
        var g = new CompoundTag();
        g.putString("Name", name);
        g.putString("Label", label == null ? "" : label);
        if(pos != null)
            g.putIntArray("Pos", new int[] {pos.getX(), pos.getY(), pos.getZ()});
        g.put("Tags", new ListTag());
        into.add(g);
        return g;
    }

    /** A line under a group with no tag to it: what the device is, or why it has no tags. */
    public static void note(CompoundTag group, String text) {
        var t = new CompoundTag();
        t.putString("Desc", text);
        ((ListTag) group.get("Tags")).add(t);
    }

    /**
     * A PLC tag with its live value and whether the program may write it. A name the cabinet
     * neither reads nor writes right now is left out. The write probe is a NaN value, which
     * the cabinet answers without acting on anything.
     */
    public static void tag(CompoundTag group, PlcProgram.Io io, String name, String description) {
        double value = io.read(name);
        boolean write = io.write(name, Double.NaN);
        if(Double.isNaN(value) && !write)
            return;
        var t = new CompoundTag();
        t.putString("Name", name);
        t.putString("Desc", description);
        if(!Double.isNaN(value))
            t.putString("Value", format(value));
        t.putBoolean("Write", write);
        ((ListTag) group.get("Tags")).add(t);
    }

    /** A line with a value the caller already has: program memory, which the cabinet keeps outside its I/O. */
    public static void entry(CompoundTag group, String name, String description, @Nullable String value, boolean write) {
        var t = new CompoundTag();
        t.putString("Name", name);
        t.putString("Desc", description);
        if(value != null)
            t.putString("Value", value);
        t.putBoolean("Write", write);
        ((ListTag) group.get("Tags")).add(t);
    }

    /** No arguments, a documented return value, and a getter's name. */
    public static boolean readable(String name, String doc) {
        if(!doc.startsWith("function():"))
            return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.startsWith("get") || lower.startsWith("is") || lower.startsWith("has") || lower.startsWith("read") || lower.startsWith("can");
    }

    /** The signature part of a doc string, {@code function(volts:number):boolean}, or empty. */
    public static String signature(String doc) {
        int dash = doc.indexOf(" -- ");
        String head = dash < 0 ? doc : doc.substring(0, dash);
        return head.startsWith("function") ? head.substring("function".length()).trim() : head.trim();
    }

    /**
     * The parameter names in a doc string's signature, {@code function(volts:number[, ramp:number]):boolean}
     * giving {@code volts, ramp}; a parameter with no name goes by its type, and {@code ...} is left out.
     */
    public static List<String> parameters(String doc) {
        var names = new java.util.ArrayList<String>();
        String signature = signature(doc);
        int open = signature.indexOf('(');
        if(open < 0)
            return names;
        int close = signature.indexOf(')', open);
        String inside = signature.substring(open + 1, close < 0 ? signature.length() : close);
        for(var part : inside.split(",")) {
            String p = part.replace("[", "").replace("]", "").strip();
            if(p.isEmpty() || p.startsWith("..."))
                continue;
            int colon = p.indexOf(':');
            String name = (colon < 0 ? p : colon == 0 ? p.substring(1) : p.substring(0, colon)).strip();
            if(!name.isEmpty())
                names.add(name.replace(",", " "));
        }
        return names;
    }

    /** The description part of a doc string, after the dashes, or empty. */
    public static String description(String doc) {
        int dash = doc.indexOf(" -- ");
        return dash < 0 ? (doc.startsWith("function") ? "" : doc) : doc.substring(dash + 4).trim();
    }

    public static String format(@Nullable Object value) {
        if(value == null)
            return "nil";
        if(value instanceof Number n) {
            double d = n.doubleValue();
            if(Double.isNaN(d) || Double.isInfinite(d))
                return Double.toString(d);
            if(d == Math.rint(d) && Math.abs(d) < 1e12)
                return Long.toString((long) d);
            return String.format(Locale.ROOT, "%.3f", d).replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        if(value instanceof Boolean b)
            return b ? "true" : "false";
        if(value instanceof Map<?, ?> map)
            return "table[" + map.size() + "]";
        if(value instanceof Object[] array)
            return array.length == 1 ? format(array[0]) : "table[" + array.length + "]";
        if(value instanceof byte[] bytes)
            return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        String text = value.toString();
        return text.length() > 60 ? text.substring(0, 57) + "..." : text;
    }
}
