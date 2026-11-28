package com.nolanbaker.pgmodernized.device.fixture;

import com.nolanbaker.pgmodernized.registry.ModDataComponents;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * A designed fixture: its parts in the 48-pixel cube, how it mounts, and a name. Lives on the
 * designer item, on the fixture item it builds, and in the placed fixture's block entity, as the
 * same tag throughout.
 */
public final class FixtureDesign {
    /** Which neighbour holds the fixture up: the block above, the block behind, or the block below. */
    public enum Mount implements StringRepresentable {
        CEILING, WALL, FLOOR;

        @Override
        public String getSerializedName() {
            return name().toLowerCase();
        }
    }

    public static final int MAX_PARTS = 24, MAX_SOCKETS = 6, NAME_LENGTH = 24;
    /** Box positions: a three by three grid across the mounting face, {@link #BOX_CENTRE} in the middle. */
    public static final int BOX_COUNT = 9, BOX_CENTRE = 4;

    public final List<FixturePart> parts = new ArrayList<>();
    public Mount mount = Mount.CEILING;
    public String name = "";
    /** Where the junction box (the canopy with its knockouts) sits on the mounting face; see {@link CustomFixtureBlock#boxOffset}. */
    public int box = BOX_CENTRE;
    /** The canopy plate's colour; the block's plate texture is white, tinted with it. */
    public static final int CANOPY_DEFAULT = 0xB8BCC2;
    public int canopy = CANOPY_DEFAULT;

    /** A starting point: a canopy, a chain, a shade and a socket, hung from a ceiling. */
    public static FixtureDesign pendant() {
        var d = new FixtureDesign();
        d.name = "Pendant";
        d.parts.add(new FixturePart(FixturePart.Kind.BOX, 20, 30, 20, 8, 2, 8, Direction.DOWN, 0xB8BCC2, FixturePart.Material.METAL));
        d.parts.add(new FixturePart(FixturePart.Kind.CHAIN, 23, 18, 23, 2, 12, 2, Direction.DOWN, 0x8E9298, FixturePart.Material.METAL));
        var shade = new FixturePart(FixturePart.Kind.CONE, 17, 10, 17, 14, 8, 14, Direction.DOWN, 0x2E7D6B, FixturePart.Material.MATTE);
        shade.taper = 45;
        d.parts.add(shade);
        d.parts.add(new FixturePart(FixturePart.Kind.SOCKET, 22, 14, 22, 4, 4, 4, Direction.DOWN, 0x3A3C40, FixturePart.Material.MATTE));
        return d;
    }

    /** A wall sconce: a back plate on the wall, a short arm, and a frosted glass shade open at the top. */
    public static FixtureDesign sconce() {
        var d = new FixtureDesign();
        d.name = "Sconce";
        d.mount = Mount.WALL;
        d.parts.add(new FixturePart(FixturePart.Kind.BOX, 21, 18, 30, 6, 12, 2, Direction.NORTH, 0xB8BCC2, FixturePart.Material.METAL));
        d.parts.add(new FixturePart(FixturePart.Kind.CYLINDER, 23, 23, 26, 2, 2, 4, Direction.NORTH, 0xB8BCC2, FixturePart.Material.METAL));
        d.parts.add(new FixturePart(FixturePart.Kind.SOCKET, 22, 23, 22, 4, 3, 4, Direction.UP, 0x3A3C40, FixturePart.Material.MATTE));
        var shade = new FixturePart(FixturePart.Kind.CONE, 19, 25, 19, 10, 9, 10, Direction.UP, 0xF2F2EE, FixturePart.Material.GLASS);
        shade.taper = 65;
        d.parts.add(shade);
        return d;
    }

    /** A table lamp: a base, a stem, a socket and a wide fabric shade, standing on the floor. */
    public static FixtureDesign tableLamp() {
        var d = new FixtureDesign();
        d.name = "Table Lamp";
        d.mount = Mount.FLOOR;
        d.parts.add(new FixturePart(FixturePart.Kind.BOX, 19, 16, 19, 10, 2, 10, Direction.UP, 0x8B5A2B, FixturePart.Material.MATTE));
        d.parts.add(new FixturePart(FixturePart.Kind.CYLINDER, 23, 18, 23, 2, 12, 2, Direction.UP, 0xC88A3C, FixturePart.Material.METAL));
        d.parts.add(new FixturePart(FixturePart.Kind.SOCKET, 22, 30, 22, 4, 3, 4, Direction.UP, 0x3A3C40, FixturePart.Material.MATTE));
        var shade = new FixturePart(FixturePart.Kind.CONE, 17, 31, 17, 14, 10, 14, Direction.UP, 0xE8D8B0, FixturePart.Material.MATTE);
        shade.taper = 70;
        d.parts.add(shade);
        return d;
    }

    /**
     * A can light: a slim downlight on the ceiling, a white trim ring three pixels deep round a
     * glowing lens, the lamp up inside the ring pointing into the ceiling where it is never seen.
     * The ring is wide enough to hide the canopy plate, which is painted to match.
     */
    public static FixtureDesign canLight() {
        var d = new FixtureDesign();
        d.name = "Can Light";
        d.canopy = 0xF2F2EE;
        d.parts.add(new FixturePart(FixturePart.Kind.CYLINDER, 17, 29, 17, 14, 3, 14, Direction.UP, 0xF2F2EE, FixturePart.Material.METAL));
        d.parts.add(new FixturePart(FixturePart.Kind.CYLINDER, 18, 28, 18, 12, 1, 12, Direction.UP, 0xFFF4D8, FixturePart.Material.GLOW));
        d.parts.add(new FixturePart(FixturePart.Kind.SOCKET, 22, 31, 22, 4, 1, 4, Direction.UP, 0x3A3C40, FixturePart.Material.MATTE));
        return d;
    }

