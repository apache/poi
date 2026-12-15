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
import org.openxmlformats.schemas.drawingml.x2006.main.CTFontReference;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableStyleTextStyle;

/**
 * The text style of a table style.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFTableStyleTextStyle {
    private final CTTableStyleTextStyle style;

    @Internal
    public XDDFTableStyleTextStyle(CTTableStyleTextStyle style) {
        this.style = style;
    }

    @Internal
    public CTTableStyleTextStyle getXmlObject() {
        return style;
    }

    public OnOffStyleType getBold() {
        return style.isSetB() ? OnOffStyleType.valueOf(style.getB()) : null;
    }

    public void setBold(OnOffStyleType bold) {
        if (bold == null) {
            if (style.isSetB()) {
                style.unsetB();
            }
        } else {
            style.setB(bold.underlying);
        }
    }

    public OnOffStyleType getItalic() {
        return style.isSetI() ? OnOffStyleType.valueOf(style.getI()) : null;
    }

    public void setItalic(OnOffStyleType italic) {
        if (italic == null) {
            if (style.isSetI()) {
                style.unsetI();
            }
        } else {
            style.setI(italic.underlying);
        }
    }

    public XDDFFontReference getFontReference() {
        return style.isSetFontRef() ? new XDDFFontReference(style.getFontRef()) : null;
    }

    public XDDFFontReference getOrCreateFontReference() {
        CTFontReference fontRef = style.isSetFontRef() ? style.getFontRef() : style.addNewFontRef();
        return new XDDFFontReference(fontRef);
    }

    public void setFontReference(XDDFFontReference reference) {
        if (reference == null) {
            if (style.isSetFontRef()) {
                style.unsetFontRef();
            }
        } else {
            style.setFontRef(reference.getXmlObject());
        }
    }

    public XDDFColor getColor() {
        return XDDFColorChoice.get(style);
    }

    public void setColor(XDDFColor color) {
        XDDFColorChoice.set(style, color);
    }
}
