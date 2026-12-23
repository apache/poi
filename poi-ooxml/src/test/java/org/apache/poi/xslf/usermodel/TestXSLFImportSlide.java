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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.xslf.XSLFTestDataSamples;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideLayoutIdListEntry;
import org.openxmlformats.schemas.presentationml.x2006.main.CTSlideMasterIdListEntry;

/**
 * Slides, slide layouts and slide masters that are copied from one presentation to another
 */
public class TestXSLFImportSlide {

    /**
     * The ids of the masters and the layouts of a presentation, which each have a relationship
     * to a master or a layout and are unique
     */
    private static List<Long> masterAndLayoutIds(XMLSlideShow ppt) {
        List<Long> ids = new ArrayList<>();
        CTSlideMasterIdListEntry[] masterIds = ppt.getCTPresentation().getSldMasterIdLst().getSldMasterIdArray();
        assertEquals(ppt.getSlideMasters().size(), masterIds.length);
        for (int i = 0; i < masterIds.length; i++) {
            XSLFSlideMaster master = ppt.getSlideMasters().get(i);
            assertSame(master, ppt.getRelationById(masterIds[i].getId2()));
            ids.add(masterIds[i].getId());
            CTSlideLayoutIdListEntry[] layoutIds = master.getXmlObject().getSldLayoutIdLst().getSldLayoutIdArray();
            assertEquals(master.getSlideLayouts().length, layoutIds.length);
            for (CTSlideLayoutIdListEntry layoutId : layoutIds) {
                assertTrue(master.getRelationById(layoutId.getId2()) instanceof XSLFSlideLayout);
                ids.add(layoutId.getId());
            }
        }
        assertEquals(ids.size(), new HashSet<>(ids).size(), ids.toString());
        for (long id : ids) {
            assertTrue(id >= 0x80000000L, ids.toString());
        }
        return ids;
    }

    /**
     * All relationships of a master, its layouts and its theme are to parts of the package
     */
    private static void assertComplete(XSLFSlideMaster master) throws Exception {
        List<XSLFSheet> sheets = new ArrayList<>(Arrays.asList(master.getSlideLayouts()));
        sheets.add(master);
        for (XSLFSheet sheet : sheets) {
            assertEquals(Collections.emptyList(), TestXSLFImportContent.badRelationships(sheet), sheet.toString());
            PackagePart part = sheet.getPackagePart();
            for (PackageRelationship rel : part.getRelationships()) {
                if (rel.getTargetMode() == TargetMode.INTERNAL) {
                    assertNotNull(part.getRelatedPart(rel));
                }
            }
        }
        assertNotNull(master.getTheme());
    }

