// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.libation.FixedSizeItemStacksResourceHandler;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.meridian.MeridianApertureAnimation;
import com.klikli_dev.principiamagica.content.meridian.optics.MeridianBalance;
import com.klikli_dev.principiamagica.content.meridian.optics.MeridianFault;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalNetwork;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalTrace;
import com.klikli_dev.principiamagica.content.meridian.optics.SkyLightKind;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianInput;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianRecipe;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianStep;
import com.klikli_dev.principiamagica.content.meridian.recipe.SkyRequirement;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.RecipeTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

/**
 * The centerpiece of the Meridian T2/T3 optical crafting system. Surveys all Solar/Lunar rays converging through
 * Libation Prisms and Lens Stands, evaluates symmetry & Ma'at vs. Isfet, and runs ordered {@link MeridianRecipe}
 * steps with interactive Isfet events (Refraction Slip, Ka Bleed, Sky Backlash, Reagent Fracture).
 */
public class MeridianDaisBlockEntity extends LibationBlockEntity implements OpticNode {

    public enum Status {
        IDLE,
        RUNNING,
        STALLED_MISALIGNED,
        STALLED_LOW_KA
    }

    private static final int SURVEY_INTERVAL = 10;
    private static final int ISFET_ROLL_INTERVAL = 40;

    private final FixedSizeItemStacksResourceHandler items = new FixedSizeItemStacksResourceHandler(1) {
        @Override
        protected int getCapacity(int index, ItemResource resource) {
            return resource.getMaxStackSize();
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            if (MeridianDaisBlockEntity.this.level != null && !MeridianDaisBlockEntity.this.level.isClientSide()) {
                if (MeridianDaisBlockEntity.this.activeRecipeId != null) {
                    MeridianDaisBlockEntity.this.abortJob();
                }
                MeridianDaisBlockEntity.this.syncClientState();
            }
        }
    };

    private OpticalNetwork network = OpticalNetwork.EMPTY;
    private MeridianBalance balance = MeridianBalance.EMPTY;
    private List<OpticalNetwork.BeamSegment> syncedBeams = List.of();
    private SkyLightKind syncedSky = SkyLightKind.NONE;
    private boolean syncedCanStart;
    private List<MeridianFault> syncedFaults = List.of();

    private @Nullable Identifier activeRecipeId;
    private int activeBatchSize = 1;
    private int stepIndex;
    private float stepProgress;
    private float isfetGauge;
    private Status status = Status.IDLE;
    private int tickCounter;

    // Server-side matched step assignments for the active job (re-evaluated on survey)
    private List<OpticalNetwork.MatchedStep> activeMatches = List.of();
    private boolean activeAligned;

    private @Nullable ClientState lastClientState;

    // Client-only aperture animation, never synced, saved or touched by server logic.
    private float previousApertureYawDegrees;
    private float apertureYawDegrees;
    private float previousApertureSwingDegrees = MeridianApertureAnimation.IDLE_SWING_DEGREES;
    private float apertureSwingDegrees = MeridianApertureAnimation.IDLE_SWING_DEGREES;
    private boolean aperturePaused;

