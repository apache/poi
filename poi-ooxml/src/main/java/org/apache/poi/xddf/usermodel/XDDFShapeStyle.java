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
import org.openxmlformats.schemas.drawingml.x2006.main.CTShapeStyle;

/**
 * The style references of a shape: line, fill, effect and font.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFShapeStyle {
    private final CTShapeStyle style;

    @Internal
    public XDDFShapeStyle(CTShapeStyle style) {
        this.style = style;
    }

    @Internal
    public static XDDFShapeStyle of(CTShapeStyle style) {
        return style == null ? null : new XDDFShapeStyle(style);
    }

    @Internal
    public CTShapeStyle getXmlObject() {
        return style;
    }

    public XDDFStyleMatrixReference getLineReference() {
        return XDDFStyleMatrixReference.of(style.getLnRef());
    }

    public XDDFStyleMatrixReference getOrCreateLineReference() {
        return XDDFStyleMatrixReference.of(
            style.getLnRef() == null ? style.addNewLnRef() : style.getLnRef());
    }

    public XDDFStyleMatrixReference getFillReference() {
        return XDDFStyleMatrixReference.of(style.getFillRef());
    }

    public XDDFStyleMatrixReference getOrCreateFillReference() {
        return XDDFStyleMatrixReference.of(
            style.getFillRef() == null ? style.addNewFillRef() : style.getFillRef());
    }

    public XDDFStyleMatrixReference getEffectReference() {
        return XDDFStyleMatrixReference.of(style.getEffectRef());
    }

    public XDDFStyleMatrixReference getOrCreateEffectReference() {
        return XDDFStyleMatrixReference.of(
            style.getEffectRef() == null ? style.addNewEffectRef() : style.getEffectRef());
    }

    public XDDFFontReference getFontReference() {
        return style.getFontRef() == null ? null : new XDDFFontReference(style.getFontRef());
    }

    public XDDFFontReference getOrCreateFontReference() {
        return new XDDFFontReference(
            style.getFontRef() == null ? style.addNewFontRef() : style.getFontRef());
    }
}
