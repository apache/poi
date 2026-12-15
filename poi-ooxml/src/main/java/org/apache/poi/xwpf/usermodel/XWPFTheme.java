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

package org.apache.poi.xwpf.usermodel;

import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.util.Internal;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFColorScheme;
import org.apache.poi.xddf.usermodel.XDDFFontCollection;
import org.apache.poi.xddf.usermodel.XDDFFontScheme;
import org.apache.poi.xddf.usermodel.XDDFOfficeStyleSheet;
import org.apache.poi.xddf.usermodel.XDDFThemeDocument;
import org.apache.poi.xddf.usermodel.XDDFThemeElements;
import org.apache.poi.xslf.usermodel.XSLFTheme;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;
import org.openxmlformats.schemas.drawingml.x2006.main.CTColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTOfficeStyleSheet;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;

import javax.xml.namespace.QName;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import static org.apache.poi.ooxml.POIXMLTypeLoader.DEFAULT_XML_OPTIONS;

/**
 * A shared style sheet in a .docx document
 *
 * @since 5.2.4
 */
public class XWPFTheme extends POIXMLDocumentPart {
    private XDDFOfficeStyleSheet _theme;

    /**
     * Construct XWPFStyles from a package part
     *
     * @param part the package part holding the data of the styles
     */
    public XWPFTheme(PackagePart part) {
        super(part);
    }

    /**
     * Construct XWPFStyles from scratch for a new document.
     */
    public XWPFTheme() {
        _theme = XDDFOfficeStyleSheet.of(CTOfficeStyleSheet.Factory.newInstance());
    }

    @SuppressWarnings("WeakerAccess")
    public void importTheme(XSLFTheme theme) {
        _theme = XDDFOfficeStyleSheet.of(theme.getXmlObject());
    }

    /**
     * @return the underlying CTOfficeStyleSheet instance.
     * @since 6.0.0
     */
    public CTOfficeStyleSheet getCTOfficeStyleSheet() {
        return _theme.getXmlObject();
    }

    /**
     * @return the XDDF wrapper of the underlying theme.
     * @since 6.1.0
     */
    public XDDFOfficeStyleSheet getDrawingTheme() {
        return _theme;
    }

    /**
     *
     * @return name of this theme, e.g. "Office Theme"
     */
    public String getName() {
        return _theme.getName();
    }

    /**
     * Set name of this theme
     *
     * @param name name of this theme
     */
    public void setName(String name) {
        _theme.setName(name);
    }

    /**
     * Get a color from the theme's color scheme by name
     *
     * @return a theme color or <code>null</code> if not found
     */
    @Internal
    public CTColor getCTColor(String name) {
        XDDFColor color = getDrawingColor(name);
        return color == null ? null : color.getColorContainer();
    }

    /**
     * @since 6.1.0
     */
    @Internal
    public XDDFColor getDrawingColor(String name) {
        XDDFThemeElements elements = _theme.getThemeElements();
        XDDFColorScheme scheme = (elements == null) ? null : elements.getColorScheme();
        return scheme == null ? null : scheme.getColor(name);
    }

    /**
     * @return typeface of the major font to use in a document (possibly <code>null</code>).
     * Typically, the major font is used for heading areas of a document.
     *
     */
    @SuppressWarnings("WeakerAccess")
    public String getMajorFont() {
        XDDFFontCollection majorFonts = getMajorFonts();
        return majorFonts == null ? null : majorFonts.getLatinTypeface();
    }

    /**
     * @return typeface of the minor font to use in a document (possibly <code>null</code>).
     * Typically, the minor font is used for normal text or paragraph areas.
     *
     */
    @SuppressWarnings("WeakerAccess")
    public String getMinorFont() {
        XDDFFontCollection minorFonts = getMinorFonts();
        return minorFonts == null ? null : minorFonts.getLatinTypeface();
    }

    /**
     * @param script a 4-letter script code, e.g. "Latn", "Jpan"
     * @return typeface of the major font for the given script (possibly <code>null</code>)
     * @since 6.0.0
     */
    public String getMajorFontForScript(String script) {
        XDDFFontCollection majorFonts = getMajorFonts();
        return majorFonts == null ? null : majorFonts.getTypeface(script);
    }

    /**
     * @param script a 4-letter script code, e.g. "Latn", "Jpan"
     * @return typeface of the minor font for the given script (possibly <code>null</code>)
     * @since 6.0.0
     */
    public String getMinorFontForScript(String script) {
        XDDFFontCollection minorFonts = getMinorFonts();
        return minorFonts == null ? null : minorFonts.getTypeface(script);
    }

    private XDDFFontCollection getMajorFonts() {
        if (_theme == null || _theme.getThemeElements() == null) {
            return null;
        }
        XDDFFontScheme fontScheme = _theme.getThemeElements().getFontScheme();
        return fontScheme == null ? null : fontScheme.getMajorFont();
    }

    private XDDFFontCollection getMinorFonts() {
        if (_theme == null || _theme.getThemeElements() == null) {
            return null;
        }
        XDDFFontScheme fontScheme = _theme.getThemeElements().getFontScheme();
        return fontScheme == null ? null : fontScheme.getMinorFont();
    }

    /**
     * Read document
     */
    @Override
    protected void onDocumentRead() throws IOException {
        try (InputStream is = getPackagePart().getInputStream()) {
            setTheme(XDDFThemeDocument.parse(is, DEFAULT_XML_OPTIONS).getTheme());
        } catch (XmlException e) {
            throw new POIXMLException("Unable to read theme", e);
        }
    }

    @Override
    protected void commit() throws IOException {
        if (_theme == null) {
            throw new IOException("Unable to write out theme that was never read in!");
        }

        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        xmlOptions.setSaveSyntheticDocumentElement(new QName(XWPFRelation.NS_DRAWINGML, "theme"));
        PackagePart part = getPackagePart();
        try (OutputStream out = part.getOutputStream()) {
            _theme.save(out, xmlOptions);
        }
    }

    public void setTheme(CTOfficeStyleSheet theme) {
        _theme = XDDFOfficeStyleSheet.of(theme);
    }

    /**
     * @since 6.1.0
     */
    public void setTheme(XDDFOfficeStyleSheet theme) {
        _theme = theme;
    }
}
