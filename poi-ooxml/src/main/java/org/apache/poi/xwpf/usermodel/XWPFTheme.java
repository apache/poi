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
import org.apache.poi.xslf.usermodel.XSLFTheme;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;
import org.openxmlformats.schemas.drawingml.x2006.main.CTBaseStyles;
import org.openxmlformats.schemas.drawingml.x2006.main.CTColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTColorScheme;
import org.openxmlformats.schemas.drawingml.x2006.main.CTFontCollection;
import org.openxmlformats.schemas.drawingml.x2006.main.CTOfficeStyleSheet;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSupplementalFont;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextFont;
import org.openxmlformats.schemas.drawingml.x2006.main.ThemeDocument;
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
    private CTOfficeStyleSheet _theme;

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
        _theme = CTOfficeStyleSheet.Factory.newInstance();
    }

    @SuppressWarnings("WeakerAccess")
    public void importTheme(XSLFTheme theme) {
        _theme = theme.getXmlObject();
    }

    /**
     * @return the underlying CTOfficeStyleSheet instance.
     * @since 6.0.0
     */
    public CTOfficeStyleSheet getCTOfficeStyleSheet() {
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
        CTBaseStyles elems = _theme.getThemeElements();
        CTColorScheme scheme = (elems == null) ? null : elems.getClrScheme();
        return getMapColor(name, scheme);
    }


    private static CTColor getMapColor(String mapName, CTColorScheme scheme) {
        if (mapName == null || scheme == null) {
            return null;
        }
        return switch (mapName) {
            case "accent1" -> scheme.getAccent1();
            case "accent2" -> scheme.getAccent2();
            case "accent3" -> scheme.getAccent3();
            case "accent4" -> scheme.getAccent4();
            case "accent5" -> scheme.getAccent5();
            case "accent6" -> scheme.getAccent6();
            case "dk1" -> scheme.getDk1();
            case "dk2" -> scheme.getDk2();
            case "folHlink" -> scheme.getFolHlink();
            case "hlink" -> scheme.getHlink();
            case "lt1" -> scheme.getLt1();
            case "lt2" -> scheme.getLt2();
            default -> null;
        };
    }

    /**
     * @return typeface of the major font to use in a document (possibly <code>null</code>).
     * Typically, the major font is used for heading areas of a document.
     *
     */
    @SuppressWarnings("WeakerAccess")
    public String getMajorFont() {
        CTFontCollection majorFonts = getMajorFonts();
        return majorFonts == null || majorFonts.getLatin() == null ?
                null : majorFonts.getLatin().getTypeface();
    }

    /**
     * @return typeface of the minor font to use in a document (possibly <code>null</code>).
     * Typically, the minor font is used for normal text or paragraph areas.
     *
     */
    @SuppressWarnings("WeakerAccess")
    public String getMinorFont() {
        CTFontCollection minorFonts = getMinorFonts();
        return minorFonts == null || minorFonts.getLatin() == null ?
                null : minorFonts.getLatin().getTypeface();
    }

    /**
     * @param script a 4-letter script code, e.g. "Latn", "Jpan"
     * @return typeface of the major font for the given script (possibly <code>null</code>)
     * @since 6.0.0
     */
    public String getMajorFontForScript(String script) {
        CTFontCollection majorFonts = getMajorFonts();
        return majorFonts == null ? null : getFontTypeface(majorFonts, script);
    }

    /**
     * @param script a 4-letter script code, e.g. "Latn", "Jpan"
     * @return typeface of the minor font for the given script (possibly <code>null</code>)
     * @since 6.0.0
     */
    public String getMinorFontForScript(String script) {
        CTFontCollection minorFonts = getMinorFonts();
        return minorFonts == null ? null : getFontTypeface(minorFonts, script);
    }

    /**
     * Gets the font that the theme has for a theme font of run properties, as
     * {@code w:asciiTheme="minorHAnsi"} names one.
     * <p>
     * For the East Asian and the complex script fonts, a theme usually has no single font but
     * one for each script. Which script applies is said by the theme font languages of the
     * settings of the document ({@code w:themeFontLang}); without them, and for a language
     * whose script is not known here, there is no font to give.
     *
     * @param themeFont the theme font, such as {@code STTheme.MINOR_H_ANSI}
     * @param settings the settings of the document, can be {@code null}
     * @return the name of the font, {@code null} if the theme has none for it
     * @see XWPFRun#getEffectiveFontFamily(FontCharRange)
     * @since 6.1.0
     */
    public String getFont(STTheme.Enum themeFont, XWPFSettings settings) {
        if (themeFont == null) {
            return null;
        }
        String name = themeFont.toString();
        CTFontCollection fonts = name.startsWith("major") ? getMajorFonts() : getMinorFonts();
        if (fonts == null) {
            return null;
        }
        boolean eastAsia = name.endsWith("EastAsia");
        boolean bidi = name.endsWith("Bidi");
        if (!eastAsia && !bidi) {
            return fonts.getLatin() == null ? null : emptyToNull(fonts.getLatin().getTypeface());
        }
        CTTextFont font = eastAsia ? fonts.getEa() : fonts.getCs();
        String typeface = font == null ? null : emptyToNull(font.getTypeface());
        if (typeface != null) {
            return typeface;
        }
        CTLanguage lang = settings == null || settings.getCTSettings() == null
                || !settings.getCTSettings().isSetThemeFontLang() ? null : settings.getCTSettings().getThemeFontLang();
        String tag = lang == null ? null : (eastAsia ? lang.getEastAsia() : lang.getBidi());
        String script = scriptOf(tag);
        return script == null ? null : emptyToNull(getFontTypeface(fonts, script));
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    /**
     * @return the script of the fonts of a theme for a language tag such as {@code ja-JP},
     *         {@code null} if it is not known
     */
    private static String scriptOf(String languageTag) {
        if (languageTag == null || languageTag.isEmpty()) {
            return null;
        }
        java.util.Locale locale = java.util.Locale.forLanguageTag(languageTag);
        String language = locale.getLanguage();
        return switch (language) {
            case "ja" -> "Jpan";
            case "ko" -> "Hang";
            case "zh" -> {
                String region = locale.getCountry();
                boolean traditional = "Hant".equals(locale.getScript())
                        || region.equals("TW") || region.equals("HK") || region.equals("MO");
                yield traditional ? "Hant" : "Hans";
            }
            case "ar", "fa", "ur", "ps", "sd", "ku" -> "Arab";
            case "he", "iw", "yi", "ji" -> "Hebr";
            case "th" -> "Thai";
            case "hi", "mr", "ne", "sa", "kok" -> "Deva";
            case "bn", "as" -> "Beng";
            case "gu" -> "Gujr";
            case "pa" -> "Guru";
            case "ta" -> "Taml";
            case "te" -> "Telu";
            case "kn" -> "Knda";
            case "ml" -> "Mlym";
            case "or" -> "Orya";
            case "si" -> "Sinh";
            case "km" -> "Khmr";
            case "lo" -> "Laoo";
            case "bo" -> "Tibt";
            case "mn" -> "Mong";
            case "am", "ti" -> "Ethi";
            case "syr" -> "Syrc";
            case "dv" -> "Thaa";
            case "ug" -> "Uigh";
            case "vi" -> "Viet";
            default -> null;
        };
    }

    private CTFontCollection getMajorFonts() {
        if (_theme == null
                || _theme.getThemeElements() == null
                || _theme.getThemeElements().getFontScheme() == null
                || _theme.getThemeElements().getFontScheme().getMajorFont() == null) {
            return null;
        }
        return _theme.getThemeElements().getFontScheme().getMajorFont();
    }

    private CTFontCollection getMinorFonts() {
        if (_theme == null
                || _theme.getThemeElements() == null
                || _theme.getThemeElements().getFontScheme() == null
                || _theme.getThemeElements().getFontScheme().getMinorFont() == null) {
            return null;
        }
        return _theme.getThemeElements().getFontScheme().getMinorFont();
    }

    private static String getFontTypeface(CTFontCollection fontCollection, String script) {
        CTSupplementalFont[] fonts = fontCollection.getFontArray();
        if (fonts != null) {
            for (CTSupplementalFont font : fonts) {
                if (font.getScript() != null && font.getScript().equals(script)) {
                    return font.getTypeface();
                }
            }
        }
        return null;
    }

    /**
     * Read document
     */
    @Override
    protected void onDocumentRead() throws IOException {
        ThemeDocument themeDoc;
        try (InputStream is = getPackagePart().getInputStream()) {
            themeDoc = ThemeDocument.Factory.parse(is, DEFAULT_XML_OPTIONS);
            setTheme(themeDoc.getTheme());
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
        _theme = theme;
    }
}
