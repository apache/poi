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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import org.apache.poi.xddf.usermodel.ColorSchemeIndex;
import org.apache.poi.xddf.usermodel.OnOffStyleType;
import org.apache.poi.xddf.usermodel.XDDFColorMapping;
import org.apache.poi.xddf.usermodel.XDDFTableStyle;
import org.apache.poi.xddf.usermodel.XDDFTableStyleTextStyle;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTablePartStyle;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableStyle;

class TestXSLFEffectsAndColorMapping {
    @Test
    void testTableStyleTextStyle() {
        CTTableStyle tableStyle = CTTableStyle.Factory.newInstance();
        CTTablePartStyle part = tableStyle.addNewWholeTbl();
        XSLFTableStyle style = new XSLFTableStyle(new XDDFTableStyle(tableStyle));

        assertNull(style.getTextStyle(XSLFTableStyle.TablePartStyle.wholeTbl));

        part.addNewTcTxStyle();
        XDDFTableStyleTextStyle textStyle = style.getTextStyle(XSLFTableStyle.TablePartStyle.wholeTbl);
        assertNotNull(textStyle);

        textStyle.setBold(OnOffStyleType.ON);
        assertEquals(OnOffStyleType.ON, textStyle.getBold());
    }

    @Test
    void testColorMappings() throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlideMaster master = ppt.getSlideMasters().get(0);
            XDDFColorMapping mapping = master.getColorMapping();
            assertNotNull(mapping);

            mapping.setBackground1(ColorSchemeIndex.DARK_1);
            assertEquals(ColorSchemeIndex.DARK_1, mapping.getBackground1());

            XSLFSlide slide = ppt.createSlide();
            assertNull(slide.getColorMappingOverride());
            XDDFColorMapping slideMapping = slide.getOrCreateColorMappingOverride();
            assertNotNull(slideMapping);
            assertFalse(slide.getXmlObject().getClrMapOvr().isSetMasterClrMapping());
            assertTrue(slide.getXmlObject().getClrMapOvr().isSetOverrideClrMapping());
            assertSame(slideMapping.getXmlObject(),
                slide.getOrCreateColorMappingOverride().getXmlObject());
            slideMapping.setAccent1(ColorSchemeIndex.LIGHT_1);
            assertEquals(ColorSchemeIndex.LIGHT_1, slide.getColorMappingOverride().getAccent1());

            XSLFSlideLayout layout = slide.getSlideLayout();
            assertNull(layout.getColorMappingOverride());
            XDDFColorMapping layoutMapping = layout.getOrCreateColorMappingOverride();
            assertNotNull(layoutMapping);
            assertFalse(layout.getXmlObject().getClrMapOvr().isSetMasterClrMapping());
            assertTrue(layout.getXmlObject().getClrMapOvr().isSetOverrideClrMapping());
            assertSame(layoutMapping.getXmlObject(),
                layout.getOrCreateColorMappingOverride().getXmlObject());

            XSLFNotes notes = ppt.getNotesSlide(slide);
            assertNull(notes.getColorMappingOverride());
            XDDFColorMapping notesMapping = notes.getOrCreateColorMappingOverride();
            assertNotNull(notesMapping);
            assertFalse(notes.getXmlObject().getClrMapOvr().isSetMasterClrMapping());
            assertTrue(notes.getXmlObject().getClrMapOvr().isSetOverrideClrMapping());
            assertSame(notesMapping.getXmlObject(),
                notes.getOrCreateColorMappingOverride().getXmlObject());

            XSLFNotesMaster notesMaster = ppt.getNotesMaster();
            assertNotNull(notesMaster.getColorMapping());
        }
    }

    @Test
    void testColorMappingOverrideRoundTrip() throws IOException {
        byte[] data;
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFSlide slide = ppt.createSlide();
            slide.getOrCreateColorMappingOverride().setAccent1(ColorSchemeIndex.ACCENT_3);
            slide.getSlideLayout().getOrCreateColorMappingOverride().setAccent2(ColorSchemeIndex.ACCENT_4);
            ppt.getNotesSlide(slide).getOrCreateColorMappingOverride().setAccent3(ColorSchemeIndex.ACCENT_5);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ppt.write(out);
            data = out.toByteArray();
        }

        try (XMLSlideShow ppt = new XMLSlideShow(new ByteArrayInputStream(data))) {
            XSLFSlide slide = ppt.getSlides().get(0);
            assertEquals(ColorSchemeIndex.ACCENT_3, slide.getColorMappingOverride().getAccent1());
            assertEquals(ColorSchemeIndex.ACCENT_4,
                slide.getSlideLayout().getColorMappingOverride().getAccent2());
            assertEquals(ColorSchemeIndex.ACCENT_5,
                ppt.getNotesSlide(slide).getColorMappingOverride().getAccent3());
        }
    }
}