    @ParameterizedTest
    @ValueSource(strings = {"themes.pptx", "bug65551.pptx", "bug60715.pptx", "ececapstonespring2012.pptx",
            "ArtisticEffectSample.pptx", "bug65228.pptx"})
    void slidesWithTheirLayouts(String file) throws Exception {
        try (XMLSlideShow src = XSLFTestDataSamples.openSampleDocument(file); XMLSlideShow dst = new XMLSlideShow()) {
            Set<XSLFSlideMaster> used = new HashSet<>();
            for (XSLFSlide slide : src.getSlides()) {
                XSLFSlide copy = dst.importSlide(slide);
                used.add(slide.getSlideMaster());
                assertEquals(slide.getSlideLayout().getName(), copy.getSlideLayout().getName());
                assertEquals(slide.getShapes().size(), copy.getShapes().size());
            }
            // a master is copied once, with all its layouts
            assertEquals(1 + used.size(), dst.getSlideMasters().size());
            masterAndLayoutIds(dst);

            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                assertEquals(1 + used.size(), back.getSlideMasters().size());
                masterAndLayoutIds(back);
                for (XSLFSlideMaster master : back.getSlideMasters()) {
                    assertComplete(master);
                }
                for (int i = 0; i < src.getSlides().size(); i++) {
                    XSLFSlide slide = src.getSlides().get(i);
                    XSLFSlide copy = back.getSlides().get(i);
                    XSLFSlideLayout layout = slide.getSlideLayout();
                    XSLFSlideLayout layoutCopy = copy.getSlideLayout();
                    assertEquals(layout.getName(), layoutCopy.getName());
                    assertEquals(layout.getXmlObject().xmlText(), layoutCopy.getXmlObject().xmlText());
                    assertEquals(layout.getShapes().size(), layoutCopy.getShapes().size());
                    XSLFSlideMaster master = slide.getSlideMaster();
                    XSLFSlideMaster masterCopy = copy.getSlideMaster();
                    assertEquals(master.getShapes().size(), masterCopy.getShapes().size());
                    assertEquals(master.getSlideLayouts().length, masterCopy.getSlideLayouts().length);
                    assertEquals(master.getTheme().getName(), masterCopy.getTheme().getName());
                    assertEquals(master.getTheme().getXmlObject().xmlText(), masterCopy.getTheme().getXmlObject().xmlText());
                    assertEquals(master.getTheme().getMajorFont(), copy.getTheme().getMajorFont());
                    assertEquals(Collections.emptyList(), TestXSLFImportContent.badRelationships(copy));
                }
            }
        }
    }

    @Test
    void mastersAndLayouts() throws Exception {
        try (XMLSlideShow src = XSLFTestDataSamples.openSampleDocument("themes.pptx"); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlideMaster own = dst.getSlideMasters().get(0);
            assertSame(own, dst.importSlideMaster(own));
            assertSame(own.getSlideLayouts()[0], dst.importSlideLayout(own.getSlideLayouts()[0]));
            assertEquals(1, dst.getSlideMasters().size());
            // the list of pictures is made, and has to get the pictures of the masters
            int pictures = dst.getPictureData().size();
            dst.addPicture(new byte[]{1, 2, 3}, org.apache.poi.sl.usermodel.PictureData.PictureType.PNG);

            XSLFSlideMaster srcMaster = src.getSlideMasters().get(1);
            XSLFSlideLayout srcLayout = srcMaster.getSlideLayouts()[0];
            XSLFSlideLayout layout = dst.importSlideLayout(srcLayout);
            assertNotSame(srcLayout, layout);
            assertSame(dst, layout.getSlideShow());
            assertEquals(srcLayout.getName(), layout.getName());
            XSLFSlideMaster master = layout.getSlideMaster();
            assertSame(dst, master.getSlideShow());
            assertEquals(Arrays.asList(own, master), dst.getSlideMasters());
            assertEquals(srcMaster.getSlideLayouts().length, master.getSlideLayouts().length);

            // again, and by another layout of the master: nothing more is copied
            int parts = dst.getPackage().getParts().size();
            assertSame(layout, dst.importSlideLayout(srcLayout));
            assertSame(master, dst.importSlideMaster(srcMaster));
            XSLFSlideLayout other = dst.importSlideLayout(srcMaster.getSlideLayouts()[1]);
            assertSame(master, other.getSlideMaster());
            assertNotSame(layout, other);
            assertEquals(parts, dst.getPackage().getParts().size());

            // every master of the other presentation
            for (XSLFSlideMaster each : src.getSlideMasters()) {
                dst.importSlideMaster(each);
            }
            assertEquals(1 + src.getSlideMasters().size(), dst.getSlideMasters().size());
            // the list of pictures has those that came with the masters
            long media = dst.getPackage().getParts().stream()
                    .filter(part -> part.getPartName().getName().startsWith("/ppt/media/")).count();
            assertTrue(media > pictures + 1);
            assertEquals(media, dst.getPictureData().size());

            // a slide of this presentation with a layout that was copied
            XSLFSlide slide = dst.createSlide(layout);
            assertSame(layout, slide.getSlideLayout());
            assertSame(master.getTheme(), slide.getTheme());
            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                assertEquals(1 + src.getSlideMasters().size(), back.getSlideMasters().size());
                masterAndLayoutIds(back);
                // the master that was copied first is the first of the copies
                List<String> themes = new ArrayList<>();
                themes.add(srcMaster.getTheme().getName());
                for (XSLFSlideMaster each : src.getSlideMasters()) {
                    if (each != srcMaster) {
                        themes.add(each.getTheme().getName());
                    }
                }
                for (int i = 0; i < themes.size(); i++) {
                    XSLFSlideMaster copy = back.getSlideMasters().get(i + 1);
                    assertComplete(copy);
                    assertEquals(themes.get(i), copy.getTheme().getName());
                }
                assertEquals(srcLayout.getName(), back.getSlides().get(0).getSlideLayout().getName());
                assertEquals(srcMaster.getTheme().getName(), back.getSlides().get(0).getTheme().getName());
            }
        }
    }

    /**
     * A master is copied as it is in memory, not as it was read
     */
    @Test
    void changedMaster() throws Exception {
        try (XMLSlideShow src = new XMLSlideShow(); XMLSlideShow dst = new XMLSlideShow()) {
            XSLFSlideMaster srcMaster = src.getSlideMasters().get(0);
            XSLFAutoShape shape = srcMaster.createAutoShape();
            shape.setFillColor(Color.RED);
            shape.setText("Added to the master");
            srcMaster.getTheme().setName("Changed theme");
            XSLFSlideLayout srcLayout = srcMaster.getLayout(org.apache.poi.xslf.usermodel.SlideLayout.TITLE);
            srcLayout.createTextBox().setText("Added to the layout");
            XSLFSlide slide = src.createSlide(srcLayout);
            slide.getPlaceholder(0).setText("Title");

            XSLFSlide copy = dst.importSlide(slide);
            // a slide of the same presentation keeps its layout
            XSLFSlide second = dst.importSlide(copy);
            assertSame(copy.getSlideLayout(), second.getSlideLayout());
            assertEquals(2, dst.getSlideMasters().size());
            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                assertEquals(2, back.getSlideMasters().size());
                for (XSLFSlide read : back.getSlides()) {
                    assertEquals("Title", ((XSLFTextShape) read.getShapes().get(0)).getText());
                    assertEquals("Changed theme", read.getTheme().getName());
                    assertEquals(srcMaster.getShapes().size(), read.getSlideMaster().getShapes().size());
                    assertEquals(srcLayout.getShapes().size(), read.getSlideLayout().getShapes().size());
                    assertTrue(read.getSlideMaster().getXmlObject().xmlText().contains("Added to the master"));
                    assertTrue(read.getSlideLayout().getXmlObject().xmlText().contains("Added to the layout"));
                }
                // the master that the presentation had is as it was
                assertEquals(dst.getSlideMasters().get(0).getTheme().getName(),
                        back.getSlideMasters().get(0).getTheme().getName());
            }
        }
    }

    /**
     * The theme of a notes master that is added gets a name that the theme of no slide
     * master has
     */
    @Test
    void notesAfterImportedMaster() throws Exception {
        try (XMLSlideShow src = new XMLSlideShow(); XMLSlideShow dst = new XMLSlideShow()) {
            dst.importSlideMaster(src.getSlideMasters().get(0));
            XSLFSlide slide = dst.createSlide();
            dst.getNotesSlide(slide);
            try (XMLSlideShow back = XSLFTestDataSamples.writeOutAndReadBack(dst)) {
                assertEquals(2, back.getSlideMasters().size());
                assertNotNull(back.getNotesMaster());
                assertNotNull(back.getSlides().get(0).getNotes());
            }
        }
    }
}