    public MeridianDaisBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.MERIDIAN_DAIS.get(), pos, state);
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, BlockEntityTypeRegistry.MERIDIAN_DAIS.get(), (be, side) -> be.items);
    }

    public ItemStack getItem() {
        ItemResource res = this.items.getResource(0);
        return res.isEmpty() ? ItemStack.EMPTY : res.toStack(this.items.getAmountAsInt(0));
    }

    public void setItem(ItemStack stack) {
        try (Transaction tx = Transaction.open(null)) {
            ItemResource cur = this.items.getResource(0);
            if (!cur.isEmpty()) {
                this.items.extract(0, cur, this.items.getAmountAsInt(0), tx);
            }
            if (!stack.isEmpty()) {
                this.items.insert(0, ItemResource.of(stack), stack.getCount(), tx);
            }
            tx.commit();
        }
        this.syncClientState();
    }

    public Status status() {
        return this.status;
    }

    public boolean isRunning() {
        return this.activeRecipeId != null;
    }

    public boolean isGreatWork() {
        BlockState state = this.getBlockState();
        return state.hasProperty(MeridianDaisBlock.GREAT_WORK) && state.getValue(MeridianDaisBlock.GREAT_WORK);
    }

    public int activeBatchSize() {
        return this.activeBatchSize;
    }

    /**
     * Calms the dais Isfet gauge and restores any slipped optics in the surveyed network.
     */
    public boolean calmIsfet(ServerLevel level, @Nullable ServerPlayer player) {
        this.isfetGauge = 0.0F;
        for (BlockPos pos : this.network.scannedNodes()) {
            if (!pos.equals(this.worldPosition) && level.getBlockEntity(pos) instanceof OpticNode node && node.isSlipped()) {
                node.setSlipped(false);
            }
        }
        level.playSound(null, this.worldPosition, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 0.7F, 1.35F);
        Vec3 c = this.opticalCenter();
        level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 18, 0.4, 0.25, 0.4, 0.05);
        if (player != null) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.isfet_calmed"));
        }
        this.surveyNow(level);
        return true;
    }

    public int stepIndex() {
        return this.stepIndex;
    }

    public float stepProgress() {
        return this.stepProgress;
    }

    public float isfetGauge() {
        return this.isfetGauge;
    }

    public MeridianBalance balance() {
        return this.balance;
    }

    public OpticalNetwork network() {
        return this.network;
    }

    public List<OpticalNetwork.BeamSegment> syncedBeams() {
        return this.syncedBeams;
    }

    public SkyLightKind syncedSky() {
        return this.syncedSky;
    }

    /**
     * @return the synced plain-language reasons the dais cannot currently start a ritual, including broken rays and
     * missing distinct phase rays.
     */
    public List<MeridianFault> faults() {
        return this.syncedFaults;
    }

    /**
     * @return true if the dais currently holds a centerpiece, has a matching recipe with converged charged rays and enough Ka, and is idle.
     */
    public boolean canStart() {
        return this.syncedCanStart && this.activeRecipeId == null && !this.getItem().isEmpty();
    }

    @Override
    public Vec3 opticalCenter() {
        return Vec3.atLowerCornerOf(this.worldPosition).add(0.5, 1.35, 0.5);
    }

    @Override
    public OpticAim aim() {
        return OpticAim.DEFAULT;
    }

    @Override
    public void setAim(OpticAim aim) {
    }

    @Override
    public boolean isAimable() {
        return false;
    }

    @Override
    public void onAimClicked(ServerPlayer player, boolean sneaking) {
        if (this.level instanceof ServerLevel serverLevel) {
            this.tryActivate(serverLevel, player);
        }
    }

    public void surveyNow(Level level) {
        this.network = OpticalTrace.survey(level, this.worldPosition);
        this.applyOpticFaults(level);
        int baseIsfet = 0;
        if (this.activeRecipeId != null && level instanceof ServerLevel serverLevel) {
            MeridianRecipe active = this.lookupRecipe(serverLevel, this.activeRecipeId);
            if (active != null) {
                baseIsfet = active.baseIsfet();
                this.updateActiveMatches(active);
            }
        }
        this.balance = MeridianBalance.evaluate(level, this.worldPosition, this.network, baseIsfet);
        this.syncedBeams = this.network.visualSegments();
        this.syncedSky = this.network.dominantSky();
        this.syncedCanStart = level instanceof ServerLevel serverLevel && this.canStartRecipe(serverLevel);
        this.syncedFaults = level instanceof ServerLevel serverLevel ? this.collectFaults(serverLevel) : List.of();
        this.syncClientState();
    }

    /**
     * Sends the block entity update tag only when a client-visible field changed, so an idle dais does not send a packet every survey.
     */
    private void syncClientState() {
        if (this.level != null && this.level.isClientSide()) {
            return;
        }
        ClientState next = ClientState.of(this);
        if (next.equals(this.lastClientState)) {
            return;
        }
        this.lastClientState = next;
        LibationUtils.sync(this);
    }

    private void updateActiveMatches(MeridianRecipe active) {
        int total = active.steps().size();
        if (this.stepIndex <= 0) {
            Optional<List<OpticalNetwork.MatchedStep>> full = this.network.matchesRecipe(active);
            this.activeAligned = full.isPresent();
            if (full.isPresent()) {
                this.activeMatches = full.get();
            }
            return;
        }
        List<MeridianStep> remaining = active.steps().subList(this.stepIndex, total);
        SkyRequirement remainingSky = active.skyRequirement() == SkyRequirement.SOLAR_AND_LUNAR
                ? SkyRequirement.ANY
                : active.skyRequirement();
        MeridianRecipe remainingRecipe = new MeridianRecipe(active.centerpiece(), remaining, remainingSky,
                active.baseIsfet(), active.stepTime(), active.result(), active.centerpiecePatch(),
                active.centerpieceCount(), active.scaleWithStack(), active.byproduct(),
                active.requiresGreatWork(), active.minElectrumObelisks());
        Optional<List<OpticalNetwork.MatchedStep>> suffix = this.network.matchesRecipe(remainingRecipe);
        if (suffix.isPresent() && this.activeMatches.size() == total) {
            List<OpticalNetwork.MatchedStep> combined = new ArrayList<>(total);
            combined.addAll(this.activeMatches.subList(0, this.stepIndex));
            combined.addAll(suffix.get());
            boolean skyOk = true;
            if (active.skyRequirement() == SkyRequirement.SOLAR_AND_LUNAR) {
                boolean hasSolar = false;
                boolean hasLunar = false;
                for (OpticalNetwork.MatchedStep step : combined) {
                    if (step.skyKind() == SkyLightKind.SOLAR) {
                        hasSolar = true;
                    } else if (step.skyKind() == SkyLightKind.LUNAR) {
                        hasLunar = true;
                    }
                }
                skyOk = hasSolar && hasLunar;
            }
            if (skyOk) {
                this.activeMatches = List.copyOf(combined);
                this.activeAligned = true;
            } else {
                this.activeAligned = false;
            }
        } else {
            this.activeAligned = false;
        }
    }

    private void applyOpticFaults(Level level) {
        if (!(level instanceof ServerLevel)) {
            return;
        }
        for (BlockPos pos : this.network.scannedNodes()) {
            if (pos.equals(this.worldPosition)) {
                continue;
            }
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof LibationBlockEntity libation && be instanceof OpticNode) {
                libation.setRayFailure(this.network.faults().get(pos));
            }
        }
    }

    private List<MeridianFault> collectFaults(ServerLevel level) {
        LinkedHashSet<MeridianFault> faults = new LinkedHashSet<>();
        for (OpticalNetwork.BrokenRay broken : this.network.brokenRays()) {
            faults.add(broken.fault());
        }

        List<MeridianRecipe> candidates = new ArrayList<>();
        boolean matched = false;
        if (this.activeRecipeId != null) {
            MeridianRecipe active = this.lookupRecipe(level, this.activeRecipeId);
            if (active != null) {
                candidates.add(active);
                matched = this.network.matchesRecipe(active).isPresent();
            }
        } else {
            ItemStack centerpiece = this.getItem();
            if (!centerpiece.isEmpty()) {
                MeridianInput input = new MeridianInput(centerpiece, this.network, this.isGreatWork(), this.balance.electrumObeliskPairs());
                for (RecipeHolder<MeridianRecipe> holder : level.recipeAccess().recipeMap()
                        .byType(RecipeTypeRegistry.MERIDIAN.get())) {
                    MeridianRecipe recipe = holder.value();
                    if (!recipe.centerpiece().test(centerpiece)) {
                        continue;
                    }
                    candidates.add(recipe);
                    if (recipe.matches(input, level)) {
                        matched = true;
                        break;
                    }
                }
            }
        }
        if (!matched && this.activeRecipeId == null) {
            for (MeridianRecipe recipe : candidates) {
                if (this.network.matchesRecipe(recipe).isPresent()) {
                    if (recipe.requiresGreatWork() && !this.isGreatWork()) {
                        faults.add(MeridianFault.REQUIRES_ELECTRUM_APERTURE);
                    }
                    if (this.balance.electrumObeliskPairs() < recipe.minElectrumObelisks()) {
                        faults.add(MeridianFault.REQUIRES_ELECTRUM_OBELISKS);
                    }
                    continue;
                }
                if (recipe.steps().size() <= 1) {
                    continue;
                }
                int usable = this.network.usableRaysFor(recipe);
                if (usable > 0 && usable < recipe.steps().size()) {
                    faults.add(MeridianFault.EACH_PHASE_NEEDS_OWN_RAY);
                    break;
                }
            }
        }
        return List.copyOf(faults);
    }

    /**
     * @return true if firing the dais now would start its matching recipe: idle, a centerpiece is present, the network holds every step and
     * each step's prism has enough Ka.
     */
    private boolean canStartRecipe(ServerLevel level) {
        if (this.activeRecipeId != null) {
            return false;
        }
        ItemStack centerpiece = this.getItem();
        if (centerpiece.isEmpty() || this.network.isEmpty()) {
            return false;
        }
        MeridianBalance readyBalance = MeridianBalance.evaluate(level, this.worldPosition, this.network, 0);
        MeridianInput input = new MeridianInput(centerpiece, this.network, this.isGreatWork(), readyBalance.electrumObeliskPairs());
        Optional<RecipeHolder<MeridianRecipe>> match = level.recipeAccess().recipeMap()
                .byType(RecipeTypeRegistry.MERIDIAN.get()).stream()
                .filter(holder -> holder.value().matches(input, level))
                .findFirst();
        if (match.isEmpty()) {
            return false;
        }
        MeridianRecipe recipe = match.get().value();
        int batch = Math.max(1, recipe.batchSizeFor(centerpiece));
        List<OpticalNetwork.MatchedStep> assignments = this.network.matchesRecipe(recipe).orElse(List.of());
        if (assignments.isEmpty()) {
            return false;
        }
        readyBalance = MeridianBalance.evaluate(level, this.worldPosition, this.network, recipe.baseIsfet());
        for (int i = 0; i < recipe.steps().size(); i++) {
            int requiredKa = scaledKa(recipe.steps().get(i), readyBalance) * batch;
            BlockPos prismPos = assignments.get(i).prismPos();
            if (!(level.getBlockEntity(prismPos) instanceof LibationPrismBlockEntity prism)
                    || prism.getLibation().ka() < requiredKa) {
                return false;
            }
        }
        return true;
    }

    /**
     * Attempts to begin a matching {@link MeridianRecipe} with the Copper Stylus (or test trigger).
     *
     * @return true if a ritual was started.
     */
    public boolean tryActivate(ServerLevel level, @Nullable ServerPlayer player) {
        if (this.activeRecipeId != null) {
            if (player != null) {
                player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.already_running"));
            }
            return false;
        }
        ItemStack centerpiece = this.getItem();
        if (centerpiece.isEmpty()) {
            if (player != null) {
                player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.no_centerpiece"));
            }
            return false;
        }
        this.surveyNow(level);
        if (this.network.isEmpty()) {
            if (player != null) {
                player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.no_beams"));
            }
            return false;
        }

        MeridianInput input = new MeridianInput(centerpiece, this.network, this.isGreatWork(), this.balance.electrumObeliskPairs());
        Optional<RecipeHolder<MeridianRecipe>> match = level.recipeAccess().recipeMap()
                .byType(RecipeTypeRegistry.MERIDIAN.get()).stream()
                .filter(holder -> holder.value().matches(input, level))
                .findFirst();

        if (match.isEmpty()) {
            if (player != null) {
                player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.no_recipe"));
            }
            return false;
        }

        MeridianRecipe recipe = match.get().value();
        int batch = Math.max(1, recipe.batchSizeFor(centerpiece));
        List<OpticalNetwork.MatchedStep> assignments = this.network.matchesRecipe(recipe).orElse(List.of());
        if (assignments.isEmpty()) {
            return false;
        }
        this.balance = MeridianBalance.evaluate(level, this.worldPosition, this.network, recipe.baseIsfet());
        for (int i = 0; i < recipe.steps().size(); i++) {
            int requiredKa = scaledKa(recipe.steps().get(i), this.balance) * batch;
            BlockPos prismPos = assignments.get(i).prismPos();
            if (!(level.getBlockEntity(prismPos) instanceof LibationPrismBlockEntity prism)
                    || prism.getLibation().ka() < requiredKa) {
                if (player != null) {
                    player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.not_enough_ka", requiredKa));
                }
                return false;
            }
        }

        this.activeRecipeId = match.get().id().identifier();
        this.activeBatchSize = batch;
        this.activeMatches = assignments;
        this.activeAligned = true;
        this.stepIndex = 0;
        this.stepProgress = 0.0F;
        this.isfetGauge = 0.0F;
        this.status = Status.RUNNING;
        this.syncedCanStart = false;
        level.playSound(null, this.worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.7F, 1.1F);
        if (player != null) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.started", recipe.displayResult().getHoverName()));
        }
        this.syncClientState();
        return true;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, MeridianDaisBlockEntity dais) {
        if (level.isClientSide()) {
            dais.tickClientAperture();
            return;
        }
        serverTick(level, pos, state, dais);
    }

    public void setAperturePaused(boolean paused) {
        this.aperturePaused = paused;
    }

    /**
     * Advances the client-side aperture ring yaw and blade swing by one tick. While the game is paused the last angles
     * stay put, so the floating parts stop with the world.
     */
    private void tickClientAperture() {
        if (this.aperturePaused) {
            this.previousApertureYawDegrees = this.apertureYawDegrees;
            this.previousApertureSwingDegrees = this.apertureSwingDegrees;
            return;
        }
        boolean running = this.isRunning();
        this.previousApertureYawDegrees = this.apertureYawDegrees;
        this.apertureYawDegrees = MeridianApertureAnimation.advanceYawDegrees(this.previousApertureYawDegrees, running);
        this.previousApertureSwingDegrees = this.apertureSwingDegrees;
        this.apertureSwingDegrees = MeridianApertureAnimation.easeSwingDegrees(this.apertureSwingDegrees,
                MeridianApertureAnimation.targetSwingDegrees(running, !this.syncedBeams.isEmpty()));
    }

    public float apertureYawDegrees(float partialTicks) {
        return MeridianApertureAnimation.interpolateDegrees(this.previousApertureYawDegrees, this.apertureYawDegrees, partialTicks);
    }

    public float apertureSwingDegrees(float partialTicks) {
        return MeridianApertureAnimation.interpolateLinear(this.previousApertureSwingDegrees, this.apertureSwingDegrees, partialTicks);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MeridianDaisBlockEntity dais) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        dais.tickCounter++;
        if (dais.tickCounter % SURVEY_INTERVAL == 0) {
            dais.surveyNow(serverLevel);
        }
        if (dais.activeRecipeId == null) {
            if (dais.isfetGauge > 0.0F) {
                dais.isfetGauge = Math.max(0.0F, dais.isfetGauge - 0.5F);
            }
            return;
        }

        MeridianRecipe recipe = dais.lookupRecipe(serverLevel, dais.activeRecipeId);
        if (recipe == null || dais.getItem().isEmpty() || !recipe.centerpiece().test(dais.getItem())) {
            dais.abortJob();
            return;
        }

        if (!dais.activeAligned || dais.activeMatches.size() != recipe.steps().size()) {
            dais.setStatus(Status.STALLED_MISALIGNED);
            dais.isfetGauge = Math.min(100.0F, dais.isfetGauge + 0.15F);
            if (dais.tickCounter % ISFET_ROLL_INTERVAL == 0 && dais.isfetGauge >= 25.0F) {
                dais.triggerIsfetEvent(serverLevel, recipe);
            }
            return;
        }

        MeridianStep currentStep = recipe.steps().get(dais.stepIndex);
        OpticalNetwork.MatchedStep matched = dais.activeMatches.get(dais.stepIndex);
        int neededKa = scaledKa(currentStep, dais.balance) * Math.max(1, dais.activeBatchSize);
        if (!(serverLevel.getBlockEntity(matched.prismPos()) instanceof LibationPrismBlockEntity prism)
                || prism.getLibation().ka() < neededKa) {
            dais.setStatus(Status.STALLED_LOW_KA);
            return;
        }

        dais.setStatus(Status.RUNNING);
        if (dais.balance.netIsfet() > 0.0F) {
            dais.isfetGauge = Math.min(100.0F, dais.isfetGauge + dais.balance.netIsfet() * 0.08F);
            if (dais.tickCounter % ISFET_ROLL_INTERVAL == 0) {
                dais.triggerIsfetEvent(serverLevel, recipe);
            }
        } else {
            dais.isfetGauge = Math.max(0.0F, dais.isfetGauge - 0.25F);
        }

        dais.stepProgress += dais.balance.speedMultiplier();
        if (dais.stepProgress >= recipe.stepTime()) {
            dais.completeStep(serverLevel, recipe, currentStep, matched, prism, neededKa);
        }
    }

    private void completeStep(ServerLevel level, MeridianRecipe recipe, MeridianStep step,
                              OpticalNetwork.MatchedStep matched, LibationPrismBlockEntity prism, int kaCost) {
        // Consume Ka from the step's Libation Prism
        Libation currentLib = prism.getLibation();
        prism.libationTank().set(currentLib.consumeKa(kaCost));

        // Consume ordered Lens Stand reagent items
        for (BlockPos lensPos : matched.lensPositions()) {
            if (level.getBlockEntity(lensPos) instanceof LensStandBlockEntity lens) {
                lens.takeOne();
                Vec3 c = lens.opticalCenter();
                level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 8, 0.12, 0.12, 0.12, 0.03);
            }
        }
        level.playSound(null, this.worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7F, 0.9F + this.stepIndex * 0.18F);

        this.stepIndex++;
        this.stepProgress = 0.0F;
        if (this.stepIndex >= recipe.steps().size()) {
            ItemStack current = this.getItem();
            int batch = Math.max(1, this.activeBatchSize);
            List<ItemStack> results = recipe.assembleBatch(current, batch);
            List<ItemStack> byproducts = recipe.assembleByproduct(batch);
            int consumed = recipe.centerpieceCount() * batch;
            int leftoverCount = Math.max(0, current.getCount() - consumed);
            ItemStack leftover = leftoverCount > 0 ? current.copyWithCount(leftoverCount) : ItemStack.EMPTY;

            // Clear active recipe state BEFORE mutating the item slot so onContentsChanged does not abort.
            this.activeRecipeId = null;
            this.activeBatchSize = 1;
            this.activeMatches = List.of();
            this.activeAligned = false;
            this.stepIndex = 0;
            this.isfetGauge = 0.0F;
            this.status = Status.IDLE;

            this.setItem(results.isEmpty() ? ItemStack.EMPTY : results.getFirst());
            Vec3 c = this.opticalCenter();
            for (int i = 1; i < results.size(); i++) {
                Containers.dropItemStack(level, c.x, c.y, c.z, results.get(i));
            }
            if (!leftover.isEmpty()) {
                Containers.dropItemStack(level, c.x, c.y, c.z, leftover);
            }
            for (ItemStack byproduct : byproducts) {
                Containers.dropItemStack(level, c.x, c.y, c.z, byproduct);
            }
            level.playSound(null, this.worldPosition, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 0.85F, 1.0F);
            level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 24, 0.35, 0.25, 0.35, 0.08);
        }
        this.surveyNow(level);
    }

    private void triggerIsfetEvent(ServerLevel level, MeridianRecipe recipe) {
        RandomSource random = level.getRandom();
        if (random.nextFloat() > Math.min(0.85F, 0.15F + this.isfetGauge / 120.0F)) {
            return;
        }
        int roll = random.nextInt(this.isfetGauge >= 60.0F ? 11 : 10);
        if (roll < 5) {
            this.refractionSlip(level, random);
        } else if (roll < 8) {
            this.kaBleed(level, recipe);
        } else if (roll < 10) {
            this.skyBacklash(level);
        } else {
            this.reagentFracture(level, random);
        }
    }

    private void refractionSlip(ServerLevel level, RandomSource random) {
        List<BlockPos> candidates = new ArrayList<>();
        for (OpticalNetwork.OpticalBranch branch : this.network.branches()) {
            for (BlockPos pos : branch.opticsVisited()) {
                if (level.getBlockEntity(pos) instanceof RelayMirrorBlockEntity || level.getBlockEntity(pos) instanceof LensStandBlockEntity) {
                    candidates.add(pos);
                }
            }
        }
        if (candidates.isEmpty()) {
            return;
        }
        BlockPos target = candidates.get(random.nextInt(candidates.size()));
        if (level.getBlockEntity(target) instanceof OpticNode optic && optic.isAimable()) {
            optic.setAim(optic.aim().withSlip(random));
            optic.setSlipped(true);
            level.playSound(null, target, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.45F, 1.8F);
            Vec3 c = optic.opticalCenter();
            level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 12, 0.2, 0.2, 0.2, 0.08);
            this.surveyNow(level);
        }
    }

    private void kaBleed(ServerLevel level, MeridianRecipe recipe) {
        if (this.stepIndex < this.activeMatches.size()) {
            BlockPos prismPos = this.activeMatches.get(this.stepIndex).prismPos();
            if (level.getBlockEntity(prismPos) instanceof LibationPrismBlockEntity prism && !prism.getLibation().isEmpty()) {
                prism.libationTank().set(prism.getLibation().consumeKa(25));
                Vec3 c = prism.opticalCenter();
                level.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 10, 0.15, 0.2, 0.15, 0.02);
            }
        }
    }

    private void skyBacklash(ServerLevel level) {
        AABB box = new AABB(this.worldPosition).inflate(5.0);
        boolean solar = this.syncedSky == SkyLightKind.SOLAR;
        for (Player player : level.getEntitiesOfClass(Player.class, box)) {
            if (solar) {
                player.igniteForSeconds(2);
                player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
            } else {
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0));
            }
        }
        level.playSound(null, this.worldPosition, solar ? SoundEvents.BLAZE_SHOOT : SoundEvents.WARDEN_AMBIENT, SoundSource.BLOCKS, 0.5F, 1.2F);
    }

    private void reagentFracture(ServerLevel level, RandomSource random) {
        if (this.stepIndex >= this.activeMatches.size()) {
            return;
        }
        List<BlockPos> lenses = this.activeMatches.get(this.stepIndex).lensPositions();
        if (lenses.isEmpty()) {
            return;
        }
        BlockPos lensPos = lenses.get(random.nextInt(lenses.size()));
        if (level.getBlockEntity(lensPos) instanceof LensStandBlockEntity lens && !lens.getItem().isEmpty()) {
            ItemStack dropped = lens.takeOne();
            if (this.isfetGauge < 90.0F) {
                Containers.dropItemStack(level, lensPos.getX() + 0.5, lensPos.getY() + 1.0, lensPos.getZ() + 0.5, dropped);
            }
            Vec3 c = lens.opticalCenter();
            level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 10, 0.15, 0.15, 0.15, 0.03);
            this.surveyNow(level);
        }
    }

    private void abortJob() {
        this.activeRecipeId = null;
        this.activeBatchSize = 1;
        this.activeMatches = List.of();
        this.activeAligned = false;
        this.stepIndex = 0;
        this.stepProgress = 0.0F;
        this.status = Status.IDLE;
        this.syncedCanStart = false;
        this.syncClientState();
    }

    private void setStatus(Status status) {
        if (this.status != status) {
            this.status = status;
            this.syncClientState();
        }
    }

    public static int scaledKa(MeridianStep step, MeridianBalance balance) {
        return Math.max(1, Math.round(step.ka() * balance.kaMultiplier()));
    }

    private @Nullable MeridianRecipe lookupRecipe(ServerLevel level, Identifier id) {
        return level.getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, id))
                .map(RecipeHolder::value)
                .filter(MeridianRecipe.class::isInstance)
                .map(MeridianRecipe.class::cast)
                .orElse(null);
    }

    @Override
    public InteractionResult useItemOn(ItemStack held, Player player, InteractionHand hand) {
        if (held.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (this.level == null || this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (held.is(ItemRegistry.ELECTRUM_APERTURE.get())) {
            if (this.isGreatWork()) {
                player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.aperture_already_installed"));
                return InteractionResult.SUCCESS;
            }
            if (this.isRunning()) {
                player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.already_running"));
                return InteractionResult.SUCCESS;
            }
            BlockState upgraded = this.getBlockState().setValue(MeridianDaisBlock.GREAT_WORK, true);
            this.level.setBlock(this.worldPosition, upgraded, Block.UPDATE_ALL);
            if (!player.hasInfiniteMaterials()) {
                held.shrink(1);
            }
            this.level.playSound(null, this.worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.85F, 1.15F);
            if (this.level instanceof ServerLevel serverLevel) {
                Vec3 c = this.opticalCenter();
                serverLevel.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 20, 0.4, 0.25, 0.4, 0.06);
                this.surveyNow(serverLevel);
            }
            player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.aperture_installed"));
            return InteractionResult.SUCCESS;
        }
        ItemStack current = this.getItem();
        if (current.isEmpty()) {
            try (Transaction tx = Transaction.open(null)) {
                int moved = this.items.insert(0, ItemResource.of(held), 1, tx);
                if (moved > 0) {
                    PlayerInventoryWrapper.of(player).getHandSlot(hand).extract(ItemResource.of(held), 1, tx);
                    tx.commit();
                    this.level.playSound(null, this.worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7F, 1.0F);
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        }
        if (this.activeRecipeId == null && ItemStack.isSameItemSameComponents(current, held) && current.getCount() < current.getMaxStackSize()) {
            int space = current.getMaxStackSize() - current.getCount();
            int want = Math.min(space, held.getCount());
            try (Transaction tx = Transaction.open(null)) {
                int moved = this.items.insert(0, ItemResource.of(held), want, tx);
                if (moved > 0) {
                    PlayerInventoryWrapper.of(player).getHandSlot(hand).extract(ItemResource.of(held), moved, tx);
                    tx.commit();
                    this.level.playSound(null, this.worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7F, 1.15F);
                    return InteractionResult.SUCCESS;
                }
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult useWithoutItem(Player player) {
        if (this.getItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (this.level == null || this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ItemStack taken = this.getItem();
        this.setItem(ItemStack.EMPTY);
        player.getInventory().placeItemBackInInventory(taken);
        this.level.playSound(null, this.worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.7F, 1.0F);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        this.dropItems(this.getItem());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.deserialize(input.childOrEmpty("items"));
        String recipeStr = input.getStringOr("recipe", "");
        this.activeRecipeId = recipeStr.isEmpty() ? null : Identifier.tryParse(recipeStr);
        this.activeBatchSize = Math.max(1, input.getIntOr("batch_size", 1));
        this.stepIndex = input.getIntOr("step_index", 0);
        this.stepProgress = input.getFloatOr("step_progress", 0.0F);
        this.isfetGauge = input.getFloatOr("isfet_gauge", 0.0F);
        String statusStr = input.getStringOr("status", Status.IDLE.name());
        try {
            this.status = Status.valueOf(statusStr);
        } catch (IllegalArgumentException ignored) {
            this.status = Status.IDLE;
        }
        this.syncedSky = SkyLightKind.values()[Math.clamp(input.getIntOr("sky", 0), 0, SkyLightKind.values().length - 1)];
        this.syncedBeams = input.read("beams", OpticalNetwork.BeamSegment.CODEC.listOf()).orElse(List.of());
        this.syncedCanStart = input.getBooleanOr("can_start", false);
        this.syncedFaults = input.read("faults", MeridianFault.CODEC.listOf()).orElse(List.of());
        this.balance = input.read("balance", MeridianBalance.CODEC).orElse(MeridianBalance.EMPTY);
        this.lastClientState = null;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.items.serialize(output.child("items"));
        if (this.activeRecipeId != null) {
            output.putString("recipe", this.activeRecipeId.toString());
        }
        if (this.activeBatchSize > 1) {
            output.putInt("batch_size", this.activeBatchSize);
        }
        output.putInt("step_index", this.stepIndex);
        output.putFloat("step_progress", this.stepProgress);
        output.putFloat("isfet_gauge", this.isfetGauge);
        output.putString("status", this.status.name());
        output.putInt("sky", this.syncedSky.ordinal());
        output.putBoolean("can_start", this.syncedCanStart);
        output.store("balance", MeridianBalance.CODEC, this.balance);
        if (!this.syncedFaults.isEmpty()) {
            output.store("faults", MeridianFault.CODEC.listOf(), this.syncedFaults);
        }
        if (!this.syncedBeams.isEmpty()) {
            output.store("beams", OpticalNetwork.BeamSegment.CODEC.listOf(), this.syncedBeams);
        }
    }

    /**
     * The fields the clients read from the update tag: item, active recipe, step, Isfet gauge, status, balance, beams, sky,
     * start readiness and ray faults.
     */
    private record ClientState(
            ItemStack item,
            @Nullable Identifier activeRecipeId,
            int stepIndex,
            float isfetGauge,
            Status status,
            MeridianBalance balance,
            List<OpticalNetwork.BeamSegment> beams,
            SkyLightKind sky,
            boolean canStart,
            List<MeridianFault> faults
    ) {
        private static ClientState of(MeridianDaisBlockEntity dais) {
            return new ClientState(dais.getItem().copy(), dais.activeRecipeId, dais.stepIndex, dais.isfetGauge,
                    dais.status, dais.balance, List.copyOf(dais.syncedBeams), dais.syncedSky, dais.syncedCanStart,
                    List.copyOf(dais.syncedFaults));
        }
    }
}
