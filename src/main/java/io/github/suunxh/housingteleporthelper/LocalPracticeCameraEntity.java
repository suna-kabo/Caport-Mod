package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.LocalPracticeSimulator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/** Client-only camera anchor for Local Practice Mode; never added to world or sent to server. */
public final class LocalPracticeCameraEntity extends EntityLivingBase {
    private static final ItemStack[] EMPTY_INV = new ItemStack[5];
    private float currentEyeHeight = 1.62F;

    public LocalPracticeCameraEntity(World world) {
        super(world);
        setSize(0.6F, 1.8F);
        noClip = true;
    }

    public void syncPositionFrom(LocalPracticeSimulator sim) {
        lastTickPosX = prevPosX = sim.prevX();
        lastTickPosY = prevPosY = sim.prevY();
        lastTickPosZ = prevPosZ = sim.prevZ();
        setPosition(sim.x(), sim.y(), sim.z());
        onGround = sim.onGround();
        currentEyeHeight = sim.eyeHeight();
    }

    public void syncRotationFrom(LocalPracticeSimulator sim) {
        prevRotationYaw = rotationYaw = prevRotationYawHead = rotationYawHead = sim.yaw();
        prevRotationPitch = rotationPitch = sim.pitch();
    }

    public void syncAllFrom(LocalPracticeSimulator sim) {
        syncPositionFrom(sim);
        syncRotationFrom(sim);
    }

    @Override public float getEyeHeight() { return currentEyeHeight; }
    @Override public ItemStack getHeldItem() { return null; }
    @Override public ItemStack getEquipmentInSlot(int slotIn) { return null; }
    @Override public ItemStack getCurrentArmor(int slotIn) { return null; }
    @Override public void setCurrentItemOrArmor(int slotIn, ItemStack stack) { }
    @Override public ItemStack[] getInventory() { return EMPTY_INV; }
}
