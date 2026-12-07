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
package org.apache.poi.xssf.model;

import static org.apache.poi.ooxml.POIXMLTypeLoader.DEFAULT_XML_OPTIONS;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.xddf.usermodel.ColorSchemeIndex;
import org.apache.poi.xddf.usermodel.XDDFColorScheme;
import org.apache.poi.xddf.usermodel.XDDFThemeDocument;
import org.apache.poi.xssf.usermodel.IndexedColorMap;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.xmlbeans.XmlException;
import org.openxmlformats.schemas.drawingml.x2006.main.CTColor;
import org.openxmlformats.schemas.drawingml.x2006.main.ThemeDocument;

/**
 * Class that represents theme of XLSX document. The theme includes specific
 * colors and fonts.
 */
public class ThemesTable extends POIXMLDocumentPart implements Themes {
    public enum ThemeElement {
        LT1(0, "Lt1"),
        DK1(1, "Dk1"),
        LT2(2, "Lt2"),
        DK2(3, "Dk2"),
        ACCENT1(4, "Accent1"),
        ACCENT2(5, "Accent2"),
        ACCENT3(6, "Accent3"),
        ACCENT4(7, "Accent4"),
        ACCENT5(8, "Accent5"),
        ACCENT6(9, "Accent6"),
        HLINK(10, "Hlink"),
        FOLHLINK(11, "FolHlink"),
        UNKNOWN(-1, null);

        public static ThemeElement byId(int idx) {
            if (idx >= values().length || idx < 0) return UNKNOWN;
            return values()[idx];
        }

        ThemeElement(int idx, String name) {
            this.idx = idx;
            this.name = name;
        }

        public final int idx;
        public final String name;
    }

    private IndexedColorMap colorMap;
    private XDDFThemeDocument theme;

    /**
     * Create a new, empty ThemesTable
     */
    public ThemesTable() {
        super();
        theme = XDDFThemeDocument.newInstance();
        theme.getOrCreateTheme().getOrCreateThemeElements();
    }

    /**
     * Construct a ThemesTable.
     * @param part A PackagePart.
     *
     * @since 3.14-Beta1
     */
    public ThemesTable(PackagePart part) throws IOException {
        super(part);
        try (InputStream stream = part.getInputStream()) {
            readFrom(stream);
        }
    }

    /**
     * Construct a ThemesTable.
     * @param stream input stream.
     *
     * @since 5.2.0
     */
    public ThemesTable(InputStream stream) throws IOException {
        super();
        readFrom(stream);
    }

    /**
     * Construct a ThemesTable from an existing ThemeDocument.
     * @param theme A ThemeDocument.
     */
    public ThemesTable(ThemeDocument theme) {
        this.theme = XDDFThemeDocument.of(theme);
    }

    /**
     * Construct a ThemesTable from an existing XDDF theme document.
     * @param theme A XDDFThemeDocument.
     * @since 6.1.0
     */
    public ThemesTable(XDDFThemeDocument theme) {
        this.theme = theme;
    }

    /**
     * Read this themes table from an XML file.
     *
     * @param is The input stream containing the XML document.
     * @throws IOException if an error occurs while reading.
     * @since 5.2.0
     */
    public void readFrom(InputStream is) throws IOException {
        try {
            theme = XDDFThemeDocument.parse(is, DEFAULT_XML_OPTIONS);
        } catch(XmlException e) {
            throw new IOException(e.getLocalizedMessage(), e);
        }
    }

    /**
     * called from {@link StylesTable} when setting theme, used to adjust colors if a custom indexed mapping is defined
     */
    protected void setColorMap(IndexedColorMap colorMap) {
        this.colorMap = colorMap;
    }

    /**
     * Convert a theme "index" (as used by fonts etc) into a color.
     * @param idx A theme "index"
     * @return The mapped XSSFColor, or null if not mapped.
     */
    @Override
    public XSSFColor getThemeColor(int idx) {
        // Theme color references are NOT positional indices into the color scheme,
        // i.e. these keys are NOT the same as the order in which theme colors appear
        // in theme1.xml. They are keys to a mapped color.
        XDDFColorScheme colorScheme = theme.getTheme().getThemeElements().getColorScheme();
        ColorSchemeIndex schemeIndex = switch (ThemeElement.byId(idx)) {
            case LT1     -> ColorSchemeIndex.LIGHT_1;
            case DK1     -> ColorSchemeIndex.DARK_1;
            case LT2     -> ColorSchemeIndex.LIGHT_2;
            case DK2     -> ColorSchemeIndex.DARK_2;
            case ACCENT1 -> ColorSchemeIndex.ACCENT_1;
            case ACCENT2 -> ColorSchemeIndex.ACCENT_2;
            case ACCENT3 -> ColorSchemeIndex.ACCENT_3;
            case ACCENT4 -> ColorSchemeIndex.ACCENT_4;
            case ACCENT5 -> ColorSchemeIndex.ACCENT_5;
            case ACCENT6 -> ColorSchemeIndex.ACCENT_6;
            case HLINK   -> ColorSchemeIndex.LINK;
            case FOLHLINK-> ColorSchemeIndex.FOLLOWED_LINK;
            default -> null;
        };
        CTColor ctColor = schemeIndex == null ? null : colorScheme.getColorContainer(schemeIndex);

        if (ctColor == null) {
            return null;
        }

        byte[] rgb;
        if (ctColor.isSetSrgbClr()) {
            // Color is a regular one
            rgb = ctColor.getSrgbClr().getVal();
        } else if (ctColor.isSetSysClr()) {
            // Color is a tint of white or black
            rgb = ctColor.getSysClr().getLastClr();
        } else {
            return null;
        }
        return new XSSFColor(rgb, colorMap);
    }

    /**
     * If the colour is based on a theme, then inherit
     *  information (currently just colours) from it as
     *  required.
     */
    @Override
    public void inheritFromThemeAsRequired(XSSFColor color) {
       if(color == null) {
          // Nothing for us to do
          return;
       }
       if(! color.getCTColor().isSetTheme()) {
          // No theme set, nothing to do
          return;
       }

       // Get the theme colour
       XSSFColor themeColor = getThemeColor(color.getTheme());
       // Set the raw colour, not the adjusted one
       // Do a raw set, no adjusting at the XSSFColor layer either
       color.getCTColor().setRgb(themeColor.getCTColor().getRgb());

       // All done
    }

    /**
     * Write this table out as XML.
     *
     * @param out The stream to write to.
     * @throws IOException if an error occurs while writing.
     */
    public void writeTo(OutputStream out) throws IOException {
        theme.save(out, DEFAULT_XML_OPTIONS);
    }

    @Override
    protected void commit() throws IOException {
        PackagePart part = getPackagePart();
        try (OutputStream out = part.getOutputStream()) {
            writeTo(out);
        }
    }
}
