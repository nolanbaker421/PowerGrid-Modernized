package com.nolanbaker.pgmodernized.device.controls;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What clips onto a contactor already on the rail, rather than taking a slot of its own. */
public enum ControlAccessory {
    /** One more power pole on a contactor, up to four. */
    POLE("contactor_pole"),
    /** A thermal overload relay under a contactor, tripping on its hottest pole's current. */
    OVERLOAD("overload_relay");

    private final String id;

    ControlAccessory(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static class AccessoryItem extends Item {
        private final ControlAccessory accessory;

        public AccessoryItem(Properties properties, ControlAccessory accessory) {
            super(properties);
            this.accessory = accessory;
        }

        public ControlAccessory accessory() {
            return accessory;
        }

        public static ControlAccessory of(ItemStack stack) {
            return stack.getItem() instanceof AccessoryItem item ? item.accessory : null;
        }
    }
}
