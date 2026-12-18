package net.igobyjake.lillianscrossstitch.block;

import net.igobyjake.lillianscrossstitch.ModComponents;
import net.igobyjake.lillianscrossstitch.pattern.DisplaySettings;
import net.igobyjake.lillianscrossstitch.pattern.StitchPattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Remembers which pattern a framed cross stitch shows and how it is framed. Both come from, and go back to, the item. */
public class CrossStitchBlockEntity extends BlockEntity {
    private StitchPattern pattern = StitchPattern.EMPTY;
    private DisplaySettings display = DisplaySettings.DEFAULT;
    private boolean round;

    public CrossStitchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CROSS_STITCH_ENTITY.get(), pos, state);
    }

    public StitchPattern getPattern() {
        return pattern;
    }

    public DisplaySettings getDisplay() {
        return display;
    }

    public boolean isRound() {
        return round;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("pattern", StitchPattern.CODEC, pattern);
        output.store("display", ModComponents.DISPLAY_CODEC, display);
        output.putBoolean("round", round);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        pattern = input.read("pattern", StitchPattern.CODEC).orElse(StitchPattern.EMPTY);
        display = input.read("display", ModComponents.DISPLAY_CODEC).orElse(DisplaySettings.DEFAULT);
        round = input.getBooleanOr("round", false);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        pattern = components.getOrDefault(ModComponents.PATTERN.get(), StitchPattern.EMPTY);
        display = components.getOrDefault(ModComponents.DISPLAY.get(), DisplaySettings.DEFAULT);
        round = components.getOrDefault(ModComponents.ROUND.get(), false);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(ModComponents.PATTERN.get(), pattern);
        if (!display.equals(DisplaySettings.DEFAULT)) components.set(ModComponents.DISPLAY.get(), display);
        if (round) components.set(ModComponents.ROUND.get(), true);
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard("pattern");
        output.discard("display");
        output.discard("round");
    }

    // The client needs the pattern to draw the picture, so it is sent with the chunk and on every change.
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }
}