    /** A puck light: the canopy plate, painted white, is the puck's square base, with a small round glowing lens under it and the lamp hidden inside. */
    public static FixtureDesign puckLight() {
        var d = new FixtureDesign();
        d.name = "Puck Light";
        d.canopy = 0xF2F2EE;
        d.parts.add(new FixturePart(FixturePart.Kind.CYLINDER, 21, 28, 21, 6, 1, 6, Direction.UP, 0xFFF4D8, FixturePart.Material.GLOW));
        d.parts.add(new FixturePart(FixturePart.Kind.SOCKET, 23, 31, 23, 2, 1, 2, Direction.UP, 0x3A3C40, FixturePart.Material.MATTE));
        return d;
    }

    /** A lit sign on a wall: a dark cabinet standing off the wall with glowing, backlit lettering on its face. */
    public static FixtureDesign sign() {
        var d = new FixtureDesign();
        d.name = "Sign";
        d.mount = Mount.WALL;
        d.parts.add(new FixturePart(FixturePart.Kind.BOX, 4, 18, 28, 40, 12, 3, Direction.NORTH, 0x111111, FixturePart.Material.METAL));
        var text = new FixturePart(FixturePart.Kind.TEXT, 6, 20, 27, 36, 8, 1, Direction.NORTH, 0xFF3040, FixturePart.Material.GLOW);
        text.text = "OPEN";
        d.parts.add(text);
        return d;
    }

    public FixtureDesign copy() {
        var d = new FixtureDesign();
        d.mount = mount;
        d.name = name;
        d.box = box;
        d.canopy = canopy;
        for(var p : parts)
            d.parts.add(p.copy());
        return d;
    }

    /** Lamp holders: every socket, and every text part, which is backlit by a hidden one. */
    public int socketCount() {
        int n = 0;
        for(var p : parts)
            if(p.kind == FixturePart.Kind.SOCKET || p.kind == FixturePart.Kind.TEXT)
                ++n;
        return Math.min(n, MAX_SOCKETS);
    }

    /** Whether any lamp is out in the open: a socket lights the room, backlit text lights only itself. */
    public boolean hasOpenLamp() {
        for(var p : parts)
            if(p.kind == FixturePart.Kind.SOCKET)
                return true;
        return false;
    }

    /** The parts' boxes that fall inside the anchor block, as the block's shape in the north frame. */
    public VoxelShape anchorShape() {
        var shape = Shapes.empty();
        var anchor = new AABB(FixturePart.ANCHOR_MIN, FixturePart.ANCHOR_MIN, FixturePart.ANCHOR_MIN, FixturePart.ANCHOR_MAX, FixturePart.ANCHOR_MAX, FixturePart.ANCHOR_MAX);
        for(var p : parts) {
            var bounds = p.bounds();
            // AABB's constructor sorts its corners, so intersecting a box that misses the anchor would give a
            // phantom box between the two, not an empty one: ask first.
            if(!bounds.intersects(anchor))
                continue;
            var box = bounds.intersect(anchor);
            shape = Shapes.or(shape, Shapes.box((box.minX - 16) / 16, (box.minY - 16) / 16, (box.minZ - 16) / 16,
                    (box.maxX - 16) / 16, (box.maxY - 16) / 16, (box.maxZ - 16) / 16));
        }
        return shape;
    }

    // ---- nbt ----

    public CompoundTag write() {
        var tag = new CompoundTag();
        tag.putString("Mount", mount.name());
        tag.putString("Name", name);
        tag.putInt("Canopy", box);
        tag.putInt("CanopyColor", canopy);
        var list = new ListTag();
        for(var p : parts)
            list.add(p.write());
        tag.put("Parts", list);
        return tag;
    }

    public static FixtureDesign read(CompoundTag tag) {
        var d = new FixtureDesign();
        try {
            d.mount = Mount.valueOf(tag.getString("Mount"));
        } catch(IllegalArgumentException ignored) {}
        d.name = tag.getString("Name");
        if(d.name.length() > NAME_LENGTH)
            d.name = d.name.substring(0, NAME_LENGTH);
        if(tag.contains("Canopy"))
            d.box = Math.max(0, Math.min(BOX_COUNT - 1, tag.getInt("Canopy")));
        if(tag.contains("CanopyColor"))
            d.canopy = tag.getInt("CanopyColor") & 0xFFFFFF;
        for(var t : tag.getList("Parts", Tag.TAG_COMPOUND)) {
            if(d.parts.size() >= MAX_PARTS)
                break;
            d.parts.add(FixturePart.read((CompoundTag) t));
        }
        return d;
    }

    /** The design on a designer or fixture item, or null when it carries none. */
    public static FixtureDesign of(ItemStack stack) {
        var tag = stack.get(ModDataComponents.FIXTURE_DESIGN.get());
        return tag == null ? null : read(tag);
    }

    public void putOn(ItemStack stack) {
        stack.set(ModDataComponents.FIXTURE_DESIGN.get(), write());
    }
}
