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

package org.apache.poi.xddf.usermodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import org.apache.poi.ooxml.POIXMLTypeLoader;
import org.junit.jupiter.api.Test;

class TestXDDFThemeModel {

    @Test
    void testThemeRoundTrip() throws Exception {
        XDDFThemeDocument document = XDDFThemeDocument.newInstance();
        XDDFOfficeStyleSheet theme = document.getOrCreateTheme();
        theme.setName("Test Theme");

        XDDFThemeElements elements = theme.getOrCreateThemeElements();
        XDDFColorScheme colors = elements.getOrCreateColorScheme();
        colors.setColor(ColorSchemeIndex.ACCENT_1, XDDFColor.from(new byte[] {1, 2, 3}));
        assertNotNull(colors.getColor(ColorSchemeIndex.ACCENT_1));
        assertNotNull(colors.getColor("accent1"));
        assertNull(colors.getColor("unknown"));

        XDDFFontScheme fonts = elements.getOrCreateFontScheme();
        fonts.setName("Test Fonts");
        XDDFFontCollection major = fonts.getOrCreateMajorFont();
        major.getOrCreateLatin().setTypeface("Major Latin");
        major.getOrCreateEastAsian().setTypeface("Major EA");
        major.getOrCreateComplexScript().setTypeface("Major CS");
        major.addSupplementalFont("Jpan", "Japanese");

        assertEquals("Major Latin", major.getLatinTypeface());
        assertEquals("Major EA", major.getEastAsianTypeface());
        assertEquals("Major CS", major.getComplexScriptTypeface());
        assertEquals("Japanese", major.getTypeface("Jpan"));
        assertNull(major.getTypeface("missing"));
        assertEquals(1, major.getSupplementalFonts().size());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        document.save(out, POIXMLTypeLoader.DEFAULT_XML_OPTIONS);

        XDDFThemeDocument copy = XDDFThemeDocument.parse(
            new ByteArrayInputStream(out.toByteArray()), POIXMLTypeLoader.DEFAULT_XML_OPTIONS);
        assertEquals("Test Theme", copy.getTheme().getName());
        assertEquals("Test Fonts", copy.getTheme().getThemeElements().getFontScheme().getName());
        assertEquals("Japanese", copy.getTheme().getThemeElements().getFontScheme()
            .getMajorFont().getTypeface("Jpan"));
    }

    @Test
    void testGetOrCreateColorInitializesEmptySchemeColor() {
        XDDFThemeDocument document = XDDFThemeDocument.newInstance();
        XDDFColorScheme colors = document.getOrCreateTheme()
            .getOrCreateThemeElements().getOrCreateColorScheme();

        // a missing scheme color is created with a black placeholder
        XDDFColor color = colors.getOrCreateColor(ColorSchemeIndex.ACCENT_1);
        assertNotNull(color);
        assertTrue(color instanceof XDDFColorRgbBinary);
        assertEquals(new Color(0, 0, 0), ((XDDFColorRgbBinary) color).toAWTColor());

        // the returned color can be modified
        ((XDDFColorRgbBinary) color).setValue(new byte[] {1, 2, 3});
        assertEquals(new Color(1, 2, 3), ((XDDFColorRgbBinary) colors.getColor(ColorSchemeIndex.ACCENT_1)).toAWTColor());

        // an existing color is not reset to the placeholder
        XDDFColor existing = colors.getOrCreateColor(ColorSchemeIndex.ACCENT_1);
        assertEquals(new Color(1, 2, 3), ((XDDFColorRgbBinary) existing).toAWTColor());

        // a pre-existing empty color container is initialized, too
        colors.getXmlObject().addNewAccent2();
        XDDFColor initialized = colors.getOrCreateColor(ColorSchemeIndex.ACCENT_2);
        assertNotNull(initialized);
        assertTrue(initialized instanceof XDDFColorRgbBinary);

        assertNull(colors.getOrCreateColor(null));
    }

    @Test
    void testTableStyleListRoundTrip() throws Exception {
        XDDFTableStyleListDocument document = XDDFTableStyleListDocument.newInstance();
        XDDFTableStyleList list = document.getOrCreateTableStyleList();
        list.setDefaultStyleId("{00000000-0000-0000-0000-000000000001}");

        XDDFTableStyle style = list.addStyle();
        style.setStyleId("{00000000-0000-0000-0000-000000000002}");
        style.setStyleName("Test Style");

        assertEquals(1, list.size());
        assertEquals(1, list.getStyles().size());
        assertEquals("Test Style", list.get(0).getStyleName());
        assertEquals("{00000000-0000-0000-0000-000000000001}", list.getDefaultStyleId());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        document.save(out, POIXMLTypeLoader.DEFAULT_XML_OPTIONS);

        XDDFTableStyleListDocument copy = XDDFTableStyleListDocument.parse(
            new ByteArrayInputStream(out.toByteArray()), POIXMLTypeLoader.DEFAULT_XML_OPTIONS);
        assertEquals(1, copy.getTableStyleList().size());
        assertEquals("Test Style", copy.getTableStyleList().get(0).getStyleName());
    }
}
