// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageJob;
import com.klikli_dev.principiamagica.content.golem.menu.GolemMenuLayout;
import com.klikli_dev.principiamagica.content.golem.menu.JobTabLayout;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;

import java.util.ArrayList;
import java.util.List;

/**
 * Gametest of the job tab of the jobs that list their containers: nothing in the header overlaps, shared or not.
 */
public class JobTabLayoutGameTests {

    public static void headerControlsDoNotOverlap(GameTestHelper helper) {
        assertJob(helper, StorageJob.KEY, List.of(ContainerRole.INTAKE, ContainerRole.SORTED, ContainerRole.CATCH_ALL));
        assertJob(helper, CraftingJob.KEY, List.of(ContainerRole.BOTH, ContainerRole.SUPPLY, ContainerRole.DEPOSIT));
        helper.succeed();
    }

    /**
     * The job has no zone, so its tab is the list with the header, and its groups are the roles given. No two things in the header or the list
     * overlap, and all lie on the panel.
     */
    private static void assertJob(GameTestHelper helper, ResourceKey<GolemJob> key, List<ContainerRole> groups) {
        GolemJob job = PrincipiaMagicaRegistries.GOLEM_JOB.get(key).orElseThrow().value();
        helper.assertTrue(!job.hasZone(), key + " has a header of its own only without a zone");
        helper.assertTrue(job.linkRoles().equals(groups), key + " lists " + job.linkRoles());
        ContentRect content = GolemMenuLayout.content(new ContentRect(0, 0, GolemMenuLayout.PANEL_WIDTH, GolemMenuLayout.PANEL_HEIGHT));
        boolean crafting = job instanceof CraftingJob;

        for (boolean shared : new boolean[]{false, true}) {
            List<ContentRect> boxes = new ArrayList<>(JobTabLayout.header(shared));
            if (crafting) {
                boxes.add(JobTabLayout.CRAFTING_INSET);
                boxes.add(JobTabLayout.TABLET_DIVIDER);
                boxes.add(JobTabLayout.TABLET_STRIP);
            } else {
                boxes.add(JobTabLayout.INSET);
            }
            assertNonOverlappingOnPanel(helper, content, boxes, "shared: " + shared);

            if (crafting) {
                List<ContentRect> stripItems = JobTabLayout.tabletStrip();
                assertNonOverlappingOnPanel(helper, content, stripItems, "tablet strip");
                for (ContentRect item : stripItems) {
                    helper.assertTrue(inside(item, JobTabLayout.TABLET_STRIP), item + " lies outside " + JobTabLayout.TABLET_STRIP);
                }
                helper.assertTrue(inside(JobTabLayout.TABLET_SLOT, JobTabLayout.TABLET_SLOT_BG), "Tablet slot must lie inside its background");
                helper.assertTrue(inside(JobTabLayout.TABLET_EMPTY_TEXT, JobTabLayout.TABLET_STRIP), "Empty label lies outside tablet strip");
                helper.assertTrue(!overlap(JobTabLayout.TABLET_SLOT_BG, JobTabLayout.TABLET_EMPTY_TEXT), "Empty label overlaps tablet slot");
                List<ContentRect> selfStrip = JobTabLayout.selfTabletStrip();
                assertNonOverlappingOnPanel(helper, content, selfStrip, "self tablet strip");
                for (ContentRect item : selfStrip) {
                    helper.assertTrue(inside(item, JobTabLayout.TABLET_STRIP), item + " lies outside " + JobTabLayout.TABLET_STRIP);
                }
            }
        }
    }

    private static void assertNonOverlappingOnPanel(GameTestHelper helper, ContentRect content, List<ContentRect> boxes, String context) {
        for (int first = 0; first < boxes.size(); first++) {
            ContentRect box = boxes.get(first);
            helper.assertTrue(box.width() > 0 && box.height() > 0 && box.x() >= 0 && box.y() >= 0
                    && box.x() + box.width() <= content.width() && box.y() + box.height() <= content.height(), box + " lies off the panel (" + context + ")");
            for (ContentRect other : boxes.subList(first + 1, boxes.size())) {
                helper.assertTrue(!overlap(box, other), box + " overlaps " + other + ", " + context);
            }
        }
    }

    private static boolean inside(ContentRect inner, ContentRect outer) {
        return inner.x() >= outer.x()
                && inner.y() >= outer.y()
                && inner.x() + inner.width() <= outer.x() + outer.width()
                && inner.y() + inner.height() <= outer.y() + outer.height();
    }

    private static boolean overlap(ContentRect a, ContentRect b) {
        return a.x() < b.x() + b.width() && b.x() < a.x() + a.width() && a.y() < b.y() + b.height() && b.y() < a.y() + a.height();
    }
}
