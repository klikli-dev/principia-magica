// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.coffer.CofferMenu;
import com.klikli_dev.principiamagica.content.golem.menu.GolemMenu;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskMenu;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletMenu;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardMenu;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeMenu;
import com.klikli_dev.principiamagica.content.seal.SealMenu;
import com.klikli_dev.principiamagica.content.stylus.pouch.LensPouchMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class MenuRegistry {
    public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(Registries.MENU, PrincipiaMagica.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<ScribesDeskMenu>> SCRIBES_DESK = MENU_TYPES.register("scribes_desk",
            () -> IMenuTypeExtension.<ScribesDeskMenu>create((windowId, inventory, data) -> new ScribesDeskMenu(windowId, inventory, data.readBlockPos())));

    public static final DeferredHolder<MenuType<?>, MenuType<GolemMenu>> GOLEM = MENU_TYPES.register("golem",
            () -> IMenuTypeExtension.<GolemMenu>create((windowId, inventory, data) -> new GolemMenu(windowId, inventory, data.readVarInt())));

    /**
     * The menu of every coffer tier, see {@link CofferMenu#fromNetwork}.
     */
    /**
     * The menu of a clay seal's settings, see {@link SealMenu#fromNetwork}.
     */
    public static final DeferredHolder<MenuType<?>, MenuType<SealMenu>> SEAL = MENU_TYPES.register("seal",
            () -> IMenuTypeExtension.<SealMenu>create(SealMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<CofferMenu>> COFFER = MENU_TYPES.register("coffer",
            () -> IMenuTypeExtension.<CofferMenu>create(CofferMenu::fromNetwork));

    /**
     * The menu of an order board, see {@link OrderBoardMenu#fromNetwork}.
     */
    public static final DeferredHolder<MenuType<?>, MenuType<OrderBoardMenu>> ORDER_BOARD = MENU_TYPES.register("order_board",
            () -> IMenuTypeExtension.<OrderBoardMenu>create(OrderBoardMenu::fromNetwork));

    /**
     * The pattern of a Recipe Tablet, see {@link RecipeTabletMenu#fromNetwork}.
     */
    public static final DeferredHolder<MenuType<?>, MenuType<RecipeTabletMenu>> RECIPE_TABLET = MENU_TYPES.register("recipe_tablet",
            () -> IMenuTypeExtension.<RecipeTabletMenu>create(RecipeTabletMenu::fromNetwork));

    /**
     * The principle picker of a Principle Gauge, see {@link PrincipleGaugeMenu#fromNetwork}.
     */
    public static final DeferredHolder<MenuType<?>, MenuType<PrincipleGaugeMenu>> PRINCIPLE_GAUGE = MENU_TYPES.register("principle_gauge",
            () -> IMenuTypeExtension.<PrincipleGaugeMenu>create(PrincipleGaugeMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<LensPouchMenu>> LENS_POUCH = MENU_TYPES.register("lens_pouch",
            () -> IMenuTypeExtension.<LensPouchMenu>create(LensPouchMenu::fromNetwork));
}
