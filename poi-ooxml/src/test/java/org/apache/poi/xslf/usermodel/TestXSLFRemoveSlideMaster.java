/* ====================================================================
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
==================================================================== */
package org.apache.poi.xslf.usermodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.xslf.XSLFTestDataSamples;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideLayoutIdListEntry;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideMasterIdListEntry;

/**
 * Slide masters and slide layouts that are removed from a presentation
 */
public class TestXSLFRemoveSlideMaster {

    /**
     * The names of the parts of a package that nothing refers to, and the relationships to
     * parts that the package does not have
     */
    private static Set<String> orphansAndDangling(OPCPackage pkg) throws Exception {
        Set<String> problems = new TreeSet<>();
        Set<String> seen = new HashSet<>();
        Deque<PackagePart> todo = new ArrayDeque<>();
        for (PackageRelationship rel : pkg.getRelationships()) {
            PackagePart part = pkg.getPart(rel);
            if (part != null && seen.add(part.getPartName().getName())) {
                todo.add(part);
            }
        }
        while (!todo.isEmpty()) {
            PackagePart part = todo.remove();
            for (PackageRelationship rel : part.getRelationships()) {
                if (rel.getTargetMode() != TargetMode.INTERNAL) {
                    continue;
                }
                PackagePart target;
                try {
                    target = part.getRelatedPart(rel);
                } catch (Exception e) {
                    target = null;
                }
                if (target == null) {
                    problems.add(part.getPartName() + " -> " + rel.getTargetURI());
                } else if (seen.add(target.getPartName().getName())) {
                    todo.add(target);
                }
            }
        }
        for (PackagePart part : pkg.getParts()) {
            if (!part.isRelationshipPart() && !seen.contains(part.getPartName().getName())) {
                problems.add(part.getPartName().getName());
            }
        }
        return problems;
    }

    /**
     * The masters and layouts of a presentation are those of its lists, in their order
     */
    private static void assertLists(XMLSlideShow ppt) throws Exception {
        CTSlideMasterIdListEntry[] masterIds = ppt.getCTPresentation().getSldMasterIdLst().getSldMasterIdArray();
        assertEquals(ppt.getSlideMasters().size(), masterIds.length);
        long masterParts = ppt.getPackage().getParts().stream()
                .filter(p -> p.getContentType().equals(XSLFRelation.SLIDE_MASTER.getContentType())).count();
        assertEquals(masterIds.length, masterParts);
        long layouts = 0;
        for (int i = 0; i < masterIds.length; i++) {
            XSLFSlideMaster master = ppt.getSlideMasters().get(i);
            assertSame(master, ppt.getRelationById(masterIds[i].getId2()));
            CTSlideLayoutIdListEntry[] layoutIds = master.getXmlObject().getSldLayoutIdLst().getSldLayoutIdArray();
            assertEquals(master.getAllSlideLayouts().size(), layoutIds.length);
            for (CTSlideLayoutIdListEntry layoutId : layoutIds) {
                assertTrue(master.getRelationById(layoutId.getId2()) instanceof XSLFSlideLayout);
            }
            layouts += layoutIds.length;
            assertNotNull(master.getTheme());
        }
        long layoutParts = ppt.getPackage().getParts().stream()
                .filter(p -> p.getContentType().equals(XSLFRelation.SLIDE_LAYOUT.getContentType())).count();
        assertEquals(layouts, layoutParts);
    }

    private static List<String> layoutNames(XMLSlideShow ppt) {
        List<String> names = new ArrayList<>();
        for (XSLFSlide slide : ppt.getSlides()) {
            names.add(slide.getSlideLayout().getName() + " of " + slide.getTheme().getName());
        }
        return names;
    }

