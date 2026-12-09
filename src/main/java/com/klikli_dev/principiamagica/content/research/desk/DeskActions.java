// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.archaeology.relic.ostracon.FormulaOstraconItem;
import com.klikli_dev.principiamagica.content.archaeology.seal.Attunement;
import com.klikli_dev.principiamagica.content.archaeology.seal.CylinderSealData;
import com.klikli_dev.principiamagica.content.archaeology.seal.CylinderSealItem;
import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.seshta.Seshta;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusItem;
import com.klikli_dev.principiamagica.content.research.seshta.Mark;
import com.klikli_dev.principiamagica.content.research.seshta.Marks;
import com.klikli_dev.principiamagica.content.research.seshta.SequenceFit;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import com.mojang.datafixers.util.Either;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * The server side of the Scribe's Desk. Every action is validated here, the client only asks for it. Nothing a client sends is trusted:
 * the readings must be known to the player, the candidates must be eligible for the seshta, and gaps are filled from the seshta itself.
 * <p>
 * The offering slot takes one action, decided by what the slot holds, see {@link #modeOf}. Both the sacrifice and the pour need the gap the
 * player selected, and it must be open: the probe is spent on that gap alone. A sacrifice never fills a gap, it marks the selected gap with
 * the best mark its principles give. A pour fills the gaps its chain fits. Without a fit, it is a probe of the selected gap, keyed by the chain.
 */
public final class DeskActions {

    /**
     * What the offering slot does with its item. The client shows it on the action button, the server decides it.
     */
    public enum Mode {
        /**
         * Consume the item and mark the open gaps.
         */
        SACRIFICE,
        /**
         * Consume the libation of the phial, fill or mark the gaps.
         */
        POUR,
        /**
         * Nothing in the slot.
         */
        IDLE_EMPTY,
        /**
         * An item without principles.
         */
        IDLE_PROFANE,
        /**
         * An empty clay phial.
         */
        IDLE_EMPTY_PHIAL,
        /**
         * A cylinder seal with charges: one charge probes every open gap of the papyrus, see {@link #seal}. It needs no selected gap.
         */
        SEAL,
        /**
         * A cylinder seal without charges. A seal crumbles after its last charge, so only a stack from before that (with no charges) is ever
         * shown as spent. It is refused, and it cannot be recharged.
         */
        IDLE_SPENT_SEAL
    }

    private DeskActions() {
    }

    /**
     * What the offering slot holds, and what pressing the action button does with it.
     *
     * @return the mode of the stack.
     */
    public static Mode modeOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return Mode.IDLE_EMPTY;
        }
        if (stack.is(ItemRegistry.CLAY_PHIAL.get())) {
            return ClayPhialItem.getStored(stack).isEmpty() ? Mode.IDLE_EMPTY_PHIAL : Mode.POUR;
        }
        Optional<CylinderSealData> seal = CylinderSealItem.data(stack);
        if (seal.isPresent()) {
            return seal.get().isSpent() ? Mode.IDLE_SPENT_SEAL : Mode.SEAL;
        }
        if (FormulaOstraconItem.chain(stack).isPresent()) {
            return Mode.POUR;
        }
        return Offerings.get(stack).isPresent() ? Mode.SACRIFICE : Mode.IDLE_PROFANE;
    }

    /**
     * A papyrus in the papyrus slot, with the seshta it is for.
     */
    private record Desk(ItemStack papyrus, SeshtaPapyrusData data, Seshta seshta) {

        List<Holder<Principle>> principles() {
            return this.seshta.principles();
        }
    }

    /**
     * The action of the offering slot: a pour for a filled phial, a sacrifice for any other item with principles. Anything else is refused.
     *
     * @param gap the selected gap the action is made on, see {@link #sacrifice}.
     * @return true if the action was done.
     */
    public static boolean act(ServerPlayer player, Container papyrusSlot, Container offeringSlot, int gap) {
        return switch (modeOf(offeringSlot.getItem(0))) {
            case POUR -> pour(player, papyrusSlot, offeringSlot, gap);
            case SACRIFICE -> sacrifice(player, papyrusSlot, offeringSlot, gap);
            case IDLE_EMPTY -> fail(player, "message.principiamagica.scribes_desk.nothing_to_sacrifice");
            case IDLE_PROFANE -> fail(player, "hud.principiamagica.nothing_to_read");
            case IDLE_EMPTY_PHIAL -> fail(player, "message.principiamagica.scribes_desk.nothing_to_pour");
            case SEAL -> seal(player, papyrusSlot, offeringSlot);
            case IDLE_SPENT_SEAL -> fail(player, "message.principiamagica.scribes_desk.seal_spent");
        };
    }

    /**
     * Probes every open gap of the papyrus at once with the cylinder seal in the slot. For each open gap, the seal answers whether the gap's
     * principle is in its attunement, see {@link Attunement#holds}. Every eligible candidate of the gap that gives the other answer cannot be
     * the gap's principle, so it is crossed out. The gap's own principle always gives the same answer, so it is never crossed out.
     * <p>
     * One use spends one charge. A use that crosses out no new candidate is refused, and keeps its charge. The probe needs no selected gap,
     * and it writes no probe row: the crossed out candidates are the record of it. The last charge crumbles the seal: it is removed from the
     * slot, with a break sound.
     *
     * @return true if the seal probed the papyrus.
     */
    public static boolean seal(ServerPlayer player, Container papyrusSlot, Container sealSlot) {
        Optional<Desk> desk = openDesk(player, papyrusSlot);
        if (desk.isEmpty()) {
            return false;
        }
        ItemStack stack = sealSlot.getItem(0);
        Optional<CylinderSealData> seal = CylinderSealItem.data(stack);
        if (seal.isEmpty() || seal.get().isSpent()) {
            return fail(player, "message.principiamagica.scribes_desk.seal_spent");
        }

        int before = crossedOutCount(desk.get().data());
        SeshtaPapyrusData next = desk.get().data();
        for (int position : desk.get().data().unfilledPositions()) {
            next = ruleOutInconsistent(next, desk.get(), position, seal.get().attunement());
        }
        int crossed = crossedOutCount(next) - before;
        if (crossed <= 0) {
            playDud(player);
            return fail(player, "message.principiamagica.scribes_desk.seal_nothing_to_cross");
        }

        commit(papyrusSlot, desk.get(), next);
        CylinderSealData spent = seal.get().spendCharge();
        Component attunement = seal.get().attunement().displayName();
        playSound(player, SoundRegistry.CYLINDER_SEAL_IMPRESS.get());
        if (spent.isSpent()) {
            sealSlot.setItem(0, ItemStack.EMPTY);
            playSound(player, SoundEvents.ITEM_BREAK.value());
            player.sendOverlayMessage(Component.translatable("message.principiamagica.scribes_desk.sealed_crumbled", crossed, attunement));
        } else {
            stack.set(DataComponentRegistry.CYLINDER_SEAL_DATA.get(), spent);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.scribes_desk.sealed", crossed, attunement));
        }
        sealSlot.setChanged();
        return true;
    }

    /**
     * Sacrifices one item of the slot to the desk. The probe is made on the selected gap: it takes the best mark over the principles of the
     * item's reading for that gap, and the reading is recorded if it was unread. Profane items are refused and not consumed.
     *
     * @param gap the position of the selected gap, which must be open. Only this gap is probed.
     * @return true if the item was sacrificed.
     */
    public static boolean sacrifice(ServerPlayer player, Container papyrusSlot, Container sacrificeSlot, int gap) {
        Optional<Desk> desk = openDesk(player, papyrusSlot);
        if (desk.isEmpty() || !selectOpenGap(player, desk.get(), gap)) {
            return false;
        }
        ItemStack item = sacrificeSlot.getItem(0);
        if (item.isEmpty()) {
            return fail(player, "message.principiamagica.scribes_desk.nothing_to_sacrifice");
        }
        Readings.ReadResult result = Readings.read(player, item);
        if (result == Readings.ReadResult.PROFANE) {
            return fail(player, "hud.principiamagica.nothing_to_read");
        }
        Optional<Offering> offering = Offerings.get(item);
        if (offering.isEmpty()) {
            return fail(player, "hud.principiamagica.nothing_to_read");
        }

        List<Holder<Principle>> principles = Seshta.expand(offering.get().chain().links());
        Mark mark = Marks.best(principles, desk.get().principles().get(gap));
        SeshtaPapyrusData next = desk.get().data().withProbe(Either.left(Readings.itemId(item.getItem())), gap, mark);
        if (mark == Mark.NONE) {
            next = ruleOutRelated(next, desk.get(), gap, principles);
        }
        commit(papyrusSlot, desk.get(), next);
        sacrificeSlot.removeItem(0, 1);
        playSound(player, SoundEvents.BOOK_PAGE_TURN);
        if (result == Readings.ReadResult.NEW) {
            player.sendOverlayMessage(Readings.newReadingMessage(item.getItem(), "message.principiamagica.scribes_desk.sacrificed_read",
                    "message.principiamagica.scribes_desk.sacrificed_read_kin"));
        } else {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.scribes_desk.sacrificed", item.getHoverName()));
        }
        return true;
    }

    /**
     * Pours the libation of the phial into the desk. The libation is consumed and the phial stays, empty. On a fit, the gaps the fit covers
     * are filled. Otherwise the probe is made on the selected gap: it takes the best mark of the chain for that gap, keyed by the chain.
     *
     * @param gap the position of the selected gap, which must be open, see {@link #sacrifice}.
     * @return true if the libation was poured.
     */
    public static boolean pour(ServerPlayer player, Container papyrusSlot, Container phialSlot, int gap) {
        Optional<Desk> desk = openDesk(player, papyrusSlot);
        if (desk.isEmpty() || !selectOpenGap(player, desk.get(), gap)) {
            return false;
        }
        ItemStack phial = phialSlot.getItem(0);
        Optional<Chain> poured = pouredChain(phial);
        if (poured.isEmpty()) {
            return fail(player, "message.principiamagica.scribes_desk.nothing_to_pour");
        }

        Chain chain = poured.get();
        List<Holder<Principle>> principles = Seshta.expand(chain.links());
        SeshtaPapyrusData next = desk.get().data();
        // A fitting pour fills one place its chain fits: the one covering the selected gap, else the leftmost. The libation is spent either way.
        List<SequenceFit.Fit> fits = SequenceFit.fits(principles, desk.get().principles(), desk.get().data().unfilledPositions());
        boolean fitting = !fits.isEmpty();
        if (fitting) {
            int chosen = SequenceFit.choose(SequenceFit.placementsOf(fits), gap);
            next = fillAll(next, desk.get(), fits.get(chosen).fills());
        } else {
            Mark mark = Marks.best(principles, desk.get().principles().get(gap));
            next = next.withProbe(Either.right(chain), gap, mark);
            if (mark == Mark.NONE) {
                next = ruleOutRelated(next, desk.get(), gap, principles);
            }
        }
        commit(papyrusSlot, desk.get(), next);
        spendPoured(phialSlot, phial);
        playSound(player, SoundEvents.BUCKET_EMPTY);
        player.sendOverlayMessage(Component.translatable(fitting
                ? "message.principiamagica.scribes_desk.poured_fit"
                : "message.principiamagica.scribes_desk.poured_hint", chain.text()));
        return true;
    }

    /**
     * Uses a reading of the player to fill one place the reading fits: the place covering the selected gap, else the leftmost. The reading
     * must be known to the player, see {@link Readings#knownChains}. A reading that fits elsewhere stays usable for the next click.
     *
     * @param preferredGap the selected gap, or -1 for none.
     * @return true if the reading was used.
     */
    public static boolean read(ServerPlayer player, Container papyrusSlot, Chain chain, int preferredGap) {
        Optional<Desk> desk = openDesk(player, papyrusSlot);
        if (desk.isEmpty()) {
            return false;
        }
        if (!Readings.knownChains(player).contains(chain)) {
            return fail(player, "message.principiamagica.scribes_desk.unknown_reading");
        }
        List<SequenceFit.Fit> fits = SequenceFit.fits(Seshta.expand(chain.links()), desk.get().principles(), desk.get().data().unfilledPositions());
        int chosen = SequenceFit.choose(SequenceFit.placementsOf(fits), preferredGap);
        if (chosen < 0) {
            return fail(player, "message.principiamagica.scribes_desk.no_fit");
        }
        commit(papyrusSlot, desk.get(), fillAll(desk.get().data(), desk.get(), fits.get(chosen).fills()));
        playSound(player, SoundEvents.BOOK_PAGE_TURN);
        return true;
    }

    /**
     * Crosses a principle out as a candidate of an unfilled gap, or undoes that. Only eligible principles of the seshta's tier can be
     * candidates.
     *
     * @return true if the candidate changed.
     */
    public static boolean toggleCandidate(ServerPlayer player, Container papyrusSlot, int gap, Identifier principle, boolean crossedOut) {
        Optional<Desk> desk = openDesk(player, papyrusSlot);
        if (desk.isEmpty()) {
            return false;
        }
        Optional<SeshtaPapyrusData.Gap> target = desk.get().data().gap(gap);
        if (target.isEmpty() || target.get().isFilled()) {
            return fail(player, "message.principiamagica.scribes_desk.not_a_candidate");
        }
        Optional<Holder.Reference<Principle>> holder = PrincipiaMagicaRegistries.PRINCIPLE.get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.PRINCIPLE, principle));
        if (holder.isEmpty() || !Seshta.isEligible(desk.get().seshta().tier(), holder.get())) {
            return fail(player, "message.principiamagica.scribes_desk.not_a_candidate");
        }
        commit(papyrusSlot, desk.get(), desk.get().data().withCandidate(gap, principle, crossedOut));
        return true;
    }

    /**
     * @return what the menu may show of the papyrus in the papyrus slot: the revealed principles, and the readings of the player that fit, with
     * the open gaps they fill.
     */
    public static DeskView view(ServerPlayer player, ItemStack papyrus) {
        Optional<SeshtaPapyrusData> data = SeshtaPapyrusItem.data(papyrus);
        if (data.isEmpty()) {
            return DeskView.EMPTY;
        }
        Optional<Holder.Reference<Seshta>> seshta = seshtaOf(player, data.get());
        if (seshta.isEmpty()) {
            return DeskView.EMPTY;
        }
        List<Holder<Principle>> principles = seshta.get().value().principles();
        Set<Integer> unfilled = data.get().unfilledPositions();

        List<Optional<Holder<Principle>>> revealed = new ArrayList<>(principles.size());
        for (int position = 0; position < principles.size(); position++) {
            boolean hidden = unfilled.contains(position);
            revealed.add(hidden ? Optional.empty() : Optional.of(principles.get(position)));
        }

        List<DeskView.Fitting> fitting = new ArrayList<>();
        if (!unfilled.isEmpty()) {
            for (Chain chain : Readings.knownChains(player)) {
                List<SequenceFit.Fit> fits = SequenceFit.fits(Seshta.expand(chain.links()), principles, unfilled);
                if (!fits.isEmpty()) {
                    fitting.add(new DeskView.Fitting(chain, SequenceFit.placementsOf(fits)));
                }
            }
        }
        return new DeskView(principles.size(), revealed, fitting);
    }

    /**
     * @return the chain a pour uses: the libation of a filled clay phial, or the chain of a formula ostracon. Empty for anything else.
     */
    private static Optional<Chain> pouredChain(ItemStack stack) {
        if (stack.is(ItemRegistry.CLAY_PHIAL.get())) {
            Libation libation = ClayPhialItem.getStored(stack);
            return libation.isEmpty() ? Optional.empty() : Optional.of(libation.chain());
        }
        return FormulaOstraconItem.chain(stack);
    }

    /**
     * A pour spends its item: a clay phial stays, empty. A formula ostracon is used up.
     */
    private static void spendPoured(Container slot, ItemStack stack) {
        if (stack.is(ItemRegistry.CLAY_PHIAL.get())) {
            stack.remove(DataComponentRegistry.STORED_LIBATION.get());
            slot.setChanged();
        } else {
            slot.removeItem(0, 1);
        }
    }

    private static void playSound(ServerPlayer player, SoundEvent sound) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS);
    }

    /**
     * The dud of a seal that would rule nothing out: vanilla's dispenser fail click, sent to this player alone. The seal keeps its charge, and the
     * action bar says why, so the click tells the player that the press did nothing.
     */
    private static void playDud(ServerPlayer player) {
        player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.DISPENSER_FAIL), SoundSource.PLAYERS,
                player.getX(), player.getY(), player.getZ(), 1.0F, 1.0F, player.level().getRandom().nextLong()));
    }

    private static Optional<Desk> openDesk(ServerPlayer player, Container papyrusSlot) {
        ItemStack papyrus = papyrusSlot.getItem(0);
        Optional<SeshtaPapyrusData> data = SeshtaPapyrusItem.data(papyrus);
        if (data.isEmpty()) {
            fail(player, "message.principiamagica.scribes_desk.no_papyrus");
            return Optional.empty();
        }
        if (data.get().solved()) {
            fail(player, "message.principiamagica.scribes_desk.solved");
            return Optional.empty();
        }
        Optional<Holder.Reference<Seshta>> seshta = seshtaOf(player, data.get());
        if (seshta.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Desk(papyrus, data.get(), seshta.get().value()));
    }

    private static Optional<Holder.Reference<Seshta>> seshtaOf(ServerPlayer player, SeshtaPapyrusData data) {
        return player.level().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.SESHTA)
                .get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.SESHTA, data.seshta()));
    }

    /**
     * A none probe says that no principle of the probe shares a primal with the gap's principle, so the gap is not any eligible principle that
     * shares a primal with the probe. Those candidates are crossed out for the gap, in the same action. The gap's own principle shares no
     * primal with the probe, so it is never crossed out. The player can still restore a cell by hand.
     */
    private static SeshtaPapyrusData ruleOutRelated(SeshtaPapyrusData data, Desk desk, int gap, List<Holder<Principle>> probePrinciples) {
        Set<Identifier> probePrimals = new HashSet<>();
        for (Holder<Principle> probe : probePrinciples) {
            probePrimals.addAll(Marks.primals(probe));
        }
        SeshtaPapyrusData next = data;
        for (Holder.Reference<Principle> candidate : PrincipiaMagicaRegistries.PRINCIPLE.listElements().toList()) {
            if (!Seshta.isEligible(desk.seshta().tier(), candidate) || Collections.disjoint(Marks.primals(candidate), probePrimals)) {
                continue;
            }
            next = next.withCandidate(gap, candidate.unwrapKey().orElseThrow().identifier(), true);
        }
        return next;
    }

    /**
     * Crosses out the eligible candidates of the gap whose answer to the attunement differs from the gap's own answer, see {@link #seal}.
     */
    private static SeshtaPapyrusData ruleOutInconsistent(SeshtaPapyrusData data, Desk desk, int gap, Attunement attunement) {
        boolean answer = attunement.holds(desk.principles().get(gap));
        SeshtaPapyrusData next = data;
        for (Holder.Reference<Principle> candidate : PrincipiaMagicaRegistries.PRINCIPLE.listElements().toList()) {
            if (!Seshta.isEligible(desk.seshta().tier(), candidate) || attunement.holds(candidate) == answer) {
                continue;
            }
            next = next.withCandidate(gap, candidate.unwrapKey().orElseThrow().identifier(), true);
        }
        return next;
    }

    /**
     * @return the number of candidates crossed out over all the gaps of the papyrus.
     */
    private static int crossedOutCount(SeshtaPapyrusData data) {
        int count = 0;
        for (SeshtaPapyrusData.Gap gap : data.gaps()) {
            count += gap.crossedOut().size();
        }
        return count;
    }

    /**
     * A probe is made on the selected gap, which must be one of the open gaps. Otherwise the action is refused, and nothing is consumed.
     */
    private static boolean selectOpenGap(ServerPlayer player, Desk desk, int gap) {
        if (!desk.data().unfilledPositions().contains(gap)) {
            return fail(player, "message.principiamagica.scribes_desk.select_gap");
        }
        return true;
    }

    /**
     * Fills the positions with the principles of the seshta. The sequence is the truth, so a fit fills the right principle.
     */
    private static SeshtaPapyrusData fillAll(SeshtaPapyrusData data, Desk desk, Set<Integer> positions) {
        SeshtaPapyrusData next = data;
        for (int position : positions) {
            next = next.withFilled(position, desk.principles().get(position));
        }
        return next;
    }

    private static void commit(Container papyrusSlot, Desk desk, SeshtaPapyrusData next) {
        if (!next.equals(desk.data())) {
            desk.papyrus().set(DataComponentRegistry.SESHTA_PAPYRUS.get(), next);
            papyrusSlot.setChanged();
        }
    }

    private static boolean fail(ServerPlayer player, String key) {
        player.sendOverlayMessage(Component.translatable(key));
        return false;
    }
}
