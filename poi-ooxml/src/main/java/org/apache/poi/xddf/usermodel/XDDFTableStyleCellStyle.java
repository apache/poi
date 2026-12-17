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
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableStyleCellStyle;

/**
 * The cell style of a table style part.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFTableStyleCellStyle {
    private final CTTableStyleCellStyle style;

    @Internal
    public XDDFTableStyleCellStyle(CTTableStyleCellStyle style) {
        this.style = style;
    }

    @Internal
    public static XDDFTableStyleCellStyle of(CTTableStyleCellStyle style) {
        return style == null ? null : new XDDFTableStyleCellStyle(style);
    }

    @Internal
    public CTTableStyleCellStyle getXmlObject() {
        return style;
    }

    public boolean isSetFill() {
        return style.isSetFill();
    }

    /**
     * @return the fill of this cell style, or null if none is set
     */
    public XDDFFillProperties getFillProperties() {
        return style.isSetFill() ? XDDFFillChoice.get(style.getFill()) : null;
    }

    public void setFillProperties(XDDFFillProperties properties) {
        if (properties == null) {
            if (style.isSetFill()) {
                style.unsetFill();
            }
        } else {
            XDDFFillChoice.set(style.isSetFill() ? style.getFill() : style.addNewFill(), properties);
        }
    }

    public boolean isSetFillReference() {
        return style.isSetFillRef();
    }

    /**
     * @return the style matrix reference of this cell style, or null if none is set
     */
    public XDDFStyleMatrixReference getFillReference() {
        return style.isSetFillRef() ? new XDDFStyleMatrixReference(style.getFillRef()) : null;
    }

    public XDDFStyleMatrixReference getOrCreateFillReference() {
        return new XDDFStyleMatrixReference(style.isSetFillRef() ? style.getFillRef() : style.addNewFillRef());
    }

    public void setFillReference(XDDFStyleMatrixReference reference) {
        if (reference == null) {
            if (style.isSetFillRef()) {
                style.unsetFillRef();
            }
        } else {
            style.setFillRef(reference.getXmlObject());
        }
    }
}
