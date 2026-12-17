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

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.openxmlformats.schemas.drawingml.x2006.main.CTBaseStyles;

/**
 * The theme elements of an office style sheet: color, font and format schemes.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFThemeElements {
    private final CTBaseStyles elements;

    @Internal
    public XDDFThemeElements(CTBaseStyles elements) {
        this.elements = elements;
    }

    @Internal
    public static XDDFThemeElements of(CTBaseStyles elements) {
        return elements == null ? null : new XDDFThemeElements(elements);
    }

    @Internal
    public CTBaseStyles getXmlObject() {
        return elements;
    }

    public XDDFColorScheme getColorScheme() {
        return XDDFColorScheme.of(elements.getClrScheme());
    }

    public XDDFColorScheme getOrCreateColorScheme() {
        return XDDFColorScheme.of(
            elements.getClrScheme() == null ? elements.addNewClrScheme() : elements.getClrScheme());
    }

    public XDDFFontScheme getFontScheme() {
        return XDDFFontScheme.of(elements.getFontScheme());
    }

    public XDDFFontScheme getOrCreateFontScheme() {
        return XDDFFontScheme.of(
            elements.getFontScheme() == null ? elements.addNewFontScheme() : elements.getFontScheme());
    }

    public XDDFStyleMatrix getFormatScheme() {
        return XDDFStyleMatrix.of(elements.getFmtScheme());
    }

    public XDDFStyleMatrix getOrCreateFormatScheme() {
        return XDDFStyleMatrix.of(
            elements.getFmtScheme() == null ? elements.addNewFmtScheme() : elements.getFmtScheme());
    }
}
