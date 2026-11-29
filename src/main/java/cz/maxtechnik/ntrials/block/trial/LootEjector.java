package cz.maxtechnik.ntrials.block.trial;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class LootEjector {
    private final List<ItemStack> pendingItems = new ArrayList<>();
    private boolean active = false;
    private int tick = 0;
    private int dropIndex = 0;
    private int initialDelay = 0;
    private int interval = 10;
    private int closeDelay = 0;

    public boolean isActive() {
        return active;
    }

    public boolean hasPending() {
        return active || !pendingItems.isEmpty();
    }

    public void start(List<ItemStack> items, int initialDelay, int interval, int closeDelay) {
        this.pendingItems.clear();
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                this.pendingItems.add(stack.copy());
            }
        }
        this.active = true;
        this.tick = 0;
        this.dropIndex = 0;
        this.initialDelay = Math.max(0, initialDelay);
        this.interval = Math.max(1, interval);
        this.closeDelay = Math.max(0, closeDelay);
    }

    public void clear() {
        this.active = false;
        this.tick = 0;
        this.dropIndex = 0;
        this.pendingItems.clear();
    }

    public boolean tick(
            ServerLevel level,
            BlockPos pos,
            @Nullable SoundEvent openSound,
            @Nullable SoundEvent ejectSound,
            @Nullable SoundEvent closeSound,
            double spread,
            double upwardVelocity,
            @Nullable Runnable onOpen,
            @Nullable Runnable onFinish
    ) {
        if (!active) return false;

        tick++;

        if (tick == initialDelay && initialDelay > 0) {
            if (openSound != null) {
                level.playSound(null, pos, openSound, SoundSource.BLOCKS, 1.0f, 1.0f);
            }
            if (onOpen != null) {
                onOpen.run();
            }
            return true;
        }

        if (tick > initialDelay && dropIndex < pendingItems.size()) {
            int elapsed = tick - initialDelay;
            if ((elapsed - 1) % interval == 0) {
                ejectItem(level, pos, pendingItems.get(dropIndex), ejectSound, spread, upwardVelocity);
                dropIndex++;
                if (dropIndex >= pendingItems.size() && closeDelay == 0) {
                    finish(level, pos, closeSound, onFinish);
                }
                return true;
            }
        }

        int finishTick = initialDelay + Math.max(0, pendingItems.size() - 1) * interval + 1 + closeDelay;
        if (dropIndex >= pendingItems.size() && tick >= finishTick) {
            finish(level, pos, closeSound, onFinish);
            return true;
        }

        return false;
    }

    private void ejectItem(
            ServerLevel level,
            BlockPos pos,
            ItemStack stack,
            @Nullable SoundEvent ejectSound,
            double spread,
            double upwardVelocity
    ) {
        if (ejectSound != null) {
            float pitch = 1.0f + (level.random.nextFloat() - 0.5f) * 0.25f;
            level.playSound(null, pos, ejectSound, SoundSource.BLOCKS, 0.8f, pitch);
        }
        double ox = spread > 0 ? (level.random.nextDouble() - 0.5) * spread : 0.0;
        double oz = spread > 0 ? (level.random.nextDouble() - 0.5) * spread : 0.0;
        double oy = spread > 0 ? 0.2 + level.random.nextDouble() * 0.2 : 0.0;
        ItemEntity itemEntity = new ItemEntity(
                level,
                pos.getX() + 0.5 + ox,
                pos.getY() + 1.0 + oy,
                pos.getZ() + 0.5 + oz,
                stack.copy()
        );
        itemEntity.setDeltaMovement(ox * 0.1, upwardVelocity, oz * 0.1);
        level.addFreshEntity(itemEntity);
    }

    private void finish(ServerLevel level, BlockPos pos, @Nullable SoundEvent closeSound, @Nullable Runnable onFinish) {
        clear();
        if (closeSound != null) {
            level.playSound(null, pos, closeSound, SoundSource.BLOCKS, 1.0f, 1.0f);
        }
        if (onFinish != null) {
            onFinish.run();
        }
    }

    public void save(CompoundTag tag) {
        if (!active && pendingItems.isEmpty()) return;
        CompoundTag ejectTag = new CompoundTag();
        ejectTag.putBoolean("active", active);
        ejectTag.putInt("tick", tick);
        ejectTag.putInt("index", dropIndex);
        ejectTag.putInt("initial_delay", initialDelay);
        ejectTag.putInt("interval", interval);
        ejectTag.putInt("close_delay", closeDelay);
        ListTag itemsTag = new ListTag();
        for (ItemStack item : pendingItems) {
            CompoundTag itemTag = new CompoundTag();
            item.save(itemTag);
            itemsTag.add(itemTag);
        }
        ejectTag.put("items", itemsTag);
        tag.put("loot_ejector", ejectTag);
    }

    public void load(CompoundTag tag) {
        clear();
        if (!tag.contains("loot_ejector", Tag.TAG_COMPOUND)) return;
        CompoundTag ejectTag = tag.getCompound("loot_ejector");
        this.active = ejectTag.getBoolean("active");
        this.tick = ejectTag.getInt("tick");
        this.dropIndex = ejectTag.getInt("index");
        this.initialDelay = ejectTag.getInt("initial_delay");
        this.interval = Math.max(1, ejectTag.getInt("interval"));
        this.closeDelay = ejectTag.getInt("close_delay");
        ListTag itemsTag = ejectTag.getList("items", Tag.TAG_COMPOUND);
        for (int i = 0; i < itemsTag.size(); i++) {
            ItemStack stack = ItemStack.of(itemsTag.getCompound(i));
            if (!stack.isEmpty()) {
                this.pendingItems.add(stack);
            }
        }
    }
}
