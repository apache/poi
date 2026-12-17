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
import org.openxmlformats.schemas.drawingml.x2006.main.CTTablePartStyle;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableStyle;

/**
 * A table style, as defined in the table style list part of a presentation.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFTableStyle {
    /**
     * The parts a table style can define, named like the corresponding OOXML elements.
     */
    public enum TablePart {
        wholeTbl, band1H, band2H, band1V, band2V, firstCol, lastCol, firstRow, lastRow, seCell, swCell, neCell, nwCell
    }

    private final CTTableStyle style;

    @Internal
    public XDDFTableStyle(CTTableStyle style) {
        this.style = style;
    }

    @Internal
    public static XDDFTableStyle of(CTTableStyle style) {
        return style == null ? null : new XDDFTableStyle(style);
    }

    @Internal
    public CTTableStyle getXmlObject() {
        return style;
    }

    public String getStyleId() {
        return style.getStyleId();
    }

    public void setStyleId(String styleId) {
        style.setStyleId(styleId);
    }

    public String getStyleName() {
        return style.getStyleName();
    }

    public void setStyleName(String styleName) {
        style.setStyleName(styleName);
    }

    /**
     * @param part the table part to read
     * @return the style of the given part, or null if none is defined
     */
    public XDDFTablePartStyle getPartStyle(TablePart part) {
        CTTablePartStyle partStyle = switch (part) {
            case band1H -> style.getBand1H();
            case band2H -> style.getBand2H();
            case band1V -> style.getBand1V();
            case band2V -> style.getBand2V();
            case firstCol -> style.getFirstCol();
            case lastCol -> style.getLastCol();
            case firstRow -> style.getFirstRow();
            case lastRow -> style.getLastRow();
            case seCell -> style.getSeCell();
            case swCell -> style.getSwCell();
            case neCell -> style.getNeCell();
            case nwCell -> style.getNwCell();
            case wholeTbl -> style.getWholeTbl();
        };
        return XDDFTablePartStyle.of(partStyle);
    }
}
