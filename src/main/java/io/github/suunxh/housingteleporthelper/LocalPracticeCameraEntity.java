package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.LocalPracticeSimulator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public final class LocalPracticeCameraEntity extends EntityLivingBase {
    private static final ItemStack[] EMPTY_INV = new ItemStack[5];
    private float currentEyeHeight = 1.62F;

    public LocalPracticeCameraEntity(World world) { super(world); setSize(0.6F, 1.8F); noClip = true; }

    public void syncPositionFrom(LocalPracticeSimulator s) {
        lastTickPosX = prevPosX = s.prevX(); lastTickPosY = prevPosY = s.prevY(); lastTickPosZ = prevPosZ = s.prevZ();
        setSize((float) LocalPracticeSimulator.WIDTH, (float) s.height());
        setPosition(s.x(), s.y(), s.z()); onGround = s.onGround(); currentEyeHeight = s.eyeHeight();
    }

    public void syncRotationFrom(LocalPracticeSimulator s) {
        prevRotationYaw = rotationYaw = prevRotationYawHead = rotationYawHead = s.yaw();
        prevRotationPitch = rotationPitch = s.pitch();
    }

    public void syncAllFrom(LocalPracticeSimulator s) { syncPositionFrom(s); syncRotationFrom(s); }
    @Override public float getEyeHeight() { return currentEyeHeight; }
    @Override public ItemStack getHeldItem() { return null; }
    @Override public ItemStack getEquipmentInSlot(int slotIn) { return null; }
    @Override public ItemStack getCurrentArmor(int slotIn) { return null; }
    @Override public void setCurrentItemOrArmor(int slotIn, ItemStack stack) { }
    @Override public ItemStack[] getInventory() { return EMPTY_INV; }
}
