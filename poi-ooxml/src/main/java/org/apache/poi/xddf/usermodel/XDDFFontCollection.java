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

import java.util.Arrays;
import java.util.List;

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.openxmlformats.schemas.drawingml.x2006.main.CTFontCollection;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextFont;

/**
 * A major or minor font collection of a theme font scheme.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFFontCollection {
    private final CTFontCollection fonts;

    @Internal
    public XDDFFontCollection(CTFontCollection fonts) {
        this.fonts = fonts;
    }

    @Internal
    public static XDDFFontCollection of(CTFontCollection fonts) {
        return fonts == null ? null : new XDDFFontCollection(fonts);
    }

    @Internal
    public CTFontCollection getXmlObject() {
        return fonts;
    }

    public String getLatinTypeface() {
        return getTypeface(fonts.getLatin());
    }

    public String getEastAsianTypeface() {
        return getTypeface(fonts.getEa());
    }

    public String getComplexScriptTypeface() {
        return getTypeface(fonts.getCs());
    }

    @Internal
    public CTTextFont getLatin() {
        return fonts.getLatin();
    }

    @Internal
    public CTTextFont getOrCreateLatin() {
        return fonts.getLatin() == null ? fonts.addNewLatin() : fonts.getLatin();
    }

    @Internal
    public CTTextFont getEastAsian() {
        return fonts.getEa();
    }

    @Internal
    public CTTextFont getOrCreateEastAsian() {
        return fonts.getEa() == null ? fonts.addNewEa() : fonts.getEa();
    }

    @Internal
    public CTTextFont getComplexScript() {
        return fonts.getCs();
    }

    @Internal
    public CTTextFont getOrCreateComplexScript() {
        return fonts.getCs() == null ? fonts.addNewCs() : fonts.getCs();
    }

    public List<XDDFSupplementalFont> getSupplementalFonts() {
        return Arrays.stream(fonts.getFontArray()).map(XDDFSupplementalFont::of).toList();
    }

    public XDDFSupplementalFont addSupplementalFont(String script, String typeface) {
        XDDFSupplementalFont font = new XDDFSupplementalFont(fonts.addNewFont());
        font.setScript(script);
        font.setTypeface(typeface);
        return font;
    }

    /**
     * @param script a 4-letter script code, e.g. "Latn" or "Jpan"
     * @return the typeface registered for the script, or null if none is defined
     */
    public String getTypeface(String script) {
        if (script == null) {
            return null;
        }
        for (XDDFSupplementalFont font : getSupplementalFonts()) {
            if (script.equals(font.getScript())) {
                return font.getTypeface();
            }
        }
        return null;
    }

    private static String getTypeface(CTTextFont font) {
        return font == null ? null : font.getTypeface();
    }
}