    /**
     * Every master that no slide uses is removed, with its layouts, its theme and its pictures
     */
    @Test
    void unusedMasters() throws Exception {
        try (XMLSlideShow ppt = XSLFTestDataSamples.openSampleDocument("themes.pptx")) {
            assertEquals(Set.of(), orphansAndDangling(ppt.getPackage()));
            List<String> names = layoutNames(ppt);
            int masters = ppt.getSlideMasters().size();
            int parts = ppt.getPackage().getParts().size();
            int pictures = ppt.getPictureData().size();

            // a master that slides use stays, with everything it has
            XSLFSlideMaster used = ppt.getSlides().get(0).getSlideMaster();
            assertTrue(ppt.isUsed(used));
            assertThrows(IllegalStateException.class, () -> ppt.removeSlideMaster(used));
            assertEquals(masters, ppt.getSlideMasters().size());
            assertEquals(parts, ppt.getPackage().getParts().size());
            assertLists(ppt);

            // slides are removed, so that there are masters without slides
            while (ppt.getSlides().size() > 2) {
                ppt.removeSlide(ppt.getSlides().size() - 1);
            }
            names = names.subList(0, 2);
            int removed = 0;
            for (XSLFSlideMaster master : new ArrayList<>(ppt.getSlideMasters())) {
                if (!ppt.isUsed(master)) {
                    List<XSLFSlideLayout> layouts = master.getAllSlideLayouts();
                    XSLFTheme theme = master.getTheme();
                    ppt.removeSlideMaster(master);
                    removed++;
                    assertFalse(ppt.getSlideMasters().contains(master));
                    assertFalse(ppt.getPackage().containPart(master.getPackagePart().getPartName()));
                    assertFalse(ppt.getPackage().containPart(theme.getPackagePart().getPartName()));
                    for (XSLFSlideLayout layout : layouts) {
                        assertFalse(ppt.getPackage().containPart(layout.getPackagePart().getPartName()));
                    }
                    // not a second time
                    assertThrows(IllegalArgumentException.class, () -> ppt.removeSlideMaster(master));
                }
            }
            assertTrue(removed > 0);
            assertEquals(masters - removed, ppt.getSlideMasters().size());
            assertLists(ppt);
            assertEquals(Set.of(), orphansAndDangling(ppt.getPackage()));
            assertEquals(names, layoutNames(ppt));
            // the pictures of the masters went with them
            long media = ppt.getPackage().getParts().stream()
                    .filter(part -> part.getPartName().getName().startsWith("/ppt/media/")).count();
            assertTrue(media < pictures);
            assertEquals(media, ppt.getPictureData().size());

            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(masters - removed, back.getSlideMasters().size());
                assertLists(back);
                assertEquals(Set.of(), orphansAndDangling(back.getPackage()));
                assertEquals(names, layoutNames(back));
            }
        }
    }

    /**
     * The master a presentation started with can go when another one came, and the
     * presentation is then one of the other master
     */
    @Test
    void firstMaster() throws Exception {
        try (XMLSlideShow src = XSLFTestDataSamples.openSampleDocument("themes.pptx"); XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlideMaster first = ppt.getSlideMasters().get(0);
            // the only master stays
            assertFalse(ppt.isUsed(first));
            assertThrows(IllegalStateException.class, () -> ppt.removeSlideMaster(first));
            // a master of another presentation is not one to remove
            XSLFSlideMaster srcMaster = src.getSlideMasters().get(1);
            assertThrows(IllegalArgumentException.class, () -> ppt.removeSlideMaster(srcMaster));
            assertEquals(src.getSlideMasters().size(), src.getCTPresentation().getSldMasterIdLst().sizeOfSldMasterIdArray());

            XSLFSlideMaster master = ppt.importSlideMaster(srcMaster);
            XSLFSlide slide = ppt.createSlide(master.getSlideLayouts()[0]);
            ppt.removeSlideMaster(first);
            assertEquals(List.of(master), ppt.getSlideMasters());
            // the theme of the presentation was that of the master, and is not left behind
            assertFalse(ppt.getPackage().containPart(first.getTheme().getPackagePart().getPartName()));
            assertSame(master.getTheme(), ppt.getRelations().stream()
                    .filter(p -> p instanceof XSLFTheme).findFirst().orElse(null));
            assertLists(ppt);
            assertEquals(Set.of(), orphansAndDangling(ppt.getPackage()));
            // a new slide is one of the master that is left
            XSLFSlide second = ppt.createSlide();
            assertSame(master, second.getSlideMaster());
            // the copy is in use now
            assertThrows(IllegalStateException.class, () -> ppt.removeSlideMaster(master));

            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(1, back.getSlideMasters().size());
                assertLists(back);
                assertEquals(1, back.getPackage().getParts().stream()
                        .filter(p -> p.getContentType().equals(XSLFRelation.THEME.getContentType())).count());
                assertEquals(Set.of(), orphansAndDangling(back.getPackage()));
                assertEquals(srcMaster.getTheme().getName(), back.getSlideMasters().get(0).getTheme().getName());
                assertEquals(slide.getSlideLayout().getName(), back.getSlides().get(0).getSlideLayout().getName());
                assertEquals(2, back.getSlides().size());
            }
        }
    }

    /**
     * A master that was copied from another presentation and removed is copied again when it
     * is imported again
     */
    @Test
    void importedMasterIsImportedAgain() throws Exception {
        try (XMLSlideShow src = XSLFTestDataSamples.openSampleDocument("themes.pptx"); XMLSlideShow ppt = new XMLSlideShow()) {
            int parts = ppt.getPackage().getParts().size();
            int pictures = ppt.getPictureData().size();
            XSLFSlide srcSlide = src.getSlides().get(1);
            XSLFSlideLayout layout = ppt.importSlideLayout(srcSlide.getSlideLayout());
            XSLFSlideMaster master = layout.getSlideMaster();
            assertTrue(ppt.getPackage().getParts().size() > parts);

            ppt.removeSlideMaster(master);
            assertEquals(parts, ppt.getPackage().getParts().size());
            assertEquals(pictures, ppt.getPictureData().size());
            assertEquals(1, ppt.getSlideMasters().size());
            assertEquals(Set.of(), orphansAndDangling(ppt.getPackage()));

            XSLFSlide copy = ppt.importSlide(srcSlide);
            assertNotSame(master, copy.getSlideMaster());
            assertNotSame(layout, copy.getSlideLayout());
            assertEquals(2, ppt.getSlideMasters().size());
            assertLists(ppt);
            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertEquals(2, back.getSlideMasters().size());
                assertLists(back);
                assertEquals(srcSlide.getSlideLayout().getName(), back.getSlides().get(0).getSlideLayout().getName());
                assertEquals(srcSlide.getTheme().getName(), back.getSlides().get(0).getTheme().getName());
            }
        }
    }

    /**
     * Layouts that no slide has are removed from their master, which keeps the others
     */
    @Test
    void unusedLayouts() throws Exception {
        try (XMLSlideShow other = new XMLSlideShow(); XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlideMaster master = ppt.getSlideMasters().get(0);
            XSLFSlideLayout title = master.getLayout(SlideLayout.TITLE);
            XSLFSlideLayout content = master.getLayout(SlideLayout.TITLE_AND_CONTENT);
            ppt.createSlide(title).getPlaceholder(0).setText("Title");
            XSLFSlide second = ppt.createSlide(content);

            assertTrue(ppt.isUsed(title));
            assertThrows(IllegalStateException.class, () -> ppt.removeSlideLayout(title));
            assertThrows(IllegalArgumentException.class,
                    () -> ppt.removeSlideLayout(other.getSlideMasters().get(0).getSlideLayouts()[0]));
            int layouts = master.getSlideLayouts().length;
            assertTrue(layouts > 2);
            assertLists(ppt);

            XSLFSlideLayout blank = master.getLayout(SlideLayout.BLANK);
            assertFalse(ppt.isUsed(blank));
            ppt.removeSlideLayout(blank);
            assertNull(master.getLayout(SlideLayout.BLANK));
            assertEquals(layouts - 1, master.getSlideLayouts().length);
            assertFalse(ppt.getPackage().containPart(blank.getPackagePart().getPartName()));
            assertThrows(IllegalArgumentException.class, () -> ppt.removeSlideLayout(blank));
            assertLists(ppt);

            // all that no slide has
            for (XSLFSlideLayout layout : master.getSlideLayouts()) {
                if (!ppt.isUsed(layout)) {
                    ppt.removeSlideLayout(layout);
                }
            }
            assertEquals(2, master.getSlideLayouts().length);
            // a layout whose slide was removed
            ppt.removeSlide(1);
            assertNotNull(second);
            ppt.removeSlideLayout(content);
            assertEquals(List.of(title), master.getAllSlideLayouts());
            // the slide of the last layout is removed too, but a master keeps a layout
            ppt.removeSlide(0);
            assertFalse(ppt.isUsed(title));
            assertThrows(IllegalStateException.class, () -> ppt.removeSlideLayout(title));
            assertLists(ppt);
            assertEquals(Set.of(), orphansAndDangling(ppt.getPackage()));

            ppt.createSlide(title).getPlaceholder(0).setText("Again");
            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(ppt)) {
                assertLists(back);
                assertEquals(Set.of(), orphansAndDangling(back.getPackage()));
                assertEquals(1, back.getSlideMasters().get(0).getSlideLayouts().length);
                assertEquals(title.getName(), back.getSlides().get(0).getSlideLayout().getName());
                assertSame(back.getSlideMasters().get(0), back.getSlides().get(0).getSlideLayout().getSlideMaster());
            }
        }
    }
}
